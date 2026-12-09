package com.holowindow.app.engine

/**
 * GLSL ES 3.00 sources. Lighting is done in linear HDR space; material/vertex colors are
 * authored in sRGB and converted in the shader. Keep every float literal with a decimal point.
 */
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
        const val TILES = 10
        const val WOOD = 11
        const val PLASTER = 12
        const val CONCRETE = 13
        const val METAL = 14
        const val STONE = 15
        const val BEAM = 16
        const val BOOKS = 17
        const val FABRIC = 18
    }

    const val MAX_POINTS = 8
    const val MAX_AO_PLANES = 6
    const val MAX_AO_SPHERES = 16

    private const val WAVE = """
uniform float uTime;
uniform int uWaveMode;
uniform vec4 uWave; // amplitude, frequency, spatial frequency, phase

vec3 applyWave(vec3 p) {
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
    return p;
}
"""

    val MAIN_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 aColor;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat3 uNormalMat;
uniform mat4 uShadowVP;
uniform float uShadowNormalOffset;
$WAVE
out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec4 vColor;
out vec3 vLocalPos;
out vec3 vLocalNormal;
out vec4 vShadowPos;

void main() {
    vec3 p = applyWave(aPos);
    vec4 wp = uModel * vec4(p, 1.0);
    vec3 n = normalize(uNormalMat * aNormal);
    vWorldPos = wp.xyz;
    vNormal = n;
    vUv = aUv;
    vColor = aColor;
    vLocalPos = p;
    vLocalNormal = aNormal;
    // Normal-offset shadow lookup removes acne without peter-panning.
    vShadowPos = uShadowVP * vec4(wp.xyz + n * uShadowNormalOffset, 1.0);
    gl_Position = uViewProj * wp;
}
"""

    val MAIN_FS = """#version 300 es
precision highp float;
precision highp sampler2DShadow;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec4 vColor;
in vec3 vLocalPos;
in vec3 vLocalNormal;
in vec4 vShadowPos;

// Material
uniform int uMode;
uniform vec4 uColor;
uniform vec3 uColor2;
uniform vec3 uEmissive;
uniform float uRoughness;
uniform float uMetallic;
uniform float uSpecular;
uniform vec4 uRim;
uniform vec4 uParams;
uniform vec4 uParams2;
uniform float uAlpha;
uniform int uTexSpace;      // 0 = world, 1 = local, 2 = mesh uv (cm)
uniform float uBump;
uniform float uReceiveShadow;

// Frame
uniform vec3 uEye;
uniform float uTime;
uniform float uOutScale;

// Lights
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform int uMainType;      // 0 none, 1 directional, 2 spot, 3 point
uniform vec3 uMainPos;
uniform vec3 uMainDir;      // direction the light travels
uniform vec3 uMainColor;
uniform vec2 uMainCone;     // cos(outer), cos(inner)
uniform float uMainRange;
uniform vec3 uFillDir;
uniform vec3 uFillColor;
uniform int uNumPoints;
uniform vec3 uPointPos[$MAX_POINTS];
uniform vec3 uPointColor[$MAX_POINTS];
uniform vec4 uPointSpot[$MAX_POINTS];  // direction xyz, cos(outer) (< -1 means omni)
uniform float uPointRange[$MAX_POINTS];

// Shadows
uniform sampler2DShadow uShadowMap;
uniform float uShadowOn;
uniform float uShadowSoft;
uniform vec2 uShadowTexel;

// Fake ambient occlusion
uniform int uNumAoPlanes;
uniform vec4 uAoPlanes[$MAX_AO_PLANES];
uniform float uAoPlaneRadius;
uniform int uNumAoSpheres;
uniform vec4 uAoSpheres[$MAX_AO_SPHERES];

// Fog
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uFogStart;

out vec4 oColor;

const float PI = 3.14159265;

vec3 toLinear(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = p * 2.03 + vec2(17.1, 9.2);
        a *= 0.5;
    }
    return s / 0.9375;
}

// Picks the 2D texture coordinates (cm) from the plane the surface mostly faces.
vec2 planar(vec3 p, vec3 n) {
    vec3 a = abs(n);
    if (a.y >= a.x && a.y >= a.z) return p.xz;
    if (a.x >= a.z) return vec2(p.z, p.y);
    return p.xy;
}

