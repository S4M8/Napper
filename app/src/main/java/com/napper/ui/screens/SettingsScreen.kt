package com.napper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.napper.mvi.Calibration
import com.napper.mvi.DPadMode
import com.napper.mvi.NapperIntent
import com.napper.mvi.NapperViewModel
import com.napper.mvi.Settings
import com.napper.mvi.TapKind
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.DarkSurface
import com.napper.ui.theme.DarkSurfaceVariant
import com.napper.ui.theme.StatusGreen
import com.napper.ui.theme.StatusRed
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    viewModel: NapperViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ConnectionSection(state)
            SectionDivider()
            ModeSection(state, viewModel)
            SectionDivider()
            HapticsSection(state, viewModel)
            SectionDivider()
            ScreenSection(state, viewModel)
            SectionDivider()
            ScrollSection(state, viewModel)
            SectionDivider()
            DisconnectSection(state, viewModel)
            Spacer(Modifier.height(16.dp))
            AboutSection()
        }
    }
}

@Composable
private fun ConnectionSection(state: com.napper.mvi.NapperState) {
    val dev = state.connectedDevice
    val ipLabel = if (dev != null) "${dev.address}:${dev.port ?: 5420}" else
        state.lastConnectedHost?.let { "$it:${state.lastConnectedPort}" } ?: "Not connected"

    SectionHeader("Connection")
    SettingsRow(
        label = "Connected to",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(StatusGreen)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = ipLabel,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 14.sp,
                )
            }
        }
    )
}

@Composable
private fun ModeSection(state: com.napper.mvi.NapperState, viewModel: NapperViewModel) {
    val color = when (state.activeMode) {
        DPadMode.Media -> AccentBlue
        DPadMode.Presentation -> StatusGreen
        DPadMode.Desktop -> Color(0xFFFFB74D)
    }

    SectionHeader("Mode")
    SettingsRow(
        label = "Active mode",
        trailing = {
            Row(
                modifier = Modifier.clickable { viewModel.dispatch(NapperIntent.Mode.CycleMode) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.activeMode.label,
                    color = color,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "›",
                    color = Color.White.copy(alpha = 0.3f),
                    fontSize = 18.sp,
                )
            }
        },
    )
}

@Composable
private fun DisconnectSection(state: com.napper.mvi.NapperState, viewModel: NapperViewModel) {
    SettingsRow(
        label = "Disconnect",
        description = "Close connection to ${state.connectedDevice?.address ?: state.lastConnectedHost ?: "server"}",
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StatusRed.copy(alpha = 0.15f))
                    .clickable {
                        val device = state.connectedDevice
                        if (device != null) {
                            viewModel.dispatch(NapperIntent.Connection.Disconnect(device))
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Disconnect",
                    color = StatusRed,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        },
    )
}

@Composable
private fun HapticsSection(state: com.napper.mvi.NapperState, viewModel: NapperViewModel) {
    SectionHeader("Feedback")
    SettingsRow(
        label = "Haptic feedback",
        description = "Vibrate on button presses and gestures",
        trailing = {
            Switch(
                checked = state.settings.hapticFeedback,
                onCheckedChange = { checked ->
                    viewModel.dispatch(
                        NapperIntent.Settings.UpdateSettings(
                            state.settings.copy(hapticFeedback = checked)
                        )
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AccentBlue,
                    checkedThumbColor = Color.White,
                ),
            )
        }
    )
}

@Composable
private fun ScreenSection(state: com.napper.mvi.NapperState, viewModel: NapperViewModel) {
    SectionHeader("Display")
    SettingsRow(
        label = "Keep screen on",
        description = "Prevent screen timeout while connected",
        trailing = {
            Switch(
                checked = state.settings.keepScreenOn,
                onCheckedChange = { checked ->
                    viewModel.dispatch(
                        NapperIntent.Settings.UpdateSettings(
                            state.settings.copy(keepScreenOn = checked)
                        )
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AccentBlue,
                    checkedThumbColor = Color.White,
                ),
            )
        }
    )
}

@Composable
private fun ScrollSection(state: com.napper.mvi.NapperState, viewModel: NapperViewModel) {
    SectionHeader("Scrolling")
    val cal = state.calibration

    var scrollSpeed by remember { mutableFloatStateOf(cal.scrollMultiplier) }

    SettingsRow(
        label = "Scroll speed",
        description = "${(scrollSpeed * 10).roundToInt() / 10f}x",
        trailing = {
            Slider(
                value = scrollSpeed,
                onValueChange = { scrollSpeed = it },
                onValueChangeFinished = {
                    viewModel.dispatch(
                        NapperIntent.Settings.SetCalibration(
                            cal.copy(scrollMultiplier = scrollSpeed)
                        )
                    )
                },
                valueRange = 0.5f..8.0f,
                steps = 14,
                modifier = Modifier.width(160.dp),
                colors = SliderDefaults.colors(
                    activeTrackColor = AccentBlue,
                    thumbColor = AccentBlue,
                ),
            )
        }
    )

    SettingsRow(
        label = "Invert scroll direction",
        trailing = {
            Switch(
                checked = cal.invertScroll,
                onCheckedChange = { checked ->
                    viewModel.dispatch(
                        NapperIntent.Settings.SetCalibration(
                            cal.copy(invertScroll = checked)
                        )
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AccentBlue,
                    checkedThumbColor = Color.White,
                ),
            )
        }
    )
}

@Composable
private fun AboutSection() {
    SectionHeader("About")
    SettingsRow(
        label = "Napper",
        description = "Version 0.1.0",
        trailing = {
            Text(
                text = "Wireless remote control",
                color = Color.White.copy(alpha = 0.35f),
                fontSize = 12.sp,
            )
        }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = AccentBlue.copy(alpha = 0.7f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 4.dp),
    )
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(0.5.dp)
            .background(Color.White.copy(alpha = 0.06f))
    )
}

@Composable
private fun SettingsRow(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurfaceVariant.copy(alpha = 0.3f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 15.sp,
            )
            if (description != null) {
                Text(
                    text = description,
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        trailing()
    }
}
