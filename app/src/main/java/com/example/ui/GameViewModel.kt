package com.example.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameAudioEngine
import com.example.data.AppScreen
import com.example.data.DayNightMode
import com.example.data.GameSettings
import com.example.data.MissionDef
import com.example.data.SaveData
import com.example.data.SaveManager
import com.example.data.SteeringMode
import com.example.data.VehicleCatalog
import com.example.data.VehicleCategory
import com.example.data.VehicleSpec
import com.example.game.simulation.GameSimulation
import com.example.game.simulation.HudSnapshot
import com.example.game.simulation.SimEventListener
import com.example.game.simulation.SimMode
import com.example.game.world.maps.Maps
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

data class MissionResult(
    val mission: MissionDef,
    val success: Boolean,
    val reward: Int
)

data class GameUiState(
    val screen: AppScreen = AppScreen.SPLASH,
    val loadProgress: Float = 0f,
    val loadStatus: String = "Initializing 3D engine...",
    val paused: Boolean = false,
    val showFullMap: Boolean = false,
    val showExitDialog: Boolean = false,
    val toastMessage: String? = null,
    val missionResult: MissionResult? = null,
    val save: SaveData = SaveData(),
    val hud: HudSnapshot = HudSnapshot(),
    val garageFilterBikes: Boolean = true,
    val garagePreviewId: String = "bike_sports"
)

class GameViewModel(application: Application) : AndroidViewModel(application), SimEventListener, SensorEventListener {
    private val saveManager = SaveManager(application)
    val audio = GameAudioEngine()
    val sim = GameSimulation(this)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var smoothTilt = 0f
    private var worldReady = false
    private var toastClearJob: kotlinx.coroutines.Job? = null

    init {
        val loaded = saveManager.load()
        val selectedSpec = VehicleCatalog.byId(loaded.selectedVehicleId)
        val color = loaded.vehicleColors[selectedSpec.id] ?: selectedSpec.defaultColorHex
        sim.settings = loaded.settings
        sim.resetWorld(selectedSpec, color)
        sim.loadMap(loaded.selectedMapId)
        sim.showcaseSpec = selectedSpec
        sim.showcaseColorHex = color
        audio.applySettings(loaded.settings)
        audio.start()

        _uiState.update {
            it.copy(
                save = loaded,
                garagePreviewId = selectedSpec.id,
                hud = sim.snapshot
            )
        }

        sensorManager = application.getSystemService(SensorManager::class.java)
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        // Splash -> loading -> main menu synchronized with async 3D asset loading
        viewModelScope.launch {
            delay(1450L)
            _uiState.update {
                it.copy(
                    screen = AppScreen.LOADING,
                    loadProgress = it.loadProgress.coerceAtLeast(0.18f),
                    loadStatus = if (worldReady) "Ready to ride!" else it.loadStatus
                )
            }
            val startWait = System.currentTimeMillis()
            while (!worldReady && System.currentTimeMillis() - startWait < 12000L) {
                delay(80L)
            }
            _uiState.update { it.copy(loadProgress = 1f, loadStatus = "Ready to ride!") }
            delay(220L)
            sim.mode = SimMode.MENU_ORBIT
            _uiState.update { it.copy(screen = AppScreen.MAIN_MENU) }
        }

        // Thread-safe ~20Hz HUD & audio poll (strictly reads @Volatile snapshot!)
        viewModelScope.launch {
            while (true) {
                val snap = sim.snapshot
                _uiState.update { it.copy(hud = snap) }
                audio.updateVehicleState(
                    inVehicle = sim.mode == SimMode.PLAYING && snap.inVehicle,
                    speedKmh = snap.speedKmh.toFloat(),
                    topSpeedKmh = snap.activeTopSpeedKmh,
                    throttle = sim.input.throttle,
                    basePitch = snap.activeEnginePitch
                )
                audio.setHorn(sim.mode == SimMode.PLAYING && sim.input.horn)
                delay(50L)
            }
        }
    }

    private fun clearInputs() {
        sim.input.throttle = false
        sim.input.brake = false
        sim.input.steerLeft = false
        sim.input.steerRight = false
        sim.input.handbrake = false
        sim.input.nitro = false
        sim.input.analogSteer = 0f
        sim.input.joyX = 0f
        sim.input.joyY = 0f
        sim.input.sprint = false
        sim.input.horn = false
        smoothTilt = 0f
        sim.input.tiltSteer = 0f
    }

