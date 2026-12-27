package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaintPalette
import com.example.data.VehicleCatalog
import com.example.data.VehicleSpec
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

@Composable
fun GarageScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onSelectCategoryBikes: (Boolean) -> Unit,
    onPreviewVehicle: (VehicleSpec) -> Unit,
    onColorPick: (Int) -> Unit,
    onBuyOrEquip: (Boolean) -> Unit,
    onRotateDrag: (Float) -> Unit
) {
    val list = if (state.garageFilterBikes) VehicleCatalog.BIKES else VehicleCatalog.CARS
    val preview = VehicleCatalog.byId(state.garagePreviewId)
    val unlocked = preview.id in state.save.unlockedVehicleIds
    val equipped = state.save.selectedVehicleId == preview.id
    val currentColor = state.save.vehicleColors[preview.id] ?: preview.defaultColorHex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xD9070B12), Color(0x22070B12), Color(0xD9070B12))
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(GlassOverlayCard)
                        .border(1.dp, StrokeSubtle, CircleShape)
                        .clickable(onClick = onBack)
                        .testTag("garage_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IndiaWhite)
                }
                Text("GARAGE & VEHICLES", style = MaterialTheme.typography.headlineMedium, color = BrandGold)
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassOverlayCard)
                    .border(1.5.dp, StrokeGold, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Default.MonetizationOn, contentDescription = "Coins", tint = BrandGold, modifier = Modifier.size(18.dp))
                Text("₹${state.save.coins}", style = MaterialTheme.typography.labelLarge, color = BrandGold)
            }
        }

        // Responsive 3-column layout: List | Live 3D Rotate Zone | Specs & Paint
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left Vehicle List Panel
            Column(
                modifier = Modifier
                    .weight(0.30f)
                    .widthIn(min = 178.dp, max = 240.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryTab(
                        label = "BIKES (${VehicleCatalog.BIKES.size})",
                        icon = Icons.Default.DirectionsBike,
                        active = state.garageFilterBikes,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectCategoryBikes(true) }
                    )
                    CategoryTab(
                        label = "CARS (${VehicleCatalog.CARS.size})",
                        icon = Icons.Default.DirectionsCar,
                        active = !state.garageFilterBikes,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectCategoryBikes(false) }
                    )
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list) { spec ->
                        val isSel = spec.id == preview.id
                        val isUnl = spec.id in state.save.unlockedVehicleIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) Color(0x33F5B700) else Color(0x28FFFFFF))
                                .border(1.2.dp, if (isSel) BrandGold else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { onPreviewVehicle(spec) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.name, style = MaterialTheme.typography.titleMedium, color = IndiaWhite, maxLines = 1)
                                Text(
                                    text = if (spec.id == state.save.selectedVehicleId) "EQUIPPED" else if (isUnl) "OWNED" else "₹${spec.price}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUnl) IndiaGreenBright else BrandGold
                                )
                            }
                            if (!isUnl) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = BrandGold, modifier = Modifier.size(16.dp))
                            } else if (spec.id == state.save.selectedVehicleId) {
                                Icon(Icons.Default.Check, contentDescription = "Equipped", tint = IndiaGreenBright, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Center transparent drag zone lets player rotate the LIVE 3D bike/car
            Box(
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount -> onRotateDrag(dragAmount) }
                    }
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "DRAG TO ROTATE 3D MODEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xB3FFFFFF)
                )
            }

            // Right Specs & Paint Panel (scrollable on short screens)
            Column(
                modifier = Modifier
                    .weight(0.30f)
                    .widthIn(min = 186.dp, max = 248.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(preview.name, style = MaterialTheme.typography.titleLarge, color = BrandGold, maxLines = 1)
                    Text(preview.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)
                    Spacer(modifier = Modifier.height(2.dp))
                    StatRow("TOP SPEED", "${preview.topSpeedKmh.toInt()} km/h", (preview.topSpeedKmh / 290f), BrandCrimson)
                    StatRow("ACCEL", "${preview.acceleration.toInt()}", (preview.acceleration / 30f), BrandGold)
                    StatRow("HANDLING", "${"%.1f".format(preview.handling)}", (preview.handling / 3.2f), BrandSkyCyan)
                    StatRow("BRAKING", "${preview.braking.toInt()}", (preview.braking / 35f), IndiaGreenBright)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("PAINT COLOR", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaintPalette.take(4).forEach { (_, hex) ->
                            PaintDot(hex, hex == currentColor) { onColorPick(hex) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaintPalette.drop(4).forEach { (_, hex) ->
                            PaintDot(hex, hex == currentColor) { onColorPick(hex) }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!unlocked) {
                        Button(
                            onClick = { onBuyOrEquip(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGold),
                            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("garage_buy_button")
                        ) {
                            Text("UNLOCK  ₹${preview.price}", color = AsphaltObsidian, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        if (!equipped) {
                            Button(
                                onClick = { onBuyOrEquip(false) },
                                colors = ButtonDefaults.buttonColors(containerColor = IndiaSaffron),
                                modifier = Modifier.fillMaxWidth().height(42.dp).testTag("garage_equip_button")
                            ) {
                                Text("EQUIP", color = AsphaltObsidian, fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = { onBuyOrEquip(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = IndiaGreenBright),
                            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("garage_drive_button")
                        ) {
                            Text("RIDE NOW", color = AsphaltObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTab(
    label: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) BrandGold else Color(0x22FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (active) AsphaltObsidian else IndiaWhite, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) AsphaltObsidian else IndiaWhite, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun StatRow(label: String, valText: String, frac: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(valText, style = MaterialTheme.typography.labelSmall, color = IndiaWhite, fontWeight = FontWeight.Bold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33FFFFFF))) {
            Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.08f, 1f)).height(6.dp).background(color))
        }
    }
}

@Composable
private fun PaintDot(hex: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(hex or 0xFF000000.toInt()))
            .border(if (selected) 2.5.dp else 1.dp, if (selected) BrandGold else Color(0x66FFFFFF), CircleShape)
            .clickable(onClick = onClick)
    )
}
