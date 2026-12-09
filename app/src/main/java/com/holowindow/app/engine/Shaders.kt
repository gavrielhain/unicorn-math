package com.holowindow.app.engine

/** GLSL ES 3.00 sources. Keep every float literal with a decimal point (no implicit int->float). */
object Shaders {

    /** Material modes understood by the main shader. */
    object Mode {
        const val LIT = 0
        const val UNLIT = 1
        const val GRID = 2
        const val BLOB = 3
        const val CAUSTIC = 4
        const val TARGET = 5
        const val WINDOWS = 6
        const val PLANET = 7
        const val RING = 8
        const val STREETS = 9
    }

    val MAIN_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 aColor;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat3 uNormalMat;
uniform float uTime;
uniform int uWaveMode;
uniform vec4 uWave; // amplitude, frequency, spatial frequency, phase

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec4 vColor;
out vec3 vLocalPos;

void main() {
    vec3 p = aPos;
    if (uWaveMode == 1) {
        // Seaweed: bend grows with height (y).
        float h = max(p.y, 0.0);
        p.x += sin(uTime * uWave.y + uWave.w + h * uWave.z) * uWave.x * h * h;
        p.z += cos(uTime * uWave.y * 0.7 + uWave.w + h * uWave.z) * uWave.x * 0.5 * h * h;
    } else if (uWaveMode == 2) {
        // Fish: lateral wiggle that grows toward the tail (-z).
        float tail = clamp(-p.z, 0.0, 10.0);
        p.x += sin(uTime * uWave.y + uWave.w + p.z * uWave.z) * uWave.x * (0.15 + tail);
    }
    vec4 wp = uModel * vec4(p, 1.0);
    vWorldPos = wp.xyz;
    vNormal = uNormalMat * aNormal;
    vUv = aUv;
    vColor = aColor;
    vLocalPos = p;
    gl_Position = uViewProj * wp;
}
"""

    val MAIN_FS = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec4 vColor;
in vec3 vLocalPos;

uniform int uMode;
uniform vec4 uColor;
uniform vec3 uColor2;
uniform vec3 uEmissive;
uniform float uSpecular;
uniform float uShininess;
uniform vec4 uRim;
uniform vec4 uParams;
uniform float uAlpha;

uniform vec3 uEye;
uniform vec3 uAmbient;
uniform vec3 uLightDir0;
uniform vec3 uLightColor0;
uniform vec3 uLightDir1;
uniform vec3 uLightColor1;
uniform vec3 uPointPos;
uniform vec3 uPointColor;
uniform float uPointRange;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uFogStart;
uniform float uTime;

out vec4 oColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Classic Phong lighting: ambient + diffuse + specular from two directional lights and a point light.
vec3 lighting(vec3 base, vec3 N, vec3 V) {
    vec3 col = base * uAmbient;

    vec3 L0 = normalize(uLightDir0);
    float d0 = max(dot(N, L0), 0.0);
    float s0 = pow(max(dot(reflect(-L0, N), V), 0.0), uShininess) * uSpecular;
    col += (base * d0 + vec3(s0)) * uLightColor0;

    vec3 L1 = normalize(uLightDir1);
    float d1 = max(dot(N, L1), 0.0);
    float s1 = pow(max(dot(reflect(-L1, N), V), 0.0), uShininess) * uSpecular;
    col += (base * d1 + vec3(s1)) * uLightColor1;

    if (uPointRange > 0.0) {
        vec3 Lp = uPointPos - vWorldPos;
        float dist = length(Lp);
        Lp /= max(dist, 0.0001);
        float att = clamp(1.0 - dist / uPointRange, 0.0, 1.0);
        att *= att;
        float dp = max(dot(N, Lp), 0.0);
        float sp = pow(max(dot(reflect(-Lp, N), V), 0.0), uShininess) * uSpecular;
        col += (base * dp + vec3(sp)) * uPointColor * att;
    }

    float rim = pow(1.0 - max(dot(N, V), 0.0), uRim.w);
    col += uRim.rgb * rim;
    return col;
}

// Animated underwater caustics: warped, sharpened sine ridges.
float caustic(vec2 uv, float t) {
    vec2 p = uv * 0.45;
    float c = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        p = vec2(p.x + 0.55 * sin(p.y * 1.3 + t * 0.9 + fi),
                 p.y + 0.55 * cos(p.x * 1.1 - t * 0.7 + fi * 1.7));
        c += pow(0.5 + 0.5 * sin(p.x * 2.3 + p.y * 1.9 + t), 7.0);
    }
    return c;
}

void main() {
    vec3 N = normalize(vNormal);
    if (!gl_FrontFacing) N = -N;
    vec3 V = normalize(uEye - vWorldPos);
    vec3 base = uColor.rgb * vColor.rgb;
    float alpha = uColor.a * vColor.a * uAlpha;
    vec3 col;

    if (uMode == 1) {
        col = base + uEmissive;
    } else if (uMode == 2) {
        // Neon grid: anti-aliased lines plus a soft glow around them. uv in cm.
        vec2 g = abs(fract(vUv / uParams.x + 0.5) - 0.5) * uParams.x;
        float d = min(g.x, g.y);
        float fw = max(fwidth(d), 0.0001);
        float line = 1.0 - smoothstep(uParams.y - fw, uParams.y + fw, d);
        float glow = exp(-d * uParams.z);
        col = lighting(base, N, V) + uColor2 * (line * 1.3 + glow * 0.35) + uEmissive;
    } else if (uMode == 3) {
        // Soft shadow blob.
        float r = length(vUv - 0.5) * 2.0;
        float a = 1.0 - smoothstep(0.0, 1.0, r);
        oColor = vec4(uColor.rgb, a * a * alpha);
        return;
    } else if (uMode == 4) {
        float c = caustic(vUv, uTime * uParams.y);
        col = lighting(base, N, V) + uColor2 * c * uParams.x;
    } else if (uMode == 5) {
        // Target rings (anti-aliased), glowing bullseye.
        float r = length(vUv - 0.5) * 2.0;
        float x = r * uParams.x;
        float fw = max(fwidth(x), 0.0001);
        float tri = abs(fract(x * 0.5) - 0.5) * 2.0;
        float m = smoothstep(0.5 - fw, 0.5 + fw, tri);
        vec3 ringCol = mix(uColor2, base, m);
        if (r > 1.01) ringCol = base * 0.7;
        col = lighting(ringCol, N, V) + uEmissive * (1.0 - smoothstep(0.0, 0.3, r));
    } else if (uMode == 6) {
        // Building facade with lit windows; roof marked by uv < 0.
        if (vUv.x < 0.0) {
            col = lighting(base * 0.8, N, V) + uEmissive;
        } else {
            vec2 q = vUv / uParams.xy;
            vec2 id = floor(q);
            vec2 f = fract(q);
            vec2 fw = fwidth(q);
            vec2 lo = smoothstep(vec2(0.22, 0.28) - fw, vec2(0.22, 0.28) + fw, f);
            vec2 hi = 1.0 - smoothstep(vec2(0.78, 0.72) - fw, vec2(0.78, 0.72) + fw, f);
            float win = lo.x * lo.y * hi.x * hi.y;
            float h = hash12(id + vec2(uParams.w, uParams.w * 1.7));
            float lit = step(0.42, h);
            vec3 wc = mix(uColor2, vec3(1.0, 0.85, 0.6), step(0.82, h));
            col = lighting(base, N, V);
            col = mix(col, col * 0.4, win * (1.0 - lit));
            col += win * lit * wc * (0.55 + 0.45 * h) * uParams.z;
        }
    } else if (uMode == 7) {
        // Gas-giant bands in local space.
        float n = sin(vLocalPos.y * uParams.x + sin(vLocalPos.x * uParams.y + uTime * 0.05) * 1.6) * 0.5 + 0.5;
        n = n * 0.7 + 0.3 * (sin(vLocalPos.y * uParams.x * 3.1) * 0.5 + 0.5);
        col = lighting(mix(base, uColor2, n), N, V);
    } else if (uMode == 8) {
        // Planetary ring: banded and translucent.
        float t = vUv.x;
        float bands = 0.5 + 0.5 * sin(t * 42.0) * sin(t * 13.0 + 1.0);
        float edge = smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.9, 1.0, t));
        col = base * (0.35 + 0.9 * bands) * (uAmbient + uLightColor0 * 0.9);
        alpha *= edge * (0.3 + 0.55 * bands);
    } else if (uMode == 9) {
        // City ground: blocks, streets and glowing dashed lane lines. uv in cm.
        float period = uParams.x;
        float sw = uParams.y;
        vec2 f = fract(vUv / period) * period;
        vec2 inStreet = 1.0 - step(vec2(sw), f);
        float street = max(inStreet.x, inStreet.y);
        vec2 c = abs(f - sw * 0.5);
        float dashY = step(0.5, fract(vUv.y / 0.9));
        float dashX = step(0.5, fract(vUv.x / 0.9));
        float lineV = (1.0 - smoothstep(0.03, 0.07, c.x)) * inStreet.x * (1.0 - inStreet.y) * dashY;
        float lineH = (1.0 - smoothstep(0.03, 0.07, c.y)) * inStreet.y * (1.0 - inStreet.x) * dashX;
        vec3 ground = mix(base, base * 0.35, street);
        col = lighting(ground, N, V) + uColor2 * (lineV + lineH) * 0.9;
    } else {
        col = lighting(base, N, V) + uEmissive;
    }

    float dist = length(vWorldPos - uEye);
    float fogF = 1.0 - exp(-max(dist - uFogStart, 0.0) * uFogDensity);
    col = mix(col, uFogColor, fogF);
    oColor = vec4(col, alpha);
}
"""