    fun onLoadProgress(progress: Float, status: String) {
        _uiState.update { cur ->
            if (cur.loadProgress >= progress && cur.screen != AppScreen.LOADING) cur
            else cur.copy(loadProgress = maxOf(cur.loadProgress, progress), loadStatus = status)
        }
    }

    fun onWorldReady() {
        worldReady = true
    }

    fun onAppPause() {
        unregisterTilt()
        clearInputs()
        audio.setHorn(false)
        if (_uiState.value.screen == AppScreen.PLAYING) {
            sim.mode = SimMode.PAUSED
            _uiState.update { it.copy(paused = true) }
        }
    }

    fun onAppResume() {
        if (_uiState.value.save.settings.steeringMode == SteeringMode.TILT &&
            _uiState.value.screen == AppScreen.PLAYING &&
            !_uiState.value.paused
        ) {
            registerTilt()
        }
    }

    fun playFreeRide() {
        audio.playUiClick()
        clearInputs()
        sim.cancelMission()
        sim.mode = SimMode.PLAYING
        _uiState.update { it.copy(screen = AppScreen.PLAYING, paused = false, missionResult = null, showFullMap = false) }
        updateTiltRegistration()
        showToast(
            if (_uiState.value.save.selectedMapId == "india_classic") "Free Ride — Explore City, Village, Town & Mountains!"
            else "Free Ride — ${Maps.byId(_uiState.value.save.selectedMapId).title} (preview)"
        )
    }

    fun selectMap(id: String) {
        if (id == _uiState.value.save.selectedMapId) return
        audio.playUiClick()
        val updated = _uiState.value.save.copy(selectedMapId = id)
        saveManager.save(updated)
        _uiState.update { it.copy(save = updated) }
        sim.post { sim.loadMap(id) }
    }

    fun openMissions() {
        audio.playUiClick()
        clearInputs()
        unregisterTilt()
        sim.mode = SimMode.MENU_ORBIT
        _uiState.update { it.copy(screen = AppScreen.MISSIONS, paused = false) }
    }

    fun openGarage(bikesFirst: Boolean = true) {
        audio.playUiClick()
        clearInputs()
        unregisterTilt()
        val s = _uiState.value.save
        val currentSpec = VehicleCatalog.byId(s.selectedVehicleId)
        val previewId = if (bikesFirst && currentSpec.category != VehicleCategory.BIKE) {
            "bike_sports"
        } else s.selectedVehicleId
        val spec = VehicleCatalog.byId(previewId)
        sim.showcaseSpec = spec
        sim.showcaseColorHex = s.vehicleColors[spec.id] ?: spec.defaultColorHex
        sim.mode = SimMode.GARAGE_SHOWCASE
        _uiState.update {
            it.copy(
                screen = AppScreen.GARAGE,
                paused = false,
                garageFilterBikes = bikesFirst,
                garagePreviewId = previewId
            )
        }
    }

    fun openSettings() {
        audio.playUiClick()
        clearInputs()
        unregisterTilt()
        _uiState.update { it.copy(screen = AppScreen.SETTINGS) }
    }

    fun closeSettings() {
        audio.playUiClick()
        if (_uiState.value.paused) {
            _uiState.update { it.copy(screen = AppScreen.PLAYING) }
        } else {
            sim.mode = SimMode.MENU_ORBIT
            _uiState.update { it.copy(screen = AppScreen.MAIN_MENU) }
        }
    }

    fun backToMainMenu() {
        audio.playUiClick()
        clearInputs()
        unregisterTilt()
        sim.mode = SimMode.MENU_ORBIT
        _uiState.update { it.copy(screen = AppScreen.MAIN_MENU, paused = false, showFullMap = false, missionResult = null) }
    }

    fun togglePause() {
        audio.playUiClick()
        val next = !_uiState.value.paused
        clearInputs()
        sim.mode = if (next) SimMode.PAUSED else SimMode.PLAYING
        if (next) unregisterTilt() else updateTiltRegistration()
        _uiState.update { it.copy(paused = next) }
    }

