package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MissionCatalog
import com.example.data.VehicleCatalog
import com.example.game.world.maps.Maps
import com.example.ui.GameUiState
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandSkyBlue
import com.example.ui.theme.GlassOverlayCard
import com.example.ui.theme.IndiaGreen
import com.example.ui.theme.IndiaWhite
import com.example.ui.theme.StrokeGold
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuScreen(
    state: GameUiState,
    onPlay: () -> Unit,
    onFreeRide: () -> Unit,
    onMissions: () -> Unit,
    onGarage: () -> Unit,
    onBikes: () -> Unit,
    onSettings: () -> Unit,
    onRequestExit: () -> Unit,
    onConfirmExit: () -> Unit,
    onDismissExit: () -> Unit,
    onSelectMap: (String) -> Unit
) {
    val activeBike = VehicleCatalog.byId(state.save.selectedVehicleId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xD9070B12), Color(0x66070B12), Color(0x1F070B12))
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Left column: Official Logo Branding + Primary Action Buttons
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.42f)
                .widthIn(min = 250.dp, max = 310.dp)
                .align(Alignment.CenterStart),
            verticalArrangement = Arrangement.SpaceBetween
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
                        .size(62.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, BrandGold, RoundedCornerShape(14.dp))
                )
                Column {
                    Text(
                        text = "India Bike Life 3D",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrandGold,
                        fontSize = 22.sp
                    )
                    TricolorRibbon(modifier = Modifier.width(140.dp).height(4.dp))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.tagline),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        letterSpacing = 1.6.sp
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuHeroButton(
                    label = "PLAY",
                    subtitle = "Open World • ${activeBike.name}",
                    icon = Icons.Default.PlayArrow,
                    accent = BrandGold,
                    textColor = AsphaltObsidian,
                    testTag = "menu_play_button",
                    onClick = onPlay
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuTileButton(
                        label = "FREE RIDE",
                        icon = Icons.Default.Explore,
                        accent = BrandSkyBlue,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_free_ride_button",
                        onClick = onFreeRide
                    )
                    MenuTileButton(
                        label = "MISSIONS",
                        icon = Icons.Default.Flag,
                        accent = BrandCrimson,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_missions_button",
                        onClick = onMissions
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuTileButton(
                        label = "GARAGE",
                        icon = Icons.Default.Build,
                        accent = IndiaGreen,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_garage_button",
                        onClick = onGarage
                    )
                    MenuTileButton(
                        label = "BIKES",
                        icon = Icons.Default.DirectionsBike,
                        accent = BrandGold,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_bikes_button",
                        onClick = onBikes
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuTileButton(
                        label = "SETTINGS",
                        icon = Icons.Default.Settings,
                        accent = Color(0xFF94A3B8),
                        modifier = Modifier.weight(1f),
                        testTag = "menu_settings_button",
                        onClick = onSettings
                    )
                    MenuTileButton(
                        label = "EXIT",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        accent = Color(0xFF64748B),
                        modifier = Modifier.weight(1f),
                        testTag = "menu_exit_button",
                        onClick = onRequestExit
                    )
                }
            }
        }

        // Top-right Wallet & Progress Pill (dynamic counts!)
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Missions: ${state.save.completedMissionIds.size}/${MissionCatalog.ALL.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = IndiaWhite
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassOverlayCard)
                    .border(1.5.dp, StrokeGold, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MonetizationOn,
                    contentDescription = "Coins",
                    tint = BrandGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "₹${state.save.coins}",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Map selector
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(14.dp))
                .background(GlassOverlayCard)
                .border(1.dp, StrokeGold, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("SELECT MAP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Maps.ALL.forEach { map ->
                val selected = map.id == state.save.selectedMapId
                Text(
                    text = map.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) AsphaltObsidian else IndiaWhite,
                    modifier = Modifier
                        .width(150.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) BrandGold else Color(0x24FFFFFF))
                        .clickable { onSelectMap(map.id) }
                        .testTag("map_select_${map.id}")
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        // Bottom-right Active Vehicle Chip
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .clip(RoundedCornerShape(14.dp))
                .background(GlassOverlayCard)
                .border(1.dp, StrokeGold, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = activeBike.name.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = IndiaWhite
            )
            Text(
                text = "Top Speed ${activeBike.topSpeedKmh.toInt()} km/h  •  ${state.save.unlockedVehicleIds.size}/${VehicleCatalog.ALL.size} Unlocked",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandGold
            )
        }
    }

    if (state.showExitDialog) {
        AlertDialog(
            onDismissRequest = onDismissExit,
            containerColor = Color(0xFF141D2C),
            title = { Text("Exit India Bike Life 3D?", color = IndiaWhite) },
            text = { Text("Your progress, coins, garage unlocks, and settings are saved automatically.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = onConfirmExit,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCrimson)
                ) {
                    Text("EXIT", color = IndiaWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExit) {
                    Text("STAY", color = BrandGold)
                }
            }
        )
    }
}

@Composable
private fun MenuHeroButton(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    textColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.85f))))
            .border(1.5.dp, Color(0xAAFFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.headlineMedium, color = textColor)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.8f), maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0x28000000)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = textColor, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun MenuTileButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(GlassOverlayCard)
            .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = IndiaWhite, maxLines = 1)
    }
}
