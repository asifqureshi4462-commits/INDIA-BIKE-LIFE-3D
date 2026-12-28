package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.game.gl.GameRenderer
import com.example.ui.GameViewModel
import com.example.ui.screens.FullMapOverlay
import com.example.ui.screens.GameHudScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MissionResultOverlay
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.PauseOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.IndiaBikeLifeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()
    private var glSurfaceView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            IndiaBikeLifeTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                GameRoot(
                    viewModel = viewModel,
                    onGlCreated = { glSurfaceView = it },
                    onExitApp = { finish() }
                )

                // Hardware Back handling across every screen
                BackHandler(enabled = state.screen != AppScreen.SPLASH && state.screen != AppScreen.LOADING) {
                    when {
                        state.showFullMap -> viewModel.toggleFullMap(false)
                        state.missionResult != null -> viewModel.dismissMissionResult()
                        state.screen == AppScreen.GARAGE -> viewModel.backToMainMenu()
                        state.screen == AppScreen.MISSIONS -> viewModel.backToMainMenu()
                        state.screen == AppScreen.SETTINGS -> viewModel.closeSettings()
                        state.screen == AppScreen.PLAYING -> viewModel.togglePause()
                        state.screen == AppScreen.MAIN_MENU -> viewModel.requestExitDialog(!state.showExitDialog)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glSurfaceView?.onResume()
        viewModel.onAppResume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView?.onPause()
        viewModel.onAppPause()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun GameRoot(
    viewModel: GameViewModel,
    onGlCreated: (GLSurfaceView) -> Unit,
    onExitApp: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val renderer = remember {
        GameRenderer(
            sim = viewModel.sim,
            assets = context.assets,
            onWorldReady = { viewModel.onWorldReady() },
            onLoadProgress = { progress, status -> viewModel.onLoadProgress(progress, status) }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(AsphaltObsidian)) {
        // Persistent live OpenGL ES 3D World View
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    holder.setFormat(android.graphics.PixelFormat.OPAQUE)
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    onGlCreated(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        when (state.screen) {
            AppScreen.SPLASH -> SplashScreen()
            AppScreen.LOADING -> LoadingScreen(
                progress = state.loadProgress,
                statusText = state.loadStatus
            )
            AppScreen.MAIN_MENU -> MainMenuScreen(
                state = state,
                onPlay = { viewModel.playFreeRide() },
                onFreeRide = { viewModel.playFreeRide() },
                onMissions = { viewModel.openMissions() },
                onGarage = { viewModel.openGarage(bikesFirst = false) },
                onBikes = { viewModel.openGarage(bikesFirst = true) },
                onSettings = { viewModel.openSettings() },
                onRequestExit = { viewModel.requestExitDialog(true) },
                onConfirmExit = onExitApp,
                onDismissExit = { viewModel.requestExitDialog(false) },
                onSelectMap = { viewModel.selectMap(it) }
            )
            AppScreen.GARAGE -> GarageScreen(
                state = state,
                onBack = { viewModel.backToMainMenu() },
                onSelectCategoryBikes = { viewModel.setGarageFilterBikes(it) },
                onPreviewVehicle = { viewModel.previewVehicle(it) },
                onColorPick = { viewModel.setVehicleColor(it) },
                onBuyOrEquip = { viewModel.buyOrEquipPreview(it) },
                onRotateDrag = { viewModel.rotateGarage(it) }
            )
            AppScreen.MISSIONS -> MissionsScreen(
                state = state,
                onBack = { viewModel.backToMainMenu() },
                onLaunchMission = { viewModel.launchMission(it) }
            )
            AppScreen.SETTINGS -> SettingsScreen(
                settings = state.save.settings,
                onBack = { viewModel.closeSettings() },
                onUpdate = { viewModel.updateSettings(it) }
            )
            AppScreen.PLAYING -> {
                GameHudScreen(
                    state = state,
                    input = viewModel.sim.input,
                    onPause = { viewModel.togglePause() },
                    onToggleMap = { viewModel.toggleFullMap() },
                    onCycleCamera = { viewModel.sim.cycleCamera() },
                    onToggleMount = { viewModel.sim.toggleMountVehicle() },
                    onToggleHeadlight = { viewModel.sim.toggleHeadlights() },
                    onCycleDayNight = { viewModel.cycleDayNightQuick() }
                )

                if (state.showFullMap) {
                    FullMapOverlay(
                        state = state,
                        onClose = { viewModel.toggleFullMap(false) },
                        onFastTravel = { x, z, yaw, name -> viewModel.fastTravel(x, z, yaw, name) }
                    )
                }

                if (state.paused) {
                    PauseOverlay(
                        onResume = { viewModel.togglePause() },
                        onRestart = { viewModel.restartSession() },
                        onRespawnRoad = { viewModel.respawnOnRoad() },
                        onGarage = { viewModel.openGarage(bikesFirst = true) },
                        onSettings = { viewModel.openSettings() },
                        onMainMenu = { viewModel.backToMainMenu() }
                    )
                }

                state.missionResult?.let { res ->
                    MissionResultOverlay(
                        result = res,
                        onContinue = { viewModel.dismissMissionResult() },
                        onRetry = { viewModel.launchMission(res.mission) }
                    )
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderer.release()
        }
    }
}
