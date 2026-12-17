package com.unicornmath.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Plays the synthesized sound effects and light haptics. */
object Sound {
    @Volatile var soundOn = true
    @Volatile var hapticsOn = true
    private var vibrator: Vibrator? = null
    private val worker = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "sfx").apply { isDaemon = true } }
    private val cache = HashMap<String, ShortArray>()

    fun init(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        // Render the sounds in the background so the first play is instant.
        worker.execute { for ((k, g) in generators) cache.getOrPut(k) { g() } }
    }

    private val generators = mapOf(
        "tap" to Synth::tap, "correct" to Synth::correct, "boop" to Synth::boop, "star" to Synth::star,
        "fanfare" to Synth::fanfare, "giggle" to Synth::giggle, "pop" to Synth::pop, "whoosh" to Synth::whoosh, "chew" to Synth::chew,
    )

    fun play(name: String) {
        if (!soundOn) return
        val gen = generators[name] ?: return
        worker.execute {
            try {
                val pcm = synchronized(cache) { cache.getOrPut(name) { gen() } }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Synth.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val ms = pcm.size * 1000L / Synth.RATE + 150
                worker.schedule({ try { track.release() } catch (_: Exception) {} }, ms, TimeUnit.MILLISECONDS)
            } catch (_: Throwable) {
                // Sound is a nice-to-have; never crash because of it.
            }
        }
    }

    fun haptic(strong: Boolean = false) {
        if (!hapticsOn) return
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(if (strong) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK))
            else v.vibrate(VibrationEffect.createOneShot(if (strong) 40 else 15, if (strong) 180 else 80))
        } catch (_: Throwable) {}
    }
}
