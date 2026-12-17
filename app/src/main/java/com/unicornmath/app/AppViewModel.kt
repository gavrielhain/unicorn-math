package com.unicornmath.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unicornmath.app.data.Store
import com.unicornmath.app.game.GameState
import com.unicornmath.app.learn.Game
import com.unicornmath.app.update.Release
import com.unicornmath.app.update.Updater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface Screen {
    data object Splash : Screen
    data object Hatch : Screen
    data object Hub : Screen
    data object Map : Screen
    data object Games : Screen
    data class Play(val game: Game, val islandId: Int? = null) : Screen
    data object Shop : Screen
    data object Parents : Screen
}

/** Progress of an app update, shown in the update dialog. */
sealed interface UpdateUi {
    data object None : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val release: Release) : UpdateUi
    data class Downloading(val release: Release, val progress: Float) : UpdateUi
    data class NeedPermission(val file: File) : UpdateUi
    data object Failed : UpdateUi
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store.get(app)

    val state: StateFlow<GameState> = store.data.stateIn(viewModelScope, SharingStarted.Eagerly, GameState())
    private val _loaded = MutableStateFlow(false)
    val loaded = _loaded.asStateFlow()

    private val _screen = MutableStateFlow<Screen>(Screen.Splash)
    val screen = _screen.asStateFlow()

    private val _update = MutableStateFlow<UpdateUi>(UpdateUi.None)
    val update = _update.asStateFlow()
    private var updateDismissed = false

    init {
        viewModelScope.launch {
            store.data.first()
            _loaded.value = true
        }
        Updater.cleanup(app)
    }

    fun go(s: Screen) { _screen.value = s }

    fun edit(f: (GameState) -> GameState) {
        viewModelScope.launch { store.updateData(f) }
    }

    /** Automatic check (at most every few hours). Results are only shown on the hub. */
    fun autoCheckUpdates() {
        val now = System.currentTimeMillis()
        if (updateDismissed || now - state.value.settings.lastUpdateCheck < CHECK_INTERVAL_MS) return
        viewModelScope.launch {
            val rel = Updater.check()
            edit { it.copy(settings = it.settings.copy(lastUpdateCheck = now)) }
            if (rel != null) _update.value = UpdateUi.Available(rel)
        }
    }

    /** Manual check from the parents' area. */
    fun checkUpdatesNow() {
        _update.value = UpdateUi.Checking
        updateDismissed = false
        viewModelScope.launch {
            val rel = Updater.check()
            edit { it.copy(settings = it.settings.copy(lastUpdateCheck = System.currentTimeMillis())) }
            _update.value = if (rel != null) UpdateUi.Available(rel) else UpdateUi.UpToDate
        }
    }

    fun dismissUpdate() {
        updateDismissed = true
        _update.value = UpdateUi.None
    }

    fun startUpdate(rel: Release) {
        val ctx = getApplication<Application>()
        _update.value = UpdateUi.Downloading(rel, 0f)
        viewModelScope.launch {
            val file = Updater.download(ctx, rel) { p -> _update.value = UpdateUi.Downloading(rel, p) }
            if (file == null) { _update.value = UpdateUi.Failed; return@launch }
            installOrAsk(file)
        }
    }

    fun installOrAsk(file: File) {
        val ctx = getApplication<Application>()
        if (Updater.canInstall(ctx)) {
            _update.value = UpdateUi.None
            Updater.install(ctx, file)
        } else {
            _update.value = UpdateUi.NeedPermission(file)
        }
    }

    /** Called when the app returns to the foreground (e.g. from the permission screen). */
    fun onResumed() {
        val u = _update.value
        if (u is UpdateUi.NeedPermission && Updater.canInstall(getApplication())) installOrAsk(u.file)
    }

    companion object {
        const val CHECK_INTERVAL_MS = 4L * 60 * 60 * 1000
    }
}