// Bump mapping from a scalar height field without tangents (Mikkelsen 2010).
vec3 bumpNormal(vec3 N, vec3 p, float h) {
    vec3 dpdx = dFdx(p);
    vec3 dpdy = dFdy(p);
    float dhdx = dFdx(h);
    float dhdy = dFdy(h);
    vec3 r1 = cross(dpdy, N);
    vec3 r2 = cross(N, dpdx);
    float det = dot(dpdx, r1);
    if (abs(det) < 1e-8) return N;
    vec3 grad = sign(det) * (dhdx * r1 + dhdy * r2);
    return normalize(abs(det) * N - grad);
}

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

// Interleaved gradient noise: per-pixel rotation for the shadow kernel.
float ign(vec2 px) { return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715)))); }

const vec2 POISSON[12] = vec2[12](
    vec2(-0.326, -0.406), vec2(-0.840, -0.074), vec2(-0.696, 0.457), vec2(-0.203, 0.621),
    vec2(0.962, -0.195), vec2(0.473, -0.480), vec2(0.519, 0.767), vec2(0.185, -0.893),
    vec2(0.507, 0.064), vec2(0.896, 0.412), vec2(-0.322, -0.933), vec2(-0.792, -0.598)
);

float shadowFactor() {
    if (uShadowOn < 0.5 || uReceiveShadow < 0.5) return 1.0;
    vec3 s = vShadowPos.xyz / vShadowPos.w;
    s = s * 0.5 + 0.5;
    if (vShadowPos.w <= 0.0 || s.x <= 0.0 || s.x >= 1.0 || s.y <= 0.0 || s.y >= 1.0 || s.z >= 1.0) return 1.0;
    float a = ign(gl_FragCoord.xy) * 6.2831853;
    mat2 rot = mat2(cos(a), sin(a), -sin(a), cos(a));
    float sum = 0.0;
    for (int i = 0; i < 12; i++) {
        vec2 o = rot * POISSON[i] * uShadowTexel * uShadowSoft;
        sum += texture(uShadowMap, vec3(s.xy + o, s.z));
    }
    return sum / 12.0;
}

float ambientOcclusion(vec3 P, vec3 N) {
    float ao = 1.0;
    for (int i = 0; i < $MAX_AO_PLANES; i++) {
        if (i >= uNumAoPlanes) break;
        vec4 pl = uAoPlanes[i];
        float d = dot(pl.xyz, P) + pl.w;
        float facing = 1.0 - max(dot(N, pl.xyz), 0.0);
        float occ = 1.0 - smoothstep(0.0, uAoPlaneRadius, d);
        ao *= 1.0 - 0.55 * occ * occ * facing;
    }
    for (int i = 0; i < $MAX_AO_SPHERES; i++) {
        if (i >= uNumAoSpheres) break;
        vec4 sp = uAoSpheres[i];
        vec3 d = sp.xyz - P;
        float l2 = max(dot(d, d), 1e-4);
        float l = sqrt(l2);
        // Analytic sphere occlusion (form factor), softened.
        float occ = clamp(dot(N, d / l) * (sp.w * sp.w) / l2, 0.0, 1.0);
        ao *= 1.0 - 0.8 * occ;
    }
    return ao;
}

float rangeAtten(float d, float range) {
    float x = d / range;
    float w = clamp(1.0 - x * x * x * x, 0.0, 1.0);
    return w * w / (d * d + 1.0);
}

vec3 brdf(vec3 N, vec3 V, vec3 L, vec3 diffC, vec3 F0, float shin) {
    float ndl = max(dot(N, L), 0.0);
    if (ndl <= 0.0) return vec3(0.0);
    vec3 H = normalize(L + V);
    float ndh = max(dot(N, H), 0.0);
    vec3 F = F0 + (1.0 - F0) * pow(1.0 - max(dot(H, V), 0.0), 5.0);
    vec3 spec = F * ((shin + 8.0) / 8.0) * pow(ndh, shin);
    return (diffC + spec) * ndl;
}

