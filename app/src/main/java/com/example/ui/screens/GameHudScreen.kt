package com.example.ui.screens

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SteeringMode
import com.example.data.VehicleStyle
import com.example.game.simulation.InputState
import com.example.game.world.Town
import com.example.game.world.WorldData
import com.example.game.world.maps.GameMap
import com.example.game.world.maps.Maps
import com.example.ui.GameUiState
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandSkyCyan
import com.example.ui.theme.GlassOverlayCard
import com.example.ui.theme.IndiaGreenBright
import com.example.ui.theme.IndiaSaffron
import com.example.ui.theme.IndiaWhite
import com.example.ui.theme.StrokeGold
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GameHudScreen(
    state: GameUiState,
    input: InputState,
    onPause: () -> Unit,
    onToggleMap: () -> Unit,
    onCycleCamera: () -> Unit,
    onToggleMount: () -> Unit,
    onToggleHeadlight: () -> Unit,
    onCycleDayNight: () -> Unit,
) {
    val hud = state.hud
    val opacity = state.save.settings.controlOpacity.coerceIn(0.4f, 1f)
    val ctrlScale = state.save.settings.controlScale.coerceIn(0.8f, 1.25f)
    val isCarLike = hud.vehicleStyle in setOf(
        VehicleStyle.SEDAN_CAR, VehicleStyle.SUV, VehicleStyle.JEEP, VehicleStyle.BUS, VehicleStyle.TRUCK
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // === TOP LEFT: Minimap + Zone + Logo Badge ===
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            MiniMapWidget(
                map = Maps.byId(state.save.selectedMapId),
                hudX = hud.playerX,
                hudZ = hud.playerZ,
                hudYaw = hud.playerYaw,
                trafficPts = hud.trafficPoints,
                hasCheckpoint = hud.activeMissionTitle != null,
                cpX = hud.checkpointX,
                cpZ = hud.checkpointZ,
                onClick = onToggleMap
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassOverlayCard)
                        .border(1.dp, StrokeGold, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_official),
                        contentDescription = stringResource(id = R.string.cd_official_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(5.dp))
                    )
                    Text(
                        text = hud.zoneName.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandGold
                    )
                }

                // Active mission objective banner
                if (hud.activeMissionTitle != null) {
                    val stopDisplay = (hud.checkpointIndex + 1).coerceAtMost(hud.checkpointTotal.coerceAtLeast(1))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD91A1214))
                            .border(1.2.dp, BrandCrimson, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = "Mission", tint = BrandGold, modifier = Modifier.size(16.dp))
                        Column {
                            Text(
                                text = "${hud.activeMissionTitle} ($stopDisplay/${hud.checkpointTotal})",
                                style = MaterialTheme.typography.labelSmall,
                                color = IndiaWhite
                            )
                            Text(
                                text = "${hud.distanceToTargetM}m  •  ${hud.missionTimeLeftSec.toInt().coerceAtLeast(0)}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandGold
                            )
                        }
                    }
                }
            }
        }

        // === TOP RIGHT: Coins + Quick Action Icons ===
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeGold, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.MonetizationOn, contentDescription = "Coins", tint = BrandGold, modifier = Modifier.size(16.dp))
                Text(text = "₹${state.save.coins}", style = MaterialTheme.typography.labelLarge, color = BrandGold)
            }
            HudIconPill(Icons.Default.WbSunny, "Day/Night", onCycleDayNight, "hud_daynight_button")
            HudIconPill(
                icon = Icons.Default.Highlight,
                description = "Headlights",
                onClick = onToggleHeadlight,
                testTag = "hud_lights_button",
                tint = if (hud.headlightOn) BrandGold else IndiaWhite,
                accent = if (hud.headlightOn) BrandGold else StrokeSubtle
            )
            HudIconPill(Icons.Default.CameraAlt, "Camera (${hud.cameraMode.label})", onCycleCamera, "hud_camera_button")
            HudIconPill(Icons.Default.Map, "World Map", onToggleMap, "hud_map_button")
            HudIconPill(Icons.Default.Pause, "Pause", onPause, "hud_pause_button", accent = BrandCrimson)
        }

        // === TOAST NOTIFICATION (Center Top) ===
        if (state.toastMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE60B121D))
                    .border(1.5.dp, BrandGold, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = state.toastMessage,
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandGold
                )
            }
        }

        // === BOTTOM CENTER: Digital Speedometer & Vehicle Gauges (with real RPM bar) ===
        if (hud.inVehicle) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .alpha(opacity)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassOverlayCard)
                    .border(1.2.dp, StrokeSubtle, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${hud.speedKmh}",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (hud.speedKmh > 140) BrandCrimson else IndiaWhite,
                        fontSize = 30.sp,
                        lineHeight = 30.sp
                    )
                    Text(text = "KM/H  G${hud.gear}", style = MaterialTheme.typography.labelSmall, color = BrandGold)
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .width(56.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hud.rpmRatio.coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(if (hud.rpmRatio > 0.85f) BrandCrimson else BrandGold)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.width(88.dp)) {
                    MiniBar(
                        label = "FUEL",
                        value = hud.fuel / 100f,
                        color = if (hud.fuel < 20f) BrandCrimson else IndiaSaffron
                    )
                    MiniBar(label = "HP", value = hud.health / 100f, color = IndiaGreenBright)
                    MiniBar(label = "NOS", value = hud.nitro / 100f, color = BrandSkyCyan)
                }
            }
        } else if (hud.nearbyVehicleName != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrandGold)
                    .clickable(onClick = onToggleMount)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("hud_mount_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.DirectionsBike, contentDescription = "Enter vehicle", tint = AsphaltObsidian)
                Text("ENTER ${hud.nearbyVehicleName.uppercase()}", style = MaterialTheme.typography.labelLarge, color = AsphaltObsidian)
            }
        }

        // === BOTTOM LEFT CONTROLS ===
        if (hud.inVehicle) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .alpha(opacity)
                    .graphicsLayer(
                        scaleX = ctrlScale,
                        scaleY = ctrlScale,
                        transformOrigin = TransformOrigin(0f, 1f)
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldControlButton(
                        icon = Icons.Default.VolumeUp,
                        label = "HORN",
                        sizeDp = 50,
                        accent = BrandGold,
                        testTag = "hud_horn_button",
                        onHoldChange = { input.horn = it }
                    )
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GlassOverlayCard)
                            .border(1.2.dp, StrokeSubtle, RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleMount)
                            .testTag("hud_exit_vehicle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.DirectionsWalk, contentDescription = "Exit Vehicle", tint = IndiaWhite, modifier = Modifier.size(24.dp))
                    }
                }

                when (state.save.settings.steeringMode) {
                    SteeringMode.BUTTONS -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            label = "L",
                            sizeDp = 68,
                            accent = IndiaWhite,
                            testTag = "hud_steer_left",
                            onHoldChange = { input.steerLeft = it }
                        )
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            label = "R",
                            sizeDp = 68,
                            accent = IndiaWhite,
                            testTag = "hud_steer_right",
                            onHoldChange = { input.steerRight = it }
                        )
                    }
                    SteeringMode.WHEEL -> SteeringWheelControl(onSteer = { input.analogSteer = it })
                    SteeringMode.JOYSTICK -> VirtualJoystick(onMove = { jx, _ -> input.analogSteer = jx })
                    SteeringMode.TILT -> Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(GlassOverlayCard)
                            .border(1.dp, StrokeGold, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text("TILT TO STEER", style = MaterialTheme.typography.labelLarge, color = BrandGold)
                    }
                }
            }
        } else {
            VirtualJoystick(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .alpha(opacity)
                    .graphicsLayer(
                        scaleX = ctrlScale,
                        scaleY = ctrlScale,
                        transformOrigin = TransformOrigin(0f, 1f)
                    ),
                onMove = { jx, jy -> input.joyX = jx; input.joyY = jy }
            )
        }

        // === BOTTOM RIGHT CONTROLS ===
        if (hud.inVehicle) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .alpha(opacity)
                    .graphicsLayer(
                        scaleX = ctrlScale,
                        scaleY = ctrlScale,
                        transformOrigin = TransformOrigin(1f, 1f)
                    ),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isCarLike) {
                        HoldControlButton(
                            icon = null,
                            label = "DRIFT",
                            sizeDp = 52,
                            accent = IndiaSaffron,
                            testTag = "hud_handbrake",
                            onHoldChange = { input.handbrake = it }
                        )
                    }
                    HoldControlButton(
                        icon = Icons.Default.Bolt,
                        label = "NOS",
                        sizeDp = 52,
                        accent = BrandSkyCyan,
                        testTag = "hud_nitro",
                        onHoldChange = { input.nitro = it }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    HoldControlButton(
                        icon = null,
                        label = "BRAKE\nREV",
                        sizeDp = 64,
                        accent = BrandCrimson,
                        bgHex = Color(0xAA4A1010),
                        testTag = "hud_brake",
                        onHoldChange = { input.brake = it }
                    )
                    HoldControlButton(
                        icon = null,
                        label = "RACE",
                        sizeDp = 82,
                        accent = IndiaGreenBright,
                        bgHex = Color(0xCC0D3F1A),
                        testTag = "hud_throttle",
                        onHoldChange = { input.throttle = it }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .alpha(opacity)
                    .graphicsLayer(
                        scaleX = ctrlScale,
                        scaleY = ctrlScale,
                        transformOrigin = TransformOrigin(1f, 1f)
                    ),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (hud.nearbyVehicleName != null) BrandGold else GlassOverlayCard)
                        .border(2.dp, if (hud.nearbyVehicleName != null) IndiaWhite else StrokeSubtle, CircleShape)
                        .clickable(onClick = onToggleMount)
                        .testTag("hud_mount_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.DirectionsBike,
                        contentDescription = "Mount Vehicle",
                        tint = if (hud.nearbyVehicleName != null) AsphaltObsidian else IndiaWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldControlButton(
                        icon = null,
                        label = "RUN",
                        sizeDp = 58,
                        accent = BrandSkyCyan,
                        testTag = "hud_sprint",
                        onHoldChange = { input.sprint = it }
                    )
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC1E3A5F))
                            .border(2.dp, BrandGold, CircleShape)
                            .clickable { input.jumpQueued = true }
                            .testTag("hud_jump"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("JUMP", style = MaterialTheme.typography.labelLarge, color = IndiaWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun HudIconPill(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = IndiaWhite,
    accent: Color = StrokeSubtle
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(GlassOverlayCard)
            .border(1.2.dp, accent, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldControlButton(
    icon: ImageVector?,
    label: String,
    sizeDp: Int,
    accent: Color,
    bgHex: Color = GlassOverlayCard,
    testTag: String,
    onHoldChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onHoldChange(false)
            }
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) accent.copy(alpha = 0.55f) else bgHex)
            .border(if (pressed) 2.5.dp else 1.5.dp, accent, RoundedCornerShape(14.dp))
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        pressed = true; onHoldChange(true); true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                        pressed = false; onHoldChange(false); true
                    }
                    else -> false
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = if (pressed) AsphaltObsidian else accent, modifier = Modifier.size(26.dp))
            }
            if (label.length > 1 || icon == null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pressed) AsphaltObsidian else IndiaWhite,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 12.sp
                )
            }
        }
    }
}

