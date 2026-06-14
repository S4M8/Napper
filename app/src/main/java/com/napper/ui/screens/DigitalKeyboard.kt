package com.napper.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.DarkSurfaceElevated

@Composable
fun DigitalKeyboard(
    onKeyPress: (key: String, modifiers: List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KeyboardRow(
            keys = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            onKeyPress = onKeyPress,
        )
        KeyboardRow(
            keys = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            onKeyPress = onKeyPress,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyboardRow(
                keys = listOf("z", "x", "c", "v", "b", "n", "m"),
                onKeyPress = onKeyPress,
            )
            KeyButton(
                label = "Bksp",
                onClick = { onKeyPress("Backspace", emptyList()) },
                width = 58.dp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyButton(
                label = "Space",
                onClick = { onKeyPress("Space", emptyList()) },
                width = 180.dp,
            )
            KeyButton(
                label = "Enter",
                onClick = { onKeyPress("Enter", emptyList()) },
                width = 64.dp,
            )
        }
    }
}

@Composable
private fun KeyboardRow(
    keys: List<String>,
    onKeyPress: (key: String, modifiers: List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (key in keys) {
            KeyButton(
                label = key.uppercase(),
                onClick = { onKeyPress(key, emptyList()) },
            )
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    onClick: () -> Unit,
    width: androidx.compose.ui.unit.Dp = 40.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "key-scale",
    )

    Box(
        modifier = Modifier
            .width(width)
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isPressed) DarkSurfaceElevated.copy(alpha = 0.6f)
                else DarkSurfaceElevated.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isPressed) AccentBlue.copy(alpha = 0.2f)
                    else Color.White.copy(alpha = 0.1f),
                ),
                shape = RoundedCornerShape(8.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        TextButton(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (label == "Bksp" || label == "Enter") AccentBlue
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            )
        }
    }
}
