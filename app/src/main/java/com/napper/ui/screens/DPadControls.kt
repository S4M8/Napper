@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.napper.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.napper.mvi.DPadDirection
import com.napper.mvi.DPadMode
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.DarkSurfaceElevated
import com.napper.ui.theme.DarkSurfaceVariant
import com.napper.ui.theme.StatusGreen

private val DEFAULT_BUTTON_SIZE = 64.dp
private val COMPACT_BUTTON_SIZE = 84.dp
private val OK_BUTTON_SIZE = 64.dp
private val COMPACT_OK_BUTTON_SIZE = 72.dp
private val BUTTON_SPACING = 6.dp
private val BUTTON_SHAPE = RoundedCornerShape(10.dp)

@Composable
fun DPadControls(
    currentMode: DPadMode,
    onDirection: (DPadDirection) -> Unit,
    onOkPress: () -> Unit,
    onLongOkPress: () -> Unit,
    modifier: Modifier = Modifier,
    showModeBadge: Boolean = true,
    compact: Boolean = false,
    buttonSize: Dp = if (compact) COMPACT_BUTTON_SIZE else DEFAULT_BUTTON_SIZE,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showModeBadge) {
            ModeBadge(mode = currentMode)
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        }

        if (compact) {
            CompactCross(
                onDirection = onDirection,
                onOkPress = onOkPress,
                onLongOkPress = onLongOkPress,
                buttonSize = buttonSize,
            )
        } else {
            WideCross(
                onDirection = onDirection,
                onOkPress = onOkPress,
                onLongOkPress = onLongOkPress,
                buttonSize = buttonSize,
            )
        }
    }
}

@Composable
private fun CompactCross(
    onDirection: (DPadDirection) -> Unit,
    onOkPress: () -> Unit,
    onLongOkPress: () -> Unit,
    buttonSize: Dp,
) {
    val okSize = if (buttonSize > 72.dp) buttonSize * 0.85f else buttonSize
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BUTTON_SPACING),
    ) {
        DPadButton(
            direction = DPadDirection.Up,
            onClick = { onDirection(DPadDirection.Up) },
            size = buttonSize,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(BUTTON_SPACING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DPadButton(
                direction = DPadDirection.Left,
                onClick = { onDirection(DPadDirection.Left) },
                size = buttonSize,
            )
            OKButton(
                onClick = onOkPress,
                onLongClick = onLongOkPress,
                size = okSize,
            )
            DPadButton(
                direction = DPadDirection.Right,
                onClick = { onDirection(DPadDirection.Right) },
                size = buttonSize,
            )
        }

        DPadButton(
            direction = DPadDirection.Down,
            onClick = { onDirection(DPadDirection.Down) },
            size = buttonSize,
        )
    }
}

@Composable
private fun WideCross(
    onDirection: (DPadDirection) -> Unit,
    onOkPress: () -> Unit,
    onLongOkPress: () -> Unit,
    buttonSize: Dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(buttonSize + BUTTON_SPACING))
            DPadButton(direction = DPadDirection.Up, onClick = { onDirection(DPadDirection.Up) }, size = buttonSize)
            Spacer(Modifier.width(buttonSize + BUTTON_SPACING))
        }

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DPadButton(direction = DPadDirection.Left, onClick = { onDirection(DPadDirection.Left) }, size = buttonSize)
            Spacer(Modifier.width(BUTTON_SPACING))
            OKButton(onClick = onOkPress, onLongClick = onLongOkPress, size = buttonSize)
            Spacer(Modifier.width(BUTTON_SPACING))
            DPadButton(direction = DPadDirection.Right, onClick = { onDirection(DPadDirection.Right) }, size = buttonSize)
        }

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(buttonSize + BUTTON_SPACING))
            DPadButton(direction = DPadDirection.Down, onClick = { onDirection(DPadDirection.Down) }, size = buttonSize)
            Spacer(Modifier.width(buttonSize + BUTTON_SPACING))
        }
    }
}

