package com.napper.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.DarkSurfaceVariant
import kotlin.math.abs

@Composable
fun TouchpadArea(
    onMouseMove: (dx: Float, dy: Float) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onScroll: (delta: Float, horizontal: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurfaceVariant.copy(alpha = 0.4f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown()
                    firstDown.consume()

                    var moved = false
                    var multiTouch = false
                    var totalCentroidDrag = Offset.Zero

                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        val released = event.changes.filter { !it.pressed }

                        when (pressed.size) {
                            0 -> {}
                            1 -> {
                                if (!multiTouch) {
                                    val change = pressed.first()
                                    val drag = change.positionChange()
                                    if (drag.x != 0f || drag.y != 0f) {
                                        moved = true
                                        onMouseMove(drag.x, drag.y)
                                    }
                                    change.consume()
                                }
                            }
                            else -> {
                                multiTouch = true
                                val centroidDrag = pressed
                                    .map { it.positionChange() }
                                    .reduce { a, b -> Offset(a.x + b.x, a.y + b.y) }
                                    .let { Offset(it.x / pressed.size, it.y / pressed.size) }

                                totalCentroidDrag += centroidDrag
                                moved = true

                                if (totalCentroidDrag.getDistance() > 16f) {
                                    if (abs(totalCentroidDrag.y) > abs(totalCentroidDrag.x)) {
                                        onScroll(totalCentroidDrag.y, false)
                                    } else {
                                        onScroll(totalCentroidDrag.x, true)
                                    }
                                    totalCentroidDrag = Offset.Zero
                                }
                                pressed.forEach { it.consume() }
                            }
                        }

                        released.forEach { it.consume() }
                    } while (pressed.isNotEmpty())

                    if (!moved) {
                        if (multiTouch) {
                            onRightClick()
                        } else {
                            onLeftClick()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val gridSpacing = size.width / 6f
            val gridColor = Color.White.copy(alpha = 0.06f)

            var x = gridSpacing
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.5f)
                x += gridSpacing
            }
            var y = gridSpacing
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.5f)
                y += gridSpacing
            }

            val iconLayout = textMeasurer.measure(
                text = AnnotatedString("⏏"),
                style = TextStyle(fontSize = 14.sp, color = Color.White.copy(alpha = 0.15f)),
            )
            val iconW = iconLayout.size.width
            val iconH = iconLayout.size.height
            drawText(
                textLayoutResult = iconLayout,
                topLeft = Offset(
                    x = (this.size.width - iconW) / 2f,
                    y = (this.size.height - iconH) / 2f,
                ),
            )
        }
    }
}
