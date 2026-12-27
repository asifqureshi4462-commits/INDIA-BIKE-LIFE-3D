package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DayNightMode
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.SteeringMode
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.BrandGold
import com.example.ui.theme.GlassOverlayCard
import com.example.ui.theme.IndiaGreenBright
import com.example.ui.theme.IndiaWhite
import com.example.ui.theme.StrokeGold
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onBack: () -> Unit,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xEE080E18), Color(0xE00A101A))))
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("settings_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IndiaWhite)
            }
            Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = BrandGold)
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Graphics & World
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(16.dp))
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("GRAPHICS & WORLD", style = MaterialTheme.typography.titleMedium, color = BrandGold)

                Text("Quality Preset", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        SettingChip(q.label, settings.graphicsQuality == q, Modifier.weight(1f)) {
                            onUpdate { it.copy(graphicsQuality = q) }
                        }
                    }
                }

                Text("Time of Day", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayNightMode.entries.take(2).forEach { m ->
                        SettingChip(m.label, settings.dayNightMode == m, Modifier.weight(1f)) {
                            onUpdate { it.copy(dayNightMode = m) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayNightMode.entries.drop(2).forEach { m ->
                        SettingChip(m.label, settings.dayNightMode == m, Modifier.weight(1f)) {
                            onUpdate { it.copy(dayNightMode = m) }
                        }
                    }
                }

                SettingSlider("Traffic Density: ${settings.trafficDensity}", settings.trafficDensity / 24f) { v ->
                    onUpdate { it.copy(trafficDensity = (v * 24f).toInt().coerceIn(0, 24)) }
                }
            }

            // Sound & Controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassOverlayCard)
                    .border(1.dp, StrokeSubtle, RoundedCornerShape(16.dp))
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("SOUND & CONTROLS", style = MaterialTheme.typography.titleMedium, color = BrandGold)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Game Audio", style = MaterialTheme.typography.bodyLarge, color = IndiaWhite)
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = { enabled -> onUpdate { it.copy(soundEnabled = enabled) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = AsphaltObsidian, checkedTrackColor = IndiaGreenBright)
                    )
                }

                SettingSlider("Master Volume: ${(settings.masterVolume * 100).toInt()}%", settings.masterVolume) { v ->
                    onUpdate { it.copy(masterVolume = v) }
                }
                SettingSlider("Engine Volume: ${(settings.engineVolume * 100).toInt()}%", settings.engineVolume) { v ->
                    onUpdate { it.copy(engineVolume = v) }
                }
                SettingSlider("SFX Volume: ${(settings.sfxVolume * 100).toInt()}%", settings.sfxVolume) { v ->
                    onUpdate { it.copy(sfxVolume = v) }
                }

                // Clean 2x2 Steering Mode grid (no wrapping/clipping on small phones!)
                Text("Steering Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SteeringMode.entries.take(2).forEach { sm ->
                        SettingChip(sm.label, settings.steeringMode == sm, Modifier.weight(1f)) {
                            onUpdate { it.copy(steeringMode = sm) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SteeringMode.entries.drop(2).forEach { sm ->
                        SettingChip(sm.label, settings.steeringMode == sm, Modifier.weight(1f)) {
                            onUpdate { it.copy(steeringMode = sm) }
                        }
                    }
                }

                SettingSlider("Steering Sensitivity: ${(settings.steeringSensitivity * 100).toInt()}%", (settings.steeringSensitivity - 0.5f) / 1.3f) { v ->
                    onUpdate { it.copy(steeringSensitivity = 0.5f + v * 1.3f) }
                }
                SettingSlider("Control Size: ${(settings.controlScale * 100).toInt()}%", (settings.controlScale - 0.8f) / 0.45f) { v ->
                    onUpdate { it.copy(controlScale = 0.8f + v * 0.45f) }
                }
                SettingSlider("Control Opacity: ${(settings.controlOpacity * 100).toInt()}%", (settings.controlOpacity - 0.4f) / 0.6f) { v ->
                    onUpdate { it.copy(controlOpacity = 0.4f + v * 0.6f) }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibration / Haptics", style = MaterialTheme.typography.bodyLarge, color = IndiaWhite)
                    Switch(
                        checked = settings.vibrationEnabled,
                        onCheckedChange = { enabled -> onUpdate { it.copy(vibrationEnabled = enabled) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = AsphaltObsidian, checkedTrackColor = BrandGold)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) BrandGold else Color(0x22FFFFFF))
            .border(1.dp, if (selected) StrokeGold else StrokeSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) AsphaltObsidian else IndiaWhite,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = BrandGold, activeTrackColor = BrandGold)
        )
    }
}