vec3 shade(vec3 albedo, float rough, float metal, vec3 N, vec3 V, vec3 P, float ao, float shadow) {
    vec3 diffC = albedo * (1.0 - metal);
    vec3 F0 = mix(vec3(0.08 * uSpecular), albedo, metal);
    float r4 = max(rough * rough * rough * rough, 0.0004);
    float shin = clamp(2.0 / r4 - 2.0, 1.0, 4000.0);

    vec3 amb = mix(uGroundColor, uSkyColor, N.y * 0.5 + 0.5);
    vec3 col = (diffC + F0 * (1.0 - rough) * 0.5) * amb * ao;

    if (uMainType > 0) {
        vec3 L;
        float att = 1.0;
        if (uMainType == 1) {
            L = -uMainDir;
        } else {
            vec3 d = uMainPos - P;
            float dist = length(d);
            L = d / max(dist, 0.001);
            att = rangeAtten(dist, uMainRange);
            if (uMainType == 2) att *= smoothstep(uMainCone.x, uMainCone.y, dot(-L, uMainDir));
        }
        col += brdf(N, V, L, diffC, F0, shin) * uMainColor * att * shadow;
    }
    col += brdf(N, V, -uFillDir, diffC, F0, shin) * uFillColor * (0.5 + 0.5 * ao);

    for (int i = 0; i < $MAX_POINTS; i++) {
        if (i >= uNumPoints) break;
        vec3 d = uPointPos[i] - P;
        float dist = length(d);
        vec3 L = d / max(dist, 0.001);
        float att = rangeAtten(dist, uPointRange[i]);
        vec4 sp = uPointSpot[i];
        if (sp.w > -1.5) att *= smoothstep(sp.w, mix(sp.w, 1.0, 0.35), dot(-L, sp.xyz));
        if (att > 0.0) col += brdf(N, V, L, diffC, F0, shin) * uPointColor[i] * att * (0.6 + 0.4 * ao);
    }

    float rim = pow(1.0 - max(dot(N, V), 0.0), uRim.w);
    col += toLinear(uRim.rgb) * rim;
    return col;
}

