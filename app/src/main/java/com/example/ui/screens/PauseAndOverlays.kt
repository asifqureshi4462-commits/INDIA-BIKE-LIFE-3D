package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.world.OuterWorld
import com.example.game.world.Town
import com.example.game.world.WorldData
import com.example.game.world.maps.Maps
import com.example.ui.GameUiState
import com.example.ui.MissionResult
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandSkyCyan
import com.example.ui.theme.GlassOverlayCard
import com.example.ui.theme.IndiaGreenBright
import com.example.ui.theme.IndiaWhite
import com.example.ui.theme.StrokeGold
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onRespawnRoad: () -> Unit,
    onGarage: () -> Unit,
    onSettings: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8050910))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF0101826))
                .border(2.dp, BrandGold, RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_official),
                    contentDescription = stringResource(id = R.string.cd_official_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, BrandGold, RoundedCornerShape(12.dp))
                )
                Column {
                    Text("PAUSED", style = MaterialTheme.typography.headlineMedium, color = BrandGold)
                    Text("India Bike Life 3D", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
            TricolorRibbon(modifier = Modifier.fillMaxWidth().height(4.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PauseBtn("RESUME", Icons.Default.PlayArrow, BrandGold, AsphaltObsidian, Modifier.weight(1f), "pause_resume", onResume)
                PauseBtn("RESTART", Icons.Default.Refresh, BrandCrimson, IndiaWhite, Modifier.weight(1f), "pause_restart", onRestart)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PauseBtn("ROAD RESPAWN", Icons.Default.LocationOn, BrandSkyCyan, AsphaltObsidian, Modifier.weight(1f), "pause_respawn", onRespawnRoad)
                PauseBtn("GARAGE", Icons.Default.Build, IndiaGreenBright, AsphaltObsidian, Modifier.weight(1f), "pause_garage", onGarage)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PauseBtn("SETTINGS", Icons.Default.Settings, Color(0xFF334155), IndiaWhite, Modifier.weight(1f), "pause_settings", onSettings)
                PauseBtn("MAIN MENU", Icons.Default.Home, Color(0xFF273244), IndiaWhite, Modifier.weight(1f), "pause_menu", onMainMenu)
            }
        }
    }
}