@Composable
private fun MiniBar(label: String, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontSize = 9.sp, modifier = Modifier.width(26.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x55FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(color)
            )
        }
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) { onDispose { onMove(0f, 0f) } }
    val maxR = 46f

    Box(
        modifier = modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(Color(0x660B121D))
            .border(2.dp, Color(0x88F5B700), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDragCancel = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nx = knob.x + dragAmount.x
                        val ny = knob.y + dragAmount.y
                        val dist = sqrt(nx * nx + ny * ny)
                        val clamped = if (dist > maxR) Offset(nx / dist * maxR, ny / dist * maxR) else Offset(nx, ny)
                        knob = clamped
                        onMove(clamped.x / maxR, -clamped.y / maxR)
                    }
                )
            }
            .testTag("hud_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(BrandGold.copy(alpha = 0.85f))
                .border(2.dp, IndiaWhite, CircleShape)
        )
    }
}

@Composable
fun MiniMapWidget(
    map: GameMap,
    hudX: Float,
    hudZ: Float,
    hudYaw: Float,
    trafficPts: List<Pair<Float, Float>>,
    hasCheckpoint: Boolean,
    cpX: Float,
    cpZ: Float,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xD90B1520))
            .border(2.dp, BrandGold, RoundedCornerShape(14.dp))
            .clipToBounds()
            .clickable(onClick = onClick)
            .testTag("hud_minimap")
    ) {
        Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
            val scale = size.width / 260f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            fun toScreen(wx: Float, wz: Float): Offset = Offset(cx + (wx - hudX) * scale, cy + (wz - hudZ) * scale)

            if (map.isClassic) {
                // Highway Town block tint
                val tTopLeft = toScreen(Town.MIN_X, Town.MIN_Z)
                drawRect(
                    color = Color(0x38F4A259),
                    topLeft = tTopLeft,
                    size = Size((Town.MAX_X - Town.MIN_X) * scale, (Town.MAX_Z - Town.MIN_Z) * scale)
                )
                // Town bus stand yard
                val bsTL = toScreen(590f, 7f)
                drawRect(
                    color = Color(0x441D7874),
                    topLeft = bsTL,
                    size = Size(110f * scale, 55f * scale)
                )

                // Continuous river
                val rx = toScreen(WorldData.RIVER_CENTER_X, 0f).x
                drawRect(Color(0xFF199AD4), Offset(rx - 5f, 0f), Size(10f, size.height))

                // Endless cross-highways + Core ring + Town streets
                val roadColor = Color(0xFF7B8797)
                drawLine(roadColor, toScreen(-4000f, 0f), toScreen(4000f, 0f), strokeWidth = 4f)
                drawLine(roadColor, toScreen(0f, -4000f), toScreen(0f, 4000f), strokeWidth = 4f)
                drawLine(roadColor, toScreen(-146f, 75f), toScreen(85f, 75f), strokeWidth = 3.5f)
                drawLine(roadColor, toScreen(-10f, -75f), toScreen(85f, -75f), strokeWidth = 3.5f)
                drawLine(roadColor, toScreen(75f, -84f), toScreen(75f, 84f), strokeWidth = 3.5f)
                drawLine(roadColor, toScreen(-138f, -54f), toScreen(-138f, 142f), strokeWidth = 3f)
                drawLine(roadColor, toScreen(-142f, 138f), toScreen(-74f, 138f), strokeWidth = 3f)
                drawLine(roadColor, toScreen(-78f, 74f), toScreen(-78f, 142f), strokeWidth = 3f)

                for (sz in Town.STREET_Z) {
                    drawLine(roadColor, toScreen(Town.MIN_X, sz), toScreen(Town.MAX_X, sz), strokeWidth = 3f)
                }
                for (cxT in Town.CROSS_X) {
                    drawLine(roadColor, toScreen(cxT, -140f), toScreen(cxT, 140f), strokeWidth = 3f)
                }
            } else {
                for (water in map.waterways) for (n in 0 until water.size - 1) {
                    drawLine(Color(0xFF199AD4), toScreen(water[n].x, water[n].z), toScreen(water[n + 1].x, water[n + 1].z), 3f)
                }
                for (route in map.routes) for (n in 0 until route.size - 1) {
                    drawLine(Color(0xFF7B8797), toScreen(route[n].x, route[n].z), toScreen(route[n + 1].x, route[n + 1].z), strokeWidth = 4f)
                }
            }

            // Landmark dots
            for (lm in map.landmarks) {
                drawCircle(Color(lm.colorHex or 0xFF000000.toInt()), radius = 3.2f, center = toScreen(lm.x, lm.z))
            }

            // Traffic dots (includes Highway Town traffic)
            for (pt in trafficPts) {
                val p = toScreen(pt.first, pt.second)
                if (p.x in -4f..size.width + 4f && p.y in -4f..size.height + 4f) {
                    drawCircle(Color(0xCCFFFFFF), radius = 2f, center = p)
                }
            }

            // Clamped Mission Checkpoint beacon
            if (hasCheckpoint) {
                val cPos = toScreen(cpX, cpZ)
                val clamped = Offset(
                    cPos.x.coerceIn(7f, size.width - 7f),
                    cPos.y.coerceIn(7f, size.height - 7f)
                )
                drawCircle(BrandGold, radius = 7.5f, center = clamped, style = Stroke(1.8f))
                drawCircle(BrandCrimson, radius = 5f, center = clamped)
            }

            // Player directional arrow
            val fx = sin(hudYaw); val fz = cos(hudYaw)
            val rxv = -fz; val rzv = fx
            val tip = Offset(cx + fx * 8f, cy + fz * 8f)
            val left = Offset(cx - fx * 5f - rxv * 5f, cy - fz * 5f - rzv * 5f)
            val right = Offset(cx - fx * 5f + rxv * 5f, cy - fz * 5f + rzv * 5f)
            val p = Path().apply { moveTo(tip.x, tip.y); lineTo(left.x, left.y); lineTo(right.x, right.y); close() }
            drawPath(p, BrandGold)
        }
    }
}