@Composable
private fun ModeBadge(mode: DPadMode) {
    val (label, color) = when (mode) {
        DPadMode.Media -> "Media" to AccentBlue
        DPadMode.Presentation -> "Presentation" to StatusGreen
        DPadMode.Desktop -> "Desktop" to Color(0xFFFFB74D)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun DPadButton(
    direction: DPadDirection,
    onClick: () -> Unit,
    size: Dp = DEFAULT_BUTTON_SIZE,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dpad-scale",
    )

    val elevation by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 6.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dpad-elevation",
    )

    val surfaceColor = DarkSurfaceElevated
    val pressedColor = DarkSurfaceVariant

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .shadow(
                elevation = elevation,
                shape = BUTTON_SHAPE,
                ambientColor = Color.Black.copy(alpha = 0.4f),
                spotColor = Color.Black.copy(alpha = 0.6f),
            )
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isPressed) {
                        listOf(pressedColor, pressedColor)
                    } else {
                        listOf(surfaceColor, surfaceColor.copy(alpha = 0.85f))
                    },
                ),
                shape = BUTTON_SHAPE,
            )
            .border(
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isPressed) Color.White.copy(alpha = 0.05f)
                    else Color.White.copy(alpha = 0.12f),
                ),
                shape = BUTTON_SHAPE,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        DirectionArrow(
            direction = direction,
            modifier = Modifier.size(size * 0.38f),
            color = if (isPressed) AccentBlue else Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun OKButton(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    size: Dp = DEFAULT_BUTTON_SIZE,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ok-scale",
    )

    val elevation by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ok-elevation",
    )

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .shadow(
                elevation = elevation,
                shape = CircleShape,
                ambientColor = AccentBlue.copy(alpha = 0.3f),
                spotColor = AccentBlue.copy(alpha = 0.15f),
            )
            .background(
                brush = Brush.radialGradient(
                    colors = if (isPressed) {
                        listOf(
                            AccentBlue.copy(alpha = 0.5f),
                            AccentBlue.copy(alpha = 0.3f),
                            DarkSurfaceVariant,
                        )
                    } else {
                        listOf(
                            AccentBlue.copy(alpha = 0.6f),
                            AccentBlue.copy(alpha = 0.2f),
                            DarkSurfaceElevated,
                        )
                    },
                ),
                shape = CircleShape,
            )
            .border(
                border = androidx.compose.foundation.BorderStroke(
                    1.5.dp,
                    if (isPressed) AccentBlue.copy(alpha = 0.4f)
                    else AccentBlue.copy(alpha = 0.6f),
                ),
                shape = CircleShape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "OK",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isPressed) Color.White.copy(alpha = 0.7f) else Color.White,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun DirectionArrow(
    direction: DPadDirection,
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.85f),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val tip = w.coerceAtMost(h) * 0.45f
        val base = tip * 0.55f

        val path = Path().apply {
            when (direction) {
                DPadDirection.Up -> {
                    moveTo(cx, cy - tip)
                    lineTo(cx - base, cy + base * 0.7f)
                    lineTo(cx + base, cy + base * 0.7f)
                }
                DPadDirection.Down -> {
                    moveTo(cx, cy + tip)
                    lineTo(cx - base, cy - base * 0.7f)
                    lineTo(cx + base, cy - base * 0.7f)
                }
                DPadDirection.Left -> {
                    moveTo(cx - tip, cy)
                    lineTo(cx + base * 0.7f, cy - base)
                    lineTo(cx + base * 0.7f, cy + base)
                }
                DPadDirection.Right -> {
                    moveTo(cx + tip, cy)
                    lineTo(cx - base * 0.7f, cy - base)
                    lineTo(cx - base * 0.7f, cy + base)
                }
            }
            close()
        }

        drawPath(path, color = color, style = Fill)
    }
}
