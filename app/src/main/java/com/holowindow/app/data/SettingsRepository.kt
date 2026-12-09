package com.holowindow.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "holo_settings")

/** All user-adjustable settings plus a little persisted app state. */
data class AppSettings(
    val effectStrength: Float = 1f,
    val sceneDepth: Float = 1f,
    val smoothing: Float = 0.5f,
    val debug: Boolean = false,
    val theme: Int = 0,
    val gyroParallax: Boolean = true,
    val invertX: Boolean = false,
    /** Face box width / image width measured at the calibration distance (0 = not calibrated). */
    val baselineFaceRatio: Float = 0f,
    val tutorialDone: Boolean = false,
    val cameraDeclined: Boolean = false,
    val lastScene: Int = 0,
    /** Rendering quality: 0 = high, 1 = medium, 2 = low (see engine.Quality). */
    val quality: Int = 0,
    /** Which eye the view is computed for: 0 = between the eyes, 1 = right eye, 2 = left eye. */
    val viewEye: Int = 0,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val effect = floatPreferencesKey("effect_strength")
        val depth = floatPreferencesKey("scene_depth")
        val smoothing = floatPreferencesKey("smoothing")
        val debug = booleanPreferencesKey("debug")
        val theme = intPreferencesKey("theme")
        val gyro = booleanPreferencesKey("gyro_parallax")
        val invertX = booleanPreferencesKey("invert_x")
        val baseline = floatPreferencesKey("baseline_face_ratio")
        val tutorial = booleanPreferencesKey("tutorial_done")
        val declined = booleanPreferencesKey("camera_declined")
        val lastScene = intPreferencesKey("last_scene")
        val quality = intPreferencesKey("quality")
        val viewEye = intPreferencesKey("view_eye")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            effectStrength = p[Keys.effect] ?: d.effectStrength,
            sceneDepth = p[Keys.depth] ?: d.sceneDepth,
            smoothing = p[Keys.smoothing] ?: d.smoothing,
            debug = p[Keys.debug] ?: d.debug,
            theme = p[Keys.theme] ?: d.theme,
            gyroParallax = p[Keys.gyro] ?: d.gyroParallax,
            invertX = p[Keys.invertX] ?: d.invertX,
            baselineFaceRatio = p[Keys.baseline] ?: d.baselineFaceRatio,
            tutorialDone = p[Keys.tutorial] ?: d.tutorialDone,
            cameraDeclined = p[Keys.declined] ?: d.cameraDeclined,
            lastScene = p[Keys.lastScene] ?: d.lastScene,
            quality = p[Keys.quality] ?: d.quality,
            viewEye = p[Keys.viewEye] ?: d.viewEye,
        )
    }

    suspend fun save(s: AppSettings) {
        context.dataStore.edit { p ->
            p[Keys.effect] = s.effectStrength
            p[Keys.depth] = s.sceneDepth
            p[Keys.smoothing] = s.smoothing
            p[Keys.debug] = s.debug
            p[Keys.theme] = s.theme
            p[Keys.gyro] = s.gyroParallax
            p[Keys.invertX] = s.invertX
            p[Keys.baseline] = s.baselineFaceRatio
            p[Keys.tutorial] = s.tutorialDone
            p[Keys.declined] = s.cameraDeclined
            p[Keys.lastScene] = s.lastScene
            p[Keys.quality] = s.quality
            p[Keys.viewEye] = s.viewEye
        }
    }
}
