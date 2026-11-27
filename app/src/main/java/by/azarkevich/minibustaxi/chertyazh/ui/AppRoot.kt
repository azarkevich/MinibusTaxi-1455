package by.azarkevich.minibustaxi.chertyazh.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import by.azarkevich.minibustaxi.chertyazh.Analytics
import by.azarkevich.minibustaxi.chertyazh.MainViewModel
import by.azarkevich.minibustaxi.chertyazh.ui.theme.ChertyazhTheme

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private const val SCREEN_HOME = "home"
private const val SCREEN_SETTINGS = "settings"
private const val SCREEN_ABOUT = "about"

@Composable
fun AppRoot(vm: MainViewModel = viewModel()) {
    val schedule by vm.schedule.collectAsStateWithLifecycle()
    val scheduleSource by vm.scheduleSource.collectAsStateWithLifecycle()
    val location by vm.location.collectAsStateWithLifecycle()
    val showTerminal by vm.showTerminal.collectAsStateWithLifecycle()
    val cardPause by vm.cardPause.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val now by rememberClock()
    val today by rememberToday()
    val brokenCards = remember(cardPause, today) { cardPause.brokenOn(today) }
    var screen by rememberSaveable { mutableStateOf(SCREEN_HOME) }
    var selectedStopId by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionGranted by rememberSaveable { mutableStateOf(vm.hasPermission()) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result.values.any { it }
        permissionGranted = granted
        vm.onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        if (vm.hasPermission()) {
            permissionGranted = true
            vm.onPermissionResult(true)
        } else {
            launcher.launch(LOCATION_PERMISSIONS)
        }
    }

    BackHandler(enabled = selectedStopId != null) { selectedStopId = null }
    BackHandler(enabled = screen != SCREEN_HOME) { screen = SCREEN_HOME }

    val screenName = when {
        selectedStopId != null -> "stop"
        screen == SCREEN_SETTINGS -> "settings"
        screen == SCREEN_ABOUT -> "about"
        else -> "home"
    }
    LaunchedEffect(screenName) { Analytics.screen(screenName) }

    ChertyazhTheme {
        val stopId = selectedStopId
        when {
            screen == SCREEN_SETTINGS -> SettingsScreen(
                schedule = schedule,
                showTerminal = showTerminal,
                brokenCards = brokenCards,
                onShowTerminalChange = vm::setShowTerminal,
                onCardWorkingChange = { variant, working -> vm.setCardWorking(variant, working, today) },
                onBack = { screen = SCREEN_HOME },
            )

            screen == SCREEN_ABOUT -> AboutScreen(
                revision = schedule.revision,
                source = scheduleSource,
                onBack = { screen = SCREEN_HOME },
            )

            stopId != null -> StopScreen(
                schedule = schedule,
                stopId = stopId,
                now = now,
                showTerminal = showTerminal,
                brokenCards = brokenCards,
                favorite = stopId in favorites,
                onToggleFavorite = { vm.toggleFavorite(stopId) },
                onBack = { selectedStopId = null },
            )

            else -> HomeScreen(
                schedule = schedule,
                location = location,
                permissionGranted = permissionGranted,
                now = now,
                showTerminal = showTerminal,
                brokenCards = brokenCards,
                favorites = favorites,
                onOpenStop = {
                    Analytics.event("stop_opened", "stop_id" to it)
                    selectedStopId = it
                },
                onToggleFavorite = vm::toggleFavorite,
                onRequestLocation = { launcher.launch(LOCATION_PERMISSIONS) },
                onOpenSettings = { screen = SCREEN_SETTINGS },
                onOpenAbout = { screen = SCREEN_ABOUT },
            )
        }
    }
}
