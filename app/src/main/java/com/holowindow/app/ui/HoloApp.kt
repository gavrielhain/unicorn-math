package com.holowindow.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import com.holowindow.app.MainActivity

enum class Screen { SPLASH, TUTORIAL, PERMISSION, CALIBRATION, MAIN }

/** Root composable: the GL window underneath, and the flow of screens on top of it. */
@Composable
fun HoloApp(act: MainActivity) {
    HoloUiTheme {
        val settings by act.settings.collectAsState()
        var screen by rememberSaveable { mutableStateOf(Screen.SPLASH) }
        var cameraAllowed by remember { mutableStateOf(act.hasCameraPermission()) }
        var showTip by remember { mutableStateOf(true) }

        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            cameraAllowed = granted
            if (granted) {
                act.updateSettings { it.copy(cameraDeclined = false) }
                screen = Screen.CALIBRATION
            } else {
                act.updateSettings { it.copy(cameraDeclined = true, tutorialDone = true) }
                screen = Screen.MAIN
            }
        }

        fun requestCamera() {
            val permanentlyDenied = settings.cameraDeclined &&
                !ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.CAMERA)
            if (permanentlyDenied) {
                // The system will not show the dialog again: open the app's settings page instead.
                act.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", act.packageName, null))
                )
            } else {
                launcher.launch(Manifest.permission.CAMERA)
            }
        }

        // Start head tracking as soon as the camera is allowed.
        LaunchedEffect(cameraAllowed) {
            if (cameraAllowed) act.tracker.start(act)
        }
        // Coming back from system settings with the permission granted.
        LaunchedEffect(screen) {
            if (!cameraAllowed && act.hasCameraPermission()) cameraAllowed = true
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(factory = { act.glView }, modifier = Modifier.fillMaxSize())

            AnimatedContent(
                targetState = screen,
                transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(450)) },
                label = "screens",
            ) { s ->
                when (s) {
                    Screen.SPLASH -> SplashScreen {
                        screen = when {
                            !settings.tutorialDone -> Screen.TUTORIAL
                            !cameraAllowed && !settings.cameraDeclined -> Screen.PERMISSION
                            else -> Screen.MAIN
                        }
                    }
                    Screen.TUTORIAL -> TutorialScreen {
                        screen = if (cameraAllowed) Screen.CALIBRATION else Screen.PERMISSION
                    }
                    Screen.PERMISSION -> PermissionScreen(
                        onAllow = { requestCamera() },
                        onSkip = {
                            act.updateSettings { it.copy(cameraDeclined = true, tutorialDone = true) }
                            screen = Screen.MAIN
                        },
                    )
                    Screen.CALIBRATION -> CalibrationScreen(act) {
                        showTip = true
                        screen = Screen.MAIN
                    }
                    Screen.MAIN -> MainScreen(
                        act, settings, cameraAllowed, showTip,
                        onRecalibrate = { if (cameraAllowed) screen = Screen.CALIBRATION else requestCamera() },
                        onTutorial = { screen = Screen.TUTORIAL },
                        onEnableCamera = { requestCamera() },
                    )
                }
            }
        }
    }
}
