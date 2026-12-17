package com.unicornmath.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.unicornmath.app.audio.Sound
import com.unicornmath.app.ui.App
import com.unicornmath.app.ui.theme.UnicornTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Sound.init(this)
        com.unicornmath.app.ui.Speech.init(this)
        setContent { UnicornTheme { App(vm) } }
    }

    override fun onResume() {
        super.onResume()
        vm.onResumed()
        com.unicornmath.app.audio.Music.setPlaying(vm.state.value.settings.music)
    }

    override fun onPause() {
        super.onPause()
        com.unicornmath.app.audio.Music.setPlaying(false)
        com.unicornmath.app.ui.Speech.stop()
    }
}