    fun restartSession() {
        audio.playUiClick()
        clearInputs()
        val s = _uiState.value.save
        val spec = VehicleCatalog.byId(s.selectedVehicleId)
        val col = s.vehicleColors[spec.id] ?: spec.defaultColorHex
        sim.resetWorld(spec, col)
        sim.mode = SimMode.PLAYING
        _uiState.update { it.copy(paused = false, missionResult = null, showFullMap = false) }
        updateTiltRegistration()
        showToast("World Restarted!")
    }

    fun respawnOnRoad() {
        audio.playUiClick()
        clearInputs()
        sim.respawnOnNearestRoad()
        sim.mode = SimMode.PLAYING
        _uiState.update { it.copy(paused = false) }
    }

    fun toggleFullMap(show: Boolean? = null) {
        audio.playUiClick()
        val next = show ?: !_uiState.value.showFullMap
        if (next) clearInputs()
        _uiState.update { it.copy(showFullMap = next) }
    }

    fun fastTravel(x: Float, z: Float, yawDeg: Float, name: String) {
        audio.playUiClick()
        clearInputs()
        sim.teleportTo(x, z, yawDeg)
        _uiState.update { it.copy(showFullMap = false, paused = false) }
        sim.mode = SimMode.PLAYING
        showToast("Teleported to $name")
    }

    fun requestExitDialog(show: Boolean) {
        audio.playUiClick()
        _uiState.update { it.copy(showExitDialog = show) }
    }

    fun launchMission(mission: MissionDef) {
        audio.playUiClick()
        clearInputs()
        // Missions use the original map's coordinates.
        selectMap("india_classic")
        sim.post { sim.startMission(mission) }
        _uiState.update { it.copy(screen = AppScreen.PLAYING, paused = false, missionResult = null, showFullMap = false) }
        updateTiltRegistration()
    }

    fun dismissMissionResult() {
        audio.playUiClick()
        _uiState.update { it.copy(missionResult = null) }
    }

    // Garage interactions
    fun setGarageFilterBikes(bikes: Boolean) {
        audio.playUiClick()
        val list = if (bikes) VehicleCatalog.BIKES else VehicleCatalog.CARS
        previewVehicle(list.first())
        _uiState.update { it.copy(garageFilterBikes = bikes) }
    }

    fun previewVehicle(spec: VehicleSpec) {
        audio.playUiClick()
        val s = _uiState.value.save
        val color = s.vehicleColors[spec.id] ?: spec.defaultColorHex
        sim.showcaseSpec = spec
        sim.showcaseColorHex = color
        _uiState.update { it.copy(garagePreviewId = spec.id) }
    }

    fun buyOrEquipPreview(driveNow: Boolean = false) {
        val spec = VehicleCatalog.byId(_uiState.value.garagePreviewId)
        val s = _uiState.value.save
        if (spec.id !in s.unlockedVehicleIds) {
            if (s.coins < spec.price) {
                showToast("Need ₹${spec.price - s.coins} more coins!")
                return
            }
            val updated = s.copy(
                coins = s.coins - spec.price,
                unlockedVehicleIds = s.unlockedVehicleIds + spec.id,
                selectedVehicleId = spec.id
            )
            persistSave(updated)
            val col = updated.vehicleColors[spec.id] ?: spec.defaultColorHex
            sim.setEquippedVehicle(spec, col)
            audio.playMissionComplete()
            showToast("Unlocked ${spec.name}!")
        } else {
            val updated = s.copy(selectedVehicleId = spec.id)
            persistSave(updated)
            val col = updated.vehicleColors[spec.id] ?: spec.defaultColorHex
            sim.setEquippedVehicle(spec, col)
            audio.playCheckpoint()
            showToast("Equipped ${spec.name}")
        }
        if (driveNow) {
            playFreeRide()
        }
    }

    fun setVehicleColor(hex: Int) {
        audio.playUiClick()
        val previewId = _uiState.value.garagePreviewId
        val s = _uiState.value.save
        val newColors = s.vehicleColors + (previewId to hex)
        val updated = s.copy(vehicleColors = newColors)
        persistSave(updated)
        sim.showcaseColorHex = hex
        if (s.selectedVehicleId == previewId) {
            sim.setEquippedVehicle(VehicleCatalog.byId(previewId), hex)
        }
    }

