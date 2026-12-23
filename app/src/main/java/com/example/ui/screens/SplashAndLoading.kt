package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandSkyBlue
import com.example.ui.theme.CarbonSlate
import com.example.ui.theme.IndiaGreen
import com.example.ui.theme.IndiaSaffron
import com.example.ui.theme.IndiaWhite
import com.example.ui.theme.TextSecondary

@Composable
fun SplashScreen() {
    val pulse by rememberInfiniteTransition(label = "splash_pulse").animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF132C4A), AsphaltObsidian),
                    radius = 900f
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Subtle tricolor speed bar accents across top edge
        TricolorRibbon(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth())

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .scale(pulse)
                    .size(210.dp)
                    .shadow(28.dp, RoundedCornerShape(34.dp), ambientColor = BrandGold, spotColor = BrandGold)
                    .clip(RoundedCornerShape(34.dp))
                    .border(3.dp, BrandGold, RoundedCornerShape(34.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_official),
                    contentDescription = stringResource(id = R.string.cd_official_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = "INDIA BIKE LIFE 3D",
                    style = MaterialTheme.typography.displayLarge,
                    color = BrandGold,
                    fontSize = 42.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                TricolorRibbon(modifier = Modifier.width(240.dp).height(5.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(id = R.string.tagline),
                    style = MaterialTheme.typography.titleMedium,
                    color = IndiaWhite,
                    letterSpacing = 4.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Open World • Motorcycles • Cars • Traffic",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun LoadingScreen(progress: Float, statusText: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0A1424), Color(0xFF101D30), AsphaltObsidian)
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 36.dp, vertical = 22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_official),
                contentDescription = stringResource(id = R.string.cd_official_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxHeight(0.76f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(2.5.dp, BrandGold, RoundedCornerShape(24.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "INDIA BIKE LIFE 3D",
                    style = MaterialTheme.typography.displayMedium,
                    color = BrandGold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Loading Open World: City • Village • Jungle • Mountains",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(22.dp))

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = BrandGold,
                    trackColor = CarbonSlate
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = IndiaWhite
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x661E2B3E))
                        .border(1.dp, Color(0x33F5B700), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "TIP: Drive across the River Bridge to explore the Village & Jungle, or climb North-East to see the Waterfall. Stop at Fuel Stations to refuel & Garages to repair!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }
}

@Composable
fun TricolorRibbon(modifier: Modifier = Modifier) {
    Row(modifier = modifier.height(5.dp).clip(RoundedCornerShape(3.dp))) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(IndiaSaffron))
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(IndiaWhite))
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(IndiaGreen))
    }
}