    val POINTS_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aColor;
layout(location = 2) in float aSize;

uniform mat4 uViewProj;
uniform float uPxPerCm;
uniform float uEyeDist;
uniform vec3 uEye;
uniform float uFogDensity;
uniform float uFogStart;

out vec4 vColor;

void main() {
    vec4 c = uViewProj * vec4(aPos, 1.0);
    gl_Position = c;
    float w = max(c.w, 0.5);
    // aSize is a physical diameter in cm; a point on the screen plane is exactly aSize cm wide.
    float px = aSize * uPxPerCm * uEyeDist / w;
    gl_PointSize = clamp(px, 1.0, 400.0);
    float dist = length(aPos - uEye);
    float fog = exp(-max(dist - uFogStart, 0.0) * uFogDensity);
    vColor = vec4(aColor.rgb, aColor.a * fog * clamp(px, 0.0, 1.0));
}
"""

    val POINTS_FS = """#version 300 es
precision mediump float;
in vec4 vColor;
uniform int uStyle;
out vec4 oColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float a;
    if (uStyle == 1) {
        // Bubble: bright rim, faint body and a specular highlight.
        float r = sqrt(r2);
        a = smoothstep(0.6, 0.92, r) * (1.0 - smoothstep(0.92, 1.0, r)) + 0.12;
        a += (1.0 - smoothstep(0.0, 0.28, length(p - vec2(-0.35, -0.35)))) * 0.9;
    } else if (uStyle == 2) {
        // Star: sharp core with a faint halo.
        a = exp(-r2 * 18.0) + exp(-r2 * 3.0) * 0.22;
    } else {
        // Soft glow.
        a = exp(-r2 * 4.0) * (1.0 - r2);
    }
    float k = vColor.a * a;
    oColor = vec4(vColor.rgb * k, k);
}
"""

    val SCREEN_VS = """#version 300 es
out vec2 vUv;
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    vUv = p;
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""

    val SCREEN_FS = """#version 300 es
precision mediump float;
in vec2 vUv;
uniform float uFade;
uniform float uVignette;
uniform vec2 uAspect;
out vec4 oColor;
void main() {
    vec2 d = (vUv - 0.5) * 2.0 * uAspect;
    float v = smoothstep(0.75, 1.6, length(d)) * uVignette;
    float a = clamp(max(uFade, v), 0.0, 1.0);
    oColor = vec4(0.0, 0.0, 0.0, a);
}
"""
}
