package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MissionCatalog
import com.example.data.MissionDef
import com.example.data.MissionType
import com.example.ui.GameUiState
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

@Composable
fun MissionsScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onLaunchMission: (MissionDef) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xEE080E18), Color(0xD90A101A))))
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GlassOverlayCard)
                        .border(1.dp, StrokeSubtle, CircleShape)
                        .clickable(onClick = onBack)
                        .testTag("missions_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IndiaWhite)
                }
                Column {
                    Text("MISSIONS & CHALLENGES", style = MaterialTheme.typography.headlineMedium, color = BrandGold)
                    Text("Complete bike runs, deliveries & races to earn ₹ coins", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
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

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(MissionCatalog.ALL) { mission ->
                val done = mission.id in state.save.completedMissionIds
                val typeColor = when (mission.type) {
                    MissionType.BIKE_CHECKPOINTS -> BrandSkyCyan
                    MissionType.DELIVERY -> IndiaGreenBright
                    MissionType.RACE -> BrandCrimson
                }
                val typeIcon = when (mission.type) {
                    MissionType.BIKE_CHECKPOINTS -> Icons.Default.Flag
                    MissionType.DELIVERY -> Icons.Default.LocalShipping
                    MissionType.RACE -> Icons.Default.Timer
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassOverlayCard)
                        .border(1.3.dp, if (done) IndiaGreenBright else typeColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(typeIcon, contentDescription = mission.type.name, tint = typeColor, modifier = Modifier.size(18.dp))
                            Text(mission.zoneLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = typeColor)
                        }
                        if (done) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = IndiaGreenBright, modifier = Modifier.size(20.dp))
                        } else {
                            Text("₹${mission.rewardCoins}", style = MaterialTheme.typography.labelLarge, color = BrandGold)
                        }
                    }

                    Text(mission.title, style = MaterialTheme.typography.titleLarge, color = IndiaWhite)
                    Text(mission.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${mission.checkpoints.size} Stops • ${mission.timeLimitSec.toInt()}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = { onLaunchMission(mission) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGold),
                            modifier = Modifier.height(40.dp).testTag("mission_start_${mission.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Start", tint = AsphaltObsidian, modifier = Modifier.size(18.dp))
                            Text("START", color = AsphaltObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