    fun rotateGarage(deltaX: Float) {
        sim.garageDragVel = -deltaX * 0.08f
        sim.showcaseYaw += deltaX * 0.008f
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val nextSettings = transform(_uiState.value.save.settings)
        sim.settings = nextSettings
        audio.applySettings(nextSettings)
        persistSave(_uiState.value.save.copy(settings = nextSettings))
        updateTiltRegistration()
    }

    fun cycleDayNightQuick() {
        audio.playUiClick()
        val modes = DayNightMode.entries
        val cur = _uiState.value.save.settings.dayNightMode
        val next = modes[(cur.ordinal + 1) % modes.size]
        updateSettings { it.copy(dayNightMode = next) }
        showToast("Time: ${next.label}")
    }

    private fun persistSave(data: SaveData) {
        _uiState.update { it.copy(save = data) }
        saveManager.save(data)
    }

    private fun showToast(msg: String) {
        toastClearJob?.cancel()
        _uiState.update { it.copy(toastMessage = msg) }
        toastClearJob = viewModelScope.launch {
            delay(2600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun vibrate(ms: Long) {
        if (!_uiState.value.save.settings.vibrationEnabled) return
        val ctx = getApplication<Application>()
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(ms)
            }
        }
    }

    private fun registerTilt() {
        val sm = sensorManager ?: return
        val acc = accelerometer ?: return
        smoothTilt = 0f
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
    }

    private fun unregisterTilt() {
        sensorManager?.unregisterListener(this)
        smoothTilt = 0f
        sim.input.tiltSteer = 0f
    }

    private fun updateTiltRegistration() {
        val shouldUse = _uiState.value.save.settings.steeringMode == SteeringMode.TILT &&
            _uiState.value.screen == AppScreen.PLAYING && !_uiState.value.paused
        if (shouldUse) registerTilt() else unregisterTilt()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val display = getApplication<Application>().getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
        val rot = display?.rotation ?: Surface.ROTATION_0
        val rawSteer = when (rot) {
            Surface.ROTATION_90 -> event.values[1] / 6.5f
            Surface.ROTATION_270 -> -event.values[1] / 6.5f
            else -> -event.values[0] / 6.5f
        }
        val deadzone = if (abs(rawSteer) < 0.08f) 0f else rawSteer.coerceIn(-1f, 1f)
        // Low-pass smoothing eliminates shaky accelerometer jitter on handheld devices
        smoothTilt += (deadzone - smoothTilt) * 0.22f
        sim.input.tiltSteer = if (abs(smoothTilt) < 0.03f) 0f else smoothTilt.coerceIn(-1f, 1f)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // SimEventListener callbacks
    override fun onToast(msg: String) = showToast(msg)

    override fun onCoinCollected(amount: Int) {
        audio.playCoin()
        vibrate(25L)
        persistSave(_uiState.value.save.copy(coins = _uiState.value.save.coins + amount))
        showToast("+₹$amount Coin!")
    }

    override fun onCrash(intensity: Float) {
        audio.playCrash(intensity)
        vibrate((intensity * 80f).toLong().coerceAtLeast(30L))
    }

    override fun onJump() {
        audio.playJump()
    }

    override fun onCheckpoint(index: Int, total: Int) {
        audio.playCheckpoint()
        vibrate(35L)
        showToast("Checkpoint $index / $total!")
    }

    override fun onMissionComplete(mission: MissionDef, reward: Int) {
        audio.playMissionComplete()
        vibrate(120L)
        val s = _uiState.value.save
        persistSave(
            s.copy(
                coins = s.coins + reward,
                completedMissionIds = s.completedMissionIds + mission.id
            )
        )
        _uiState.update { it.copy(missionResult = MissionResult(mission, true, reward)) }
    }

    override fun onMissionFailed(mission: MissionDef) {
        audio.playCrash(0.9f)
        _uiState.update { it.copy(missionResult = MissionResult(mission, false, 0)) }
    }

    override fun onDistanceDriven(deltaKm: Float) {
        val s = _uiState.value.save
        persistSave(s.copy(totalDistanceKm = s.totalDistanceKm + deltaKm))
    }

    override fun onCleared() {
        unregisterTilt()
        audio.release()
        super.onCleared()
    }
}