@Composable
private fun PauseBtn(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FullMapOverlay(
    state: GameUiState,
    onClose: () -> Unit,
    onFastTravel: (Float, Float, Float, String) -> Unit
) {
    val hud = state.hud
    val map = Maps.byId(state.save.selectedMapId)
    // 0 = Core, 1 = City + Highway Town (default), 2 = Full 8km World
    var zoomMode by remember { mutableIntStateOf(1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050910))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // Left: Interactive Zoomable World Map Canvas
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0E1D28))
                    .border(2.dp, BrandGold, RoundedCornerShape(18.dp))
                    .clipToBounds()
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(12.dp).clipToBounds()) {
                    val (centerWX, centerWZ, spanW, spanH) = if (!map.isClassic) floatArrayOf(-150f, 400f, 3900f, 4400f) else when (zoomMode) {
                        0 -> floatArrayOf(-15f, -5f, WorldData.WORLD_HALF * 2.05f, WorldData.WORLD_HALF * 2.05f)
                        1 -> floatArrayOf(330f, 0f, 1140f, 680f)
                        else -> floatArrayOf(0f, 0f, OuterWorld.HALF * 2.05f, OuterWorld.HALF * 2.05f)
                    }
                    val scale = minOf(size.width / spanW, size.height / spanH)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    fun toPt(wx: Float, wz: Float) = Offset(cx + (wx - centerWX) * scale, cy + (wz - centerWZ) * scale)

                    if (map.isClassic) {
                        // Outer Northern Mountains tint
                        if (zoomMode == 2) {
                            drawRect(Color(0x336C8AA8), toPt(-OuterWorld.HALF, -OuterWorld.HALF), Size(OuterWorld.HALF * 2f * scale, (OuterWorld.HALF - 600f) * scale))
                        }

                        // Core biome zones tint
                        drawRect(Color(0x33246F2A), toPt(-200f, 75f), Size(145f * scale, 130f * scale))
                        drawRect(Color(0x339F9359), toPt(-200f, -150f), Size(145f * scale, 225f * scale))
                        drawRect(Color(0x334E7D44), toPt(20f, -200f), Size(180f * scale, 120f * scale))

                        // Highway Town zone & Bus Stand yard
                        drawRect(Color(0x3DF4A259), toPt(Town.MIN_X, Town.MIN_Z), Size((Town.MAX_X - Town.MIN_X) * scale, (Town.MAX_Z - Town.MIN_Z) * scale))
                        drawRect(Color(0x551D7874), toPt(590f, 7f), Size(110f * scale, 55f * scale))

                        // Continuous River
                        val rx = toPt(WorldData.RIVER_CENTER_X, 0f).x
                        val riverW = (24f * scale).coerceAtLeast(3f)
                        drawRect(Color(0xFF199AD4), Offset(rx - riverW * 0.5f, 0f), Size(riverW, size.height))

                        // Endless Cross-Highways + Core Roads + Town Streets
                        val rc = Color(0xFF8B99AC)
                        val highwayW = if (zoomMode == 2) 3.5f else 5f
                        drawLine(rc, toPt(-OuterWorld.HALF, 0f), toPt(OuterWorld.HALF, 0f), highwayW)
                        drawLine(rc, toPt(0f, -OuterWorld.HALF), toPt(0f, OuterWorld.HALF), highwayW)

                        if (zoomMode < 2) {
                            val subW = if (zoomMode == 0) 5f else 3f
                            drawLine(rc, toPt(-146f, 75f), toPt(84f, 75f), subW)
                            drawLine(rc, toPt(-8f, -75f), toPt(84f, -75f), subW)
                            drawLine(rc, toPt(75f, -84f), toPt(75f, 84f), subW)
                            drawLine(rc, toPt(-138f, -54f), toPt(-138f, 142f), subW * 0.8f)
                            drawLine(rc, toPt(-142f, 138f), toPt(-74f, 138f), subW * 0.8f)
                            drawLine(rc, toPt(-78f, 74f), toPt(-78f, 142f), subW * 0.8f)
                            // Mountain switchback road
                            drawLine(rc, toPt(75f, -75f), toPt(132f, -138f), subW * 0.8f)
                            drawLine(rc, toPt(132f, -138f), toPt(62f, -165f), subW * 0.8f)

                            for (sz in Town.STREET_Z) {
                                drawLine(rc, toPt(Town.MIN_X, sz), toPt(Town.MAX_X, sz), subW * 0.8f)
                            }
                            for (cxT in Town.CROSS_X) {
                                drawLine(rc, toPt(cxT, -140f), toPt(cxT, 140f), subW * 0.8f)
                            }
                        }
                    } else {
                        for (water in map.waterways) for (n in 0 until water.size - 1) {
                            drawLine(Color(0xFF199AD4), toPt(water[n].x, water[n].z), toPt(water[n + 1].x, water[n + 1].z), 3f)
                        }
                        for (route in map.routes) for (n in 0 until route.size - 1) {
                            drawLine(Color(0xFF8B99AC), toPt(route[n].x, route[n].z), toPt(route[n + 1].x, route[n + 1].z), 4f)
                        }
                    }

                    // Landmark dots
                    for (lm in map.landmarks) {
                        val pt = toPt(lm.x, lm.z)
                        if (pt.x in -6f..size.width + 6f && pt.y in -6f..size.height + 6f) {
                            drawCircle(Color(lm.colorHex or 0xFF000000.toInt()), radius = if (zoomMode == 2) 5f else 6.5f, center = pt)
                        }
                    }

                    // Active mission target (clamped inside map if outside zoom frame)
                    if (hud.activeMissionTitle != null) {
                        val cpPt = toPt(hud.checkpointX, hud.checkpointZ)
                        val clampedCp = Offset(
                            cpPt.x.coerceIn(10f, size.width - 10f),
                            cpPt.y.coerceIn(10f, size.height - 10f)
                        )
                        drawCircle(BrandGold, radius = 12f, center = clampedCp, style = Stroke(2.5f))
                        drawCircle(BrandCrimson, radius = 7f, center = clampedCp)
                    }

                    // Player directional arrow (clamped if off-screen)
                    val pRaw = toPt(hud.playerX, hud.playerZ)
                    val p = Offset(pRaw.x.coerceIn(10f, size.width - 10f), pRaw.y.coerceIn(10f, size.height - 10f))
                    val fx = sin(hud.playerYaw); val fz = cos(hud.playerYaw)
                    val rxv = -fz; val rzv = fx
                    val tip = Offset(p.x + fx * 11f, p.y + fz * 11f)
                    val left = Offset(p.x - fx * 7f - rxv * 7f, p.y - fz * 7f - rzv * 7f)
                    val right = Offset(p.x - fx * 7f + rxv * 7f, p.y - fz * 7f + rzv * 7f)
                    val path = Path().apply { moveTo(tip.x, tip.y); lineTo(left.x, left.y); lineTo(right.x, right.y); close() }
                    drawPath(path, BrandGold)
                    drawCircle(IndiaWhite, radius = 3f, center = p)
                }

                // Zoom toggle bar (top-left of map)
                if (map.isClassic) Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xD90A121D))
                        .border(1.dp, StrokeSubtle, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("CORE", "CITY+TOWN", "8 KM").forEachIndexed { idx, label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (zoomMode == idx) BrandGold else Color.Transparent)
                                .clickable { zoomMode = idx }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (zoomMode == idx) AsphaltObsidian else IndiaWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Coordinates & Zone Footer
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color(0xB808111B))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${hud.zoneName.uppercase()}  •  X:${hud.playerX.toInt()}  Z:${hud.playerZ.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandGold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LegendDot("You", BrandGold)
                        if (map.isClassic) LegendDot("Town", Color(0xFFF4A259))
                        LegendDot("Target", BrandCrimson)
                    }
                }
            }

            // Right: Fast Travel Landmark List
            Column(
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("WORLD MAP", style = MaterialTheme.typography.titleLarge, color = BrandGold)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                            .clickable(onClick = onClose)
                            .testTag("map_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close map", tint = IndiaWhite)
                    }
                }
                Text("Tap any location to fast travel:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(map.landmarks) { lm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x24FFFFFF))
                                .border(1.dp, StrokeGold.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .clickable { onFastTravel(lm.x, lm.z, lm.tpYawDeg, lm.name) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(lm.colorHex or 0xFF000000.toInt())))
                            Text(lm.name, style = MaterialTheme.typography.labelLarge, color = IndiaWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontSize = 10.sp)
    }
}

@Composable
fun MissionResultOverlay(
    result: MissionResult,
    onContinue: () -> Unit,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050910)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF5111B2B))
                .border(2.dp, if (result.success) IndiaGreenBright else BrandCrimson, RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (result.success) "MISSION COMPLETE!" else "TIME'S UP!",
                style = MaterialTheme.typography.headlineMedium,
                color = if (result.success) IndiaGreenBright else BrandCrimson
            )
            Text(result.mission.title, style = MaterialTheme.typography.titleLarge, color = IndiaWhite)
            if (result.success) {
                Text("Reward Earned: +₹${result.reward}", style = MaterialTheme.typography.titleLarge, color = BrandGold)
            } else {
                Text("Try again before the timer runs out!", style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("RETRY", color = IndiaWhite, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGold),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("CONTINUE", color = AsphaltObsidian, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