void main() {
    vec3 Ng = normalize(vNormal);
    if (!gl_FrontFacing) Ng = -Ng;
    vec3 V = normalize(uEye - vWorldPos);
    vec3 base = toLinear(uColor.rgb * vColor.rgb);
    vec3 base2 = toLinear(uColor2);
    float alpha = uColor.a * vColor.a * uAlpha;

    vec3 texP = uTexSpace == 1 ? vLocalPos : vWorldPos;
    vec3 texN = uTexSpace == 1 ? vLocalNormal : Ng;
    vec2 tuv = uTexSpace == 2 ? vUv : planar(texP, texN);

    vec3 albedo = base;
    float rough = uRoughness;
    float metal = uMetallic;
    float height = 0.0;
    float cavity = 1.0;
    vec3 emis = toLinear(uEmissive);
    vec3 col;

    if (uMode == 1) {
        // Unlit / emissive.
        col = base + emis;
        float distU = length(vWorldPos - uEye);
        float fogU = 1.0 - exp(-max(distU - uFogStart, 0.0) * uFogDensity);
        col = mix(col, toLinear(uFogColor) * step(0.5, uAlpha + 0.5), fogU);
        oColor = vec4(col * uOutScale, alpha);
        return;
    } else if (uMode == 3) {
        // Soft shadow blob (multiplicative darkening, alpha blended).
        float r = length(vUv - 0.5) * 2.0;
        float a = 1.0 - smoothstep(0.0, 1.0, r);
        oColor = vec4(0.0, 0.0, 0.0, a * a * alpha);
        return;
    } else if (uMode == 16) {
        // Volumetric light cone: brightest along the axis, fading toward the base and edges.
        float edge = pow(abs(dot(Ng, V)), 1.6);
        float fall = pow(clamp(1.0 - vUv.y, 0.0, 1.0), 1.5);
        float n = 0.75 + 0.25 * vnoise(vec2(vUv.x * 12.0, vUv.y * 3.0 - uTime * 0.15));
        col = base * edge * fall * n * uParams.x;
        float distB = length(vWorldPos - uEye);
        col *= exp(-max(distB - uFogStart, 0.0) * uFogDensity);
        oColor = vec4(col * uOutScale, 1.0);
        return;
    } else if (uMode == 2) {
        vec2 g = abs(fract(vUv / uParams.x + 0.5) - 0.5) * uParams.x;
        float d = min(g.x, g.y);
        float fw = max(fwidth(d), 0.0001);
        float line = 1.0 - smoothstep(uParams.y - fw, uParams.y + fw, d);
        float glow = exp(-d * uParams.z);
        emis += base2 * (line * 2.5 + glow * 0.5);
        height = -line * 0.05;
    } else if (uMode == 4) {
        emis += base2 * caustic(vUv, uTime * uParams.y) * uParams.x;
        height = fbm(vUv * 0.8) * 0.15;
    } else if (uMode == 5) {
        float r = length(vUv - 0.5) * 2.0;
        float x = r * uParams.x;
        float fw = max(fwidth(x), 0.0001);
        float tri = abs(fract(x * 0.5) - 0.5) * 2.0;
        float m = smoothstep(0.5 - fw, 0.5 + fw, tri);
        albedo = mix(base2, base, m);
        if (r > 1.01) albedo = base * 0.6;
        emis *= 1.0 - smoothstep(0.0, 0.3, r);
    } else if (uMode == 6) {
        if (vUv.x < 0.0) {
            albedo = base * 0.8;
            height = fbm(vWorldPos.xy * 2.0) * 0.05;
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
            vec3 wc = mix(base2, vec3(1.0, 0.7, 0.35), step(0.82, h));
            albedo = mix(base, base * 0.3, win);
            rough = mix(rough, 0.15, win);
            emis += win * lit * wc * (0.6 + 0.8 * h) * uParams.z;
            height = -win * 0.03;
        }
    } else if (uMode == 7) {
        float n = sin(vLocalPos.y * uParams.x + sin(vLocalPos.x * uParams.y + uTime * 0.05) * 1.6) * 0.5 + 0.5;
        n = n * 0.6 + 0.4 * fbm(vec2(vLocalPos.y * uParams.x * 2.0, vLocalPos.x * uParams.y * 0.6));
        albedo = mix(base, base2, n);
    } else if (uMode == 8) {
        float t = vUv.x;
        float bands = 0.5 + 0.5 * sin(t * 42.0) * sin(t * 13.0 + 1.0);
        bands = mix(bands, vnoise(vec2(t * 120.0, 0.5)), 0.35);
        float edge = smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.9, 1.0, t));
        albedo = base * (0.4 + 0.9 * bands);
        alpha *= edge * (0.3 + 0.6 * bands);
        rough = 0.9;
    } else if (uMode == 9) {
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
        albedo = mix(base * (0.85 + 0.3 * fbm(vUv * 1.5)), base * 0.3, street);
        rough = mix(0.8, 0.5, street);
        emis += base2 * (lineV + lineH) * 1.5;
    } else if (uMode == 10) {
        // Ceramic tiles: per-tile tint, optional checker, recessed grout, glossy glaze.
        float size = uParams.x;
        float gw = uParams.y;
        vec2 q = tuv / size;
        vec2 id = floor(q);
        vec2 f = fract(q);
        float edge = min(min(f.x, 1.0 - f.x), min(f.y, 1.0 - f.y)) * size;
        float fw = max(fwidth(edge), 0.0001);
        float grout = 1.0 - smoothstep(gw * 0.5 - fw, gw * 0.5 + fw, edge);
        float checker = mod(id.x + id.y, 2.0) * uParams.z;
        vec3 tile = mix(base, base2, checker);
        tile *= 1.0 + uParams.w * (hash12(id) - 0.5);
        tile *= 0.9 + 0.1 * fbm(tuv * 0.25 + id * 3.1);
        albedo = mix(tile, base * 0.22, grout);
        float stain = smoothstep(0.55, 0.85, fbm(tuv * 0.02));
        albedo *= 1.0 - 0.25 * stain;
        rough = mix(uRoughness + 0.15 * fbm(tuv * 0.6), 0.95, grout);
        height = smoothstep(0.0, gw * 1.6, edge) * 0.4 + fbm(tuv * 1.7) * 0.03;
        cavity = mix(1.0, 0.6, grout);
    } else if (uMode == 11) {
        // Wood planks with grain, growth rings and dark seams.
        vec2 q = uParams.w > 0.5 ? tuv.yx : tuv;
        float pw = uParams.x;
        float pl = uParams.y;
        float row = floor(q.x / pw);
        float off = hash12(vec2(row, 3.7)) * pl;
        float colI = floor((q.y + off) / pl);
        float h = hash12(vec2(row, colI));
        vec2 lp = vec2(fract(q.x / pw) * pw, fract((q.y + off) / pl) * pl);
        float g = fbm(vec2(lp.x * 0.7 + h * 13.0, q.y * 0.035 + h * 5.0));
        float rings = fract((lp.x * 0.25 + g * 2.5 + h * 7.0) * uParams.z);
        rings = smoothstep(0.0, 0.85, rings) * smoothstep(1.0, 0.85, rings);
        float fine = vnoise(vec2(lp.x * 6.0, q.y * 0.25 + h * 40.0));
        vec3 wood = mix(base2, base, 0.35 + 0.45 * rings + 0.2 * fine);
        wood *= 0.85 + 0.3 * h;
        float seamD = min(min(lp.x, pw - lp.x), min(lp.y, pl - lp.y));
        float fw = max(fwidth(seamD), 0.0001);
        float seam = 1.0 - smoothstep(0.06 - fw, 0.06 + fw, seamD);
        albedo = mix(wood, base2 * 0.15, seam);
        rough = uRoughness + 0.15 * fine;
        height = (1.0 - seam) * 0.3 + rings * 0.04 + fine * 0.02;
        cavity = mix(1.0, 0.5, seam);
    } else if (uMode == 12) {
        // Plaster: soft blotches and fine grain.
        float s = uParams.x;
        float blot = fbm(tuv * 0.015 * s);
        albedo = base * (0.88 + 0.16 * blot) * (0.985 + 0.015 * vnoise(tuv * 2.0));
        float dirt = smoothstep(0.6, 0.9, fbm(tuv * 0.004 * s + 7.0));
        albedo = mix(albedo, albedo * base2, dirt * uParams.y);
        height = fbm(tuv * 0.6) * 0.35 + vnoise(tuv * 4.0) * 0.03;
        rough = uRoughness;
    } else if (uMode == 13) {
        // Concrete: speckles, stains, pores.
        float n = fbm(tuv * 0.06);
        albedo = base * (0.75 + 0.35 * n);
        float speck = step(0.9, hash12(floor(tuv * 6.0)));
        albedo *= 1.0 - 0.25 * speck;
        float stain = smoothstep(0.5, 0.8, fbm(tuv * 0.01 + 3.0));
        albedo = mix(albedo, albedo * base2, stain);
        height = fbm(tuv * 0.9) * 0.3 - speck * 0.05;
        rough = uRoughness + 0.1 * n;
    } else if (uMode == 14) {
        // Brushed metal.
        vec2 q = uParams.w > 0.5 ? tuv.yx : tuv;
        float streak = vnoise(vec2(q.x * 0.3, q.y * 40.0)) * 0.6 + vnoise(vec2(q.x * 1.3, q.y * 90.0)) * 0.4;
        albedo = base * (0.8 + 0.25 * streak);
        metal = 1.0;
        rough = uRoughness + 0.12 * streak;
        height = streak * 0.02;
    } else if (uMode == 15) {
        // Irregular stone blocks with recessed mortar.
        vec2 q = tuv;
        float bh = uParams.y;
        float row = floor(q.y / bh);
        float bw = uParams.x * (0.8 + 0.4 * hash12(vec2(row, 1.3)));
        float shift = hash12(vec2(row, 7.7)) * bw;
        float colI = floor((q.x + shift) / bw);
        vec2 id = vec2(colI, row);
        vec2 lp = vec2(fract((q.x + shift) / bw) * bw, fract(q.y / bh) * bh);
        float edge = min(min(lp.x, bw - lp.x), min(lp.y, bh - lp.y));
        edge += (fbm(q * 0.15) - 0.5) * uParams.z * 0.8;
        float fw = max(fwidth(edge), 0.0001);
        float mortar = 1.0 - smoothstep(uParams.z - fw, uParams.z + fw * 2.0, edge);
        float h = hash12(id);
        float surf = fbm(q * 0.12 + id * 5.0);
        vec3 stone = mix(base, base2, h) * (0.7 + 0.5 * surf);
        albedo = mix(stone, base * 0.25, mortar);
        float moss = smoothstep(0.62, 0.85, fbm(q * 0.02 + 11.0)) * uParams.w;
        albedo = mix(albedo, vec3(0.03, 0.05, 0.015), moss * 0.6);
        rough = mix(uRoughness, 1.0, mortar);
        height = (1.0 - mortar) * (0.7 + 0.6 * surf) + smoothstep(0.0, 3.0, edge) * 0.8;
        cavity = mix(1.0, 0.45, mortar);
    } else if (uMode == 17) {
        // Book spines: gold bands and leather grain; non-spine faces have uv < 0.
        float leather = fbm(vLocalPos.xy * 6.0 + vColor.rg * 50.0);
        albedo = base * (0.8 + 0.3 * leather);
        rough = 0.55 + 0.2 * leather;
        if (vUv.x >= 0.0) {
            float v = vUv.y;
            float band = step(0.08, v) * step(v, 0.11) + step(0.86, v) * step(v, 0.89)
                + step(0.45, v) * step(v, 0.55) * step(0.5, fract(vColor.b * 17.0)) * 0.6;
            albedo = mix(albedo, vec3(0.6, 0.42, 0.12), clamp(band, 0.0, 1.0));
            metal = band > 0.5 ? 0.9 : 0.0;
            rough = mix(rough, 0.35, band);
        } else if (vUv.x > -1.5) {
            // Page block: fine horizontal lines.
            float lines = 0.9 + 0.1 * sin(vLocalPos.y * 60.0 + vLocalPos.x * 3.0);
            albedo = vec3(0.78, 0.72, 0.6) * lines;
            rough = 0.9;
        }
    } else if (uMode == 18) {
        // Woven fabric / rug with a border pattern.
        vec2 q = tuv;
        float weave = 0.5 + 0.5 * sin(q.x * 18.0) * sin(q.y * 18.0);
        float n = fbm(q * 0.15);
        vec2 c = abs(vUv - 0.5) * 2.0;
        float border = step(0.82, max(c.x, c.y)) - step(0.9, max(c.x, c.y));
        float motif = step(0.5, fract((c.x + c.y) * 3.0)) * step(max(c.x, c.y), 0.7);
        albedo = base * (0.75 + 0.25 * weave) * (0.85 + 0.3 * n);
        albedo = mix(albedo, base2, clamp(border + motif * uParams.x, 0.0, 1.0));
        rough = 0.95;
        height = weave * 0.08;
    }

    vec3 N = Ng;
    if (uBump > 0.0 && height != 0.0) N = bumpNormal(Ng, vWorldPos, height * uBump);

    float ao = ambientOcclusion(vWorldPos, Ng) * cavity;
    float sh = shadowFactor();
    col = shade(albedo, clamp(rough, 0.03, 1.0), metal, N, V, vWorldPos, ao, sh) + emis;

    float dist = length(vWorldPos - uEye);
    float fogF = 1.0 - exp(-max(dist - uFogStart, 0.0) * uFogDensity);
    col = mix(col, toLinear(uFogColor), fogF);
    oColor = vec4(col * uOutScale, alpha);
}
"""

    /** Depth-only pass for the shadow map. */
    val DEPTH_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
uniform mat4 uModel;
uniform mat4 uLightVP;
$WAVE
void main() {
    gl_Position = uLightVP * uModel * vec4(applyWave(aPos), 1.0);
}
"""

    val DEPTH_FS = """#version 300 es
precision mediump float;
void main() {}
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
uniform float uIntensity;
uniform float uOutScale;
out vec4 oColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float a;
    if (uStyle == 1) {
        float r = sqrt(r2);
        a = smoothstep(0.6, 0.92, r) * (1.0 - smoothstep(0.92, 1.0, r)) + 0.12;
        a += (1.0 - smoothstep(0.0, 0.28, length(p - vec2(-0.35, -0.35)))) * 0.9;
    } else if (uStyle == 2) {
        a = exp(-r2 * 18.0) + exp(-r2 * 3.0) * 0.22;
    } else {
        a = exp(-r2 * 4.0) * (1.0 - r2);
    }
    float k = vColor.a * a;
    vec3 lin = pow(max(vColor.rgb, vec3(0.0)), vec3(2.2));
    oColor = vec4(lin * k * uIntensity * uOutScale, k);
}
"""

    /** Fullscreen triangle for post-processing. */
    val POST_VS = """#version 300 es
out vec2 vUv;
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    vUv = p;
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""

    /** Bloom prefilter: soft-knee threshold + 13-tap-ish downsample. */
    val BLOOM_PREFILTER_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform float uThreshold;
uniform float uInvOutScale;
out vec4 oColor;
void main() {
    vec2 t = uTexel;
    vec3 c = texture(uTex, vUv).rgb * 0.5;
    c += texture(uTex, vUv + vec2(-t.x, -t.y)).rgb * 0.125;
    c += texture(uTex, vUv + vec2(t.x, -t.y)).rgb * 0.125;
    c += texture(uTex, vUv + vec2(-t.x, t.y)).rgb * 0.125;
    c += texture(uTex, vUv + vec2(t.x, t.y)).rgb * 0.125;
    c *= uInvOutScale;
    float br = max(c.r, max(c.g, c.b));
    float knee = uThreshold * 0.5;
    float soft = clamp(br - uThreshold + knee, 0.0, 2.0 * knee);
    soft = soft * soft / (4.0 * knee + 0.0001);
    float contrib = max(soft, br - uThreshold) / max(br, 0.0001);
    c = min(c * contrib, vec3(40.0));
    // Stored with the same output scale as the scene so LDR fallbacks keep their headroom.
    oColor = vec4(c / uInvOutScale, 1.0);
}
"""

    /** Dual-filter (Kawase) downsample. */
    val BLOOM_DOWN_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uTexel;
