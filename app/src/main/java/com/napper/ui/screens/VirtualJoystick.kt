package com.napper.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.DarkSurface
import com.napper.ui.theme.DarkSurfaceVariant
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.sqrt

private val NUB_RADIUS_FACTOR = 0.28f
private val CLAMP_FACTOR = 1f - NUB_RADIUS_FACTOR

@Composable
fun VirtualJoystick(
    onJoystickMove: (dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var center by remember { mutableStateOf(Offset.Zero) }
    var maxRadius by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val animNub = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .padding(6.dp)
            .aspectRatio(1f)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DarkSurfaceVariant.copy(alpha = 0.6f),
                        DarkSurface.copy(alpha = 0.4f),
                    ),
                ),
                shape = CircleShape,
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        center = Offset(size.width / 2f, size.height / 2f)
                        maxRadius = min(size.width, size.height) / 2.3f
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val clampR = maxRadius * CLAMP_FACTOR
                        val clamped = if (dist > clampR) {
                            Offset(center.x + dx / dist * clampR, center.y + dy / dist * clampR)
                        } else {
                            offset
                        }
                        scope.launch { animNub.snapTo(clamped - center) }
                        isDragging = true
                        val nx = (clamped.x - center.x) / maxRadius
                        val ny = (clamped.y - center.y) / maxRadius
                        onJoystickMove(nx * 4f, ny * 4f)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val dx = change.position.x - center.x
                        val dy = change.position.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val clampR = maxRadius * CLAMP_FACTOR
                        val clampedX: Float
                        val clampedY: Float
                        if (dist > clampR) {
                            clampedX = dx / dist * clampR
                            clampedY = dy / dist * clampR
                        } else {
                            clampedX = dx
                            clampedY = dy
                        }
                        scope.launch { animNub.snapTo(Offset(clampedX, clampedY)) }
                        val nx = clampedX / maxRadius
                        val ny = clampedY / maxRadius
                        onJoystickMove(nx * 4f, ny * 4f)
                    },
                    onDragEnd = {
                        isDragging = false
                        scope.launch {
                            animNub.animateTo(
                                Offset.Zero,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                            )
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        scope.launch {
                            animNub.animateTo(
                                Offset.Zero,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                            )
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val nub = if (isDragging) animNub.value else {
            if (animNub.value != Offset.Zero) animNub.value else Offset.Zero
        }
        val primary = MaterialTheme.colorScheme.primary

        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = min(size.width, size.height) / 2.3f

            center = Offset(cx, cy)
            maxRadius = outerR

            val nubCenter = Offset(cx + nub.x, cy + nub.y)

            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = outerR * 0.95f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5f),
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.04f),
                radius = outerR * 0.5f,
                center = Offset(cx, cy),
                style = Stroke(width = 1f),
            )

            val deadZoneR = outerR * 0.05f
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = deadZoneR,
                center = Offset(cx, cy),
                style = Stroke(
                    width = 1f,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                ),
            )

            val displacement = sqrt(
                (nubCenter.x - cx) * (nubCenter.x - cx) + (nubCenter.y - cy) * (nubCenter.y - cy)
            )
            val glowIntensity = (displacement / (outerR * 1.5f)).coerceIn(0f, 1f)

            if (nub != Offset.Zero) {
                drawCircle(
                    color = AccentBlue.copy(alpha = 0.12f * (1f + glowIntensity * 2f)),
                    radius = outerR * (0.5f + glowIntensity * 0.3f),
                    center = nubCenter,
                )
            }

            val nubRadius = outerR * NUB_RADIUS_FACTOR
            drawCircle(
                color = primary.copy(alpha = 0.9f),
                radius = nubRadius,
                center = nubCenter,
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.6f),
                radius = nubRadius * 0.45f,
                center = nubCenter,
            )
        }
    }
}
