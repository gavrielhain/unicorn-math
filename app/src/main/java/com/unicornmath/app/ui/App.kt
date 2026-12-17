package com.unicornmath.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unicornmath.app.AppViewModel
import com.unicornmath.app.Screen
import com.unicornmath.app.art.Area
import com.unicornmath.app.art.drawHome
import com.unicornmath.app.game.Catalog
import com.unicornmath.app.game.Dates
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Islands
import com.unicornmath.app.ui.play.PlayScreen
import com.unicornmath.app.ui.play.RaceScreen
import com.unicornmath.app.ui.play.Session
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.unicornmath.app.ui.theme.Magic
import com.unicornmath.app.update.Updater
import java.util.Calendar

/** Root of the app: picks the current screen and shows the update dialog on the hub. */
@Composable
fun App(vm: AppViewModel) {
    val s by vm.state.collectAsState()
    val loaded by vm.loaded.collectAsState()
    val screen by vm.screen.collectAsState()
    val update by vm.update.collectAsState()
    val ctx = LocalContext.current

    LaunchedEffect(loaded, s.profile.hatched) {
        if (loaded && screen == Screen.Splash) vm.go(if (s.profile.hatched) Screen.Hub else Screen.Hatch)
    }
    LaunchedEffect(s.settings.sound, s.settings.haptics) {
        com.unicornmath.app.audio.Sound.soundOn = s.settings.sound
        com.unicornmath.app.audio.Sound.hapticsOn = s.settings.haptics
    }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(s.settings.music, loaded) {
        if (loaded && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) com.unicornmath.app.audio.Music.setPlaying(s.settings.music)
    }
    LaunchedEffect(screen) { if (screen == Screen.Hub) vm.autoCheckUpdates() }

    BackHandler(enabled = screen != Screen.Hub && screen != Screen.Splash && screen != Screen.Hatch) {
        val sc = screen
        vm.go(if (sc is Screen.Play && sc.islandId != null) Screen.Map else Screen.Hub)
    }

    AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { sc ->
        when (sc) {
            Screen.Splash -> SplashScreen()
            Screen.Hatch -> HatchScreen(onDone = { p ->
                vm.edit { it.copy(profile = p, stars = it.stars + START_STARS, lastFedAt = System.currentTimeMillis()) }
                vm.go(Screen.Hub)
            })
            Screen.Hub -> {
                val today = Dates.today()
                HubScreen(
                    s, Calendar.getInstance().get(Calendar.HOUR_OF_DAY), today,
                    onMap = { vm.go(Screen.Map) },
                    onGames = { vm.go(Screen.Games) },
                    onShop = { vm.go(Screen.Shop) },
                    onParents = { vm.go(Screen.Parents) },
                    onClaimGift = { vm.edit { it.copy(stars = it.stars + GIFT_STARS, totalStars = it.totalStars + GIFT_STARS, giftClaimedDate = today) } },
                    onCelebrated = { st -> vm.edit { it.copy(celebratedStage = st) } },
                )
            }
            Screen.Parents -> ParentsRoute(vm)
            Screen.Map -> MapScreen(s, onIsland = { vm.go(Screen.Play(it.game, it.id)) }, onBack = { vm.go(Screen.Hub) })
            Screen.Games -> GamesScreen(Catalog.lookOf(s), onGame = { vm.go(Screen.Play(it)) }, onBack = { vm.go(Screen.Hub) })
            is Screen.Play -> PlayRoute(vm, sc)
            Screen.Shop -> ShopScreen(s, vm::edit, onBack = { vm.go(Screen.Hub) })
            else -> ComingSoon { vm.go(Screen.Hub) }
        }
    }

    if (screen == Screen.Hub || screen == Screen.Parents) {
        UpdateDialog(
            update,
            onUpdate = { vm.startUpdate(it) },
            onLater = { vm.dismissUpdate() },
            onOpenSettings = { (ctx as? Activity)?.let { Updater.openInstallPermission(it) } },
        )
    }
}

const val START_STARS = 15

/** Runs rounds of one game (a new round each time she taps "עוד סיבוב"). */
@Composable
private fun PlayRoute(vm: AppViewModel, sc: Screen.Play) {
    val s by vm.state.collectAsState()
    var round by remember { mutableIntStateOf(0) }
    val island = sc.islandId?.let { id -> Islands.all.firstOrNull { it.id == id } }
    val session = remember(sc, round) {
        Session(sc.game, island, { vm.state.value }, vm::edit, rounds = if (sc.game == Game.RACE) 10 else 8).also { it.start() }
    }
    val look = Catalog.lookOf(s)
    val home = { vm.go(if (island != null) Screen.Map else Screen.Hub) }
    if (sc.game == Game.RACE) RaceScreen(session, look, s.settings.raceTimer, home, { round++ })
    else PlayScreen(session, look, home, { round++ })
}

@Composable
fun SplashScreen() {
    val t = rememberTime()
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawHome(Area.MEADOW, false, t) }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("קסם החשבון", style = MaterialTheme.typography.displayMedium, color = Magic.Ink)
            Text("🦄✨", style = MaterialTheme.typography.displaySmall)
        }
    }
}

/** Screen header with a back button. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In RTL "back" points to the right.
        MagicButton("→", Modifier.size(56.dp), color = Magic.Lavender, height = 56.dp, fontSize = 26, onClick = onBack)
        Spacer(Modifier.size(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Magic.Ink, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun ComingSoon(onBack: () -> Unit) {
    val t = rememberTime()
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawHome(Area.CLOUDS, false, t) }
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("", onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                SpeechBubble("הקסם הזה עוד בהכנה... ✨\nבקרוב!")
            }
        }
    }
}

@Composable
private fun ParentsRoute(vm: AppViewModel) {
    val s by vm.state.collectAsState()
    var open by remember { mutableStateOf(false) }
    if (!open) ParentsGate(s.settings.pin, onOpen = { open = true }, onBack = { vm.go(Screen.Hub) })
    else ParentsScreen(s, onSettings = { f -> vm.edit { it.copy(settings = f(it.settings)) } }, onCheckUpdates = { vm.checkUpdatesNow() }, onBack = { vm.go(Screen.Hub) })
}