out vec4 oColor;
void main() {
    vec2 h = uTexel * 0.5;
    vec3 c = texture(uTex, vUv).rgb * 4.0;
    c += texture(uTex, vUv - h).rgb;
    c += texture(uTex, vUv + h).rgb;
    c += texture(uTex, vUv + vec2(h.x, -h.y)).rgb;
    c += texture(uTex, vUv - vec2(h.x, -h.y)).rgb;
    oColor = vec4(c / 8.0, 1.0);
}
"""

    /** Dual-filter (Kawase) upsample, blended additively onto the larger level. */
    val BLOOM_UP_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uTexel;
out vec4 oColor;
void main() {
    vec2 h = uTexel * 0.5;
    vec3 c = texture(uTex, vUv + vec2(-h.x * 2.0, 0.0)).rgb;
    c += texture(uTex, vUv + vec2(-h.x, h.y)).rgb * 2.0;
    c += texture(uTex, vUv + vec2(0.0, h.y * 2.0)).rgb;
    c += texture(uTex, vUv + vec2(h.x, h.y)).rgb * 2.0;
    c += texture(uTex, vUv + vec2(h.x * 2.0, 0.0)).rgb;
    c += texture(uTex, vUv + vec2(h.x, -h.y)).rgb * 2.0;
    c += texture(uTex, vUv + vec2(0.0, -h.y * 2.0)).rgb;
    c += texture(uTex, vUv + vec2(-h.x, -h.y)).rgb * 2.0;
    oColor = vec4(c / 12.0, 1.0);
}
"""

    /** Final composite: HDR + bloom -> exposure -> ACES tone map -> gamma -> vignette -> fade -> dither. */
    val COMPOSITE_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uScene;
uniform sampler2D uBloom;
uniform float uInvOutScale;
uniform float uBloomStrength;
uniform float uExposure;
uniform float uVignette;
uniform float uFade;
uniform vec2 uAspect;
out vec4 oColor;

vec3 aces(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec3 hdr = texture(uScene, vUv).rgb * uInvOutScale;
    hdr += texture(uBloom, vUv).rgb * uInvOutScale * uBloomStrength;
    vec3 c = aces(hdr * uExposure);
    c = pow(c, vec3(1.0 / 2.2));
    vec2 d = (vUv - 0.5) * 2.0 * uAspect;
    float v = smoothstep(0.55, 1.65, length(d));
    c *= 1.0 - v * uVignette;
    c *= 1.0 - uFade;
    // Ordered-ish dither to hide banding in dark gradients.
    float n = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    c += (n - 0.5) / 255.0;
    oColor = vec4(c, 1.0);
}
"""
}
