package com.unicornmath.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.unicornmath.app.ui.theme.Magic
import com.unicornmath.app.ui.theme.UnicornTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UnicornTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Magic.SkyTop, Magic.Lavender, Magic.Pink))),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("קסם החשבון", style = MaterialTheme.typography.displayLarge, color = Magic.Ink)
                    Text("גרסה ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge, color = Magic.InkSoft)
                }
            }
        }
    }
}
