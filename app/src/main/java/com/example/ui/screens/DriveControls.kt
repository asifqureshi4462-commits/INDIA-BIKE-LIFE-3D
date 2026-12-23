package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2

private const val MAX_TURN = 120f

/** Drag around the rim to steer; springs back on release. onSteer gets -1..1. */
@Composable
fun SteeringWheelControl(onSteer: (Float) -> Unit) {
    var angle by remember { mutableStateOf(0f) }
    DisposableEffect(Unit) { onDispose { onSteer(0f) } }
    Canvas(
        modifier = Modifier
            .size(150.dp)
            .testTag("hud_wheel")
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun at(p: Offset) = atan2(p.y - size.height / 2f, p.x - size.width / 2f) * 180f / PI.toFloat()
                    val down = awaitFirstDown()
                    var last = at(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val now = at(change.position)
                        var delta = now - last
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        last = now
                        angle = (angle + delta).coerceIn(-MAX_TURN, MAX_TURN)
                        onSteer(angle / MAX_TURN)
                        change.consume()
                    }
                    angle = 0f
                    onSteer(0f)
                }
            }
    ) {
        val r = size.minDimension / 2f - 10.dp.toPx()
        rotate(angle) {
            drawCircle(Color(0xCC10151D), r, style = Stroke(18.dp.toPx()))
            drawCircle(Color(0xFFF5B700), r + 9.dp.toPx(), style = Stroke(2.dp.toPx()))
            for (end in listOf(Offset(-r, 0f), Offset(r, 0f), Offset(0f, r))) {
                drawLine(Color(0xFFDCE3ED), center, center + end, 8.dp.toPx())
            }
            drawCircle(Color(0xFF1E3A5F), r * 0.3f)
            drawCircle(Color(0xFFFF7A00), 5.dp.toPx(), center + Offset(0f, -r)) // top marker
        }
    }
}
