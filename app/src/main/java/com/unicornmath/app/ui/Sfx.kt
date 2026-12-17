package com.unicornmath.app.ui

import com.unicornmath.app.audio.Sound

/** Short names for UI sound + haptic feedback. */
object Sfx {
    fun tap() { Sound.play("tap"); Sound.haptic() }
    fun correct() { Sound.play("correct"); Sound.haptic(true) }
    fun wrong() { Sound.play("boop") }
    fun star() = Sound.play("star")
    fun fanfare() { Sound.play("fanfare"); Sound.haptic(true) }
    fun giggle() = Sound.play("giggle")
    fun pop() = Sound.play("pop")
    fun whoosh() = Sound.play("whoosh")
    fun chew() = Sound.play("chew")
}
