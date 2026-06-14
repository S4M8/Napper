package com.napper.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.napper.mvi.ConnectionState
import com.napper.mvi.DPadMode
import com.napper.mvi.Gesture
import com.napper.mvi.NapperIntent
import com.napper.mvi.NapperState
import com.napper.mvi.NapperViewModel
import com.napper.mvi.TapKind
import com.napper.ui.theme.AccentBlue
import com.napper.ui.theme.StatusGreen
import com.napper.ui.theme.StatusRed

@Composable
fun ControlScreen(
    onDisconnected: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: NapperViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    val orientation = LocalConfiguration.current.orientation
    val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        LandscapeLayout(
            state = state,
            viewModel = viewModel,
            onChangeDevice = onDisconnected,
            onNavigateToSettings = onNavigateToSettings,
        )
    } else {
        PortraitLayout(
            state = state,
            viewModel = viewModel,
            onChangeDevice = onDisconnected,
            onNavigateToSettings = onNavigateToSettings,
        )
    }
}

@Composable
private fun PortraitLayout(
    state: NapperState,
    viewModel: NapperViewModel,
    onChangeDevice: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (state.connectionState == ConnectionState.Connected) {
            PortraitModeIndicator(
                mode = state.activeMode,
                modifier = Modifier.align(Alignment.TopStart).padding(top = 4.dp),
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                DPadControls(
                    currentMode = state.activeMode,
                    onDirection = { dir ->
                        viewModel.dispatch(NapperIntent.Input.DPadPress(dir))
                    },
                    onOkPress = {
                        viewModel.dispatch(NapperIntent.Input.DPadOKPress(TapKind.Single))
                    },
                    onLongOkPress = {
                        viewModel.dispatch(NapperIntent.Mode.CycleMode)
                    },
                    showModeBadge = false,
                    compact = true,
                    buttonSize = 80.dp,
                )

                TouchpadArea(
                    onMouseMove = { dx, dy ->
                        viewModel.dispatch(NapperIntent.Input.JoystickMove(dx, dy))
                    },
                    onLeftClick = {
                        viewModel.dispatch(NapperIntent.Input.JoystickTap(TapKind.Single))
                    },
                    onRightClick = {
                        viewModel.dispatch(NapperIntent.Input.GestureDetected(Gesture.TwoFingerTap))
                    },
                    onScroll = { delta, horizontal ->
                        val gesture = if (horizontal) {
                            Gesture.TwoFingerHorizontalSwipe(delta)
                        } else {
                            Gesture.TwoFingerVerticalSwipe(delta)
                        }
                        viewModel.dispatch(NapperIntent.Input.GestureDetected(gesture))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            SettingsCog(
                state = state,
                viewModel = viewModel,
                onNavigateToSettings = onNavigateToSettings,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        } else {
            DisconnectedOverlay(
                state = state,
                viewModel = viewModel,
                onChangeDevice = onChangeDevice,
            )
        }
    }
}

@Composable
private fun LandscapeLayout(
    state: NapperState,
    viewModel: NapperViewModel,
    onChangeDevice: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (state.connectionState == ConnectionState.Connected) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        DPadControls(
                            currentMode = state.activeMode,
                            onDirection = { dir ->
                                viewModel.dispatch(NapperIntent.Input.DPadPress(dir))
                            },
                            onOkPress = {
                                viewModel.dispatch(NapperIntent.Input.DPadOKPress(TapKind.Single))
                            },
                            onLongOkPress = {
                                viewModel.dispatch(NapperIntent.Mode.CycleMode)
                            },
                            showModeBadge = false,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.17f)
                            .fillMaxHeight()
                            .padding(vertical = 24.dp),
                    ) {
                        TouchpadArea(
                            onMouseMove = { dx, dy ->
                                viewModel.dispatch(NapperIntent.Input.JoystickMove(dx, dy))
                            },
                            onLeftClick = {
                                viewModel.dispatch(NapperIntent.Input.JoystickTap(TapKind.Single))
                            },
                            onRightClick = {
                                viewModel.dispatch(NapperIntent.Input.GestureDetected(Gesture.TwoFingerTap))
                            },
                            onScroll = { delta, horizontal ->
                                val gesture = if (horizontal) {
                                    Gesture.TwoFingerHorizontalSwipe(delta)
                                } else {
                                    Gesture.TwoFingerVerticalSwipe(delta)
                                }
                                viewModel.dispatch(NapperIntent.Input.GestureDetected(gesture))
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.28f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        VirtualJoystick(
                            onJoystickMove = { dx, dy ->
                                viewModel.dispatch(NapperIntent.Input.JoystickMove(dx, dy))
                            },
                        )
                    }
                }

                DigitalKeyboard(
                    onKeyPress = { key, mods ->
                        viewModel.dispatch(NapperIntent.Input.KeyInput(key, mods))
                    },
                )
            }

            LandscapeModeIndicator(
                mode = state.activeMode,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 8.dp),
            )

            SettingsCog(
                state = state,
                viewModel = viewModel,
                onNavigateToSettings = onNavigateToSettings,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        } else {
            DisconnectedOverlay(
                state = state,
                viewModel = viewModel,
                onChangeDevice = onChangeDevice,
            )
        }
    }
}

@Composable
private fun SettingsCog(
    state: NapperState,
    viewModel: NapperViewModel,
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.padding(4.dp)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp),
        ) {
            val dev = state.connectedDevice
            val ipLabel = if (dev != null) "${dev.address}:${dev.port}" else
                state.lastConnectedHost?.let { "$it:${state.lastConnectedPort}" }

            if (ipLabel != null) {
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StatusGreen)
                            )
                            Text(
                                text = ipLabel,
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 12.sp,
                            )
                        }
                    },
                    onClick = {},
                    enabled = false,
                )
            }

            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Mode",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                        )
                        ModeLabel(mode = state.activeMode)
                        Text(
                            text = "›",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 18.sp,
                        )
                    }
                },
                onClick = {
                    viewModel.dispatch(NapperIntent.Mode.CycleMode)
                    expanded = false
                },
            )

            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Settings",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "›",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 18.sp,
                        )
                    }
                },
                onClick = {
                    expanded = false
                    onNavigateToSettings()
                },
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Disconnect",
                        color = StatusRed,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                },
                onClick = {
                    val device = state.connectedDevice
                    if (device != null) {
                        viewModel.dispatch(NapperIntent.Connection.Disconnect(device))
                    }
                    expanded = false
                },
            )
        }
    }
}

@Composable
private fun PortraitModeIndicator(
    mode: DPadMode,
    modifier: Modifier = Modifier,
) {
    val color = when (mode) {
        DPadMode.Media -> AccentBlue
        DPadMode.Presentation -> StatusGreen
        DPadMode.Desktop -> Color(0xFFFFB74D)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = mode.label,
            color = Color.White.copy(alpha = 0.6f),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun LandscapeModeIndicator(
    mode: DPadMode,
    modifier: Modifier = Modifier,
) {
    val color = when (mode) {
        DPadMode.Media -> AccentBlue
        DPadMode.Presentation -> StatusGreen
        DPadMode.Desktop -> Color(0xFFFFB74D)
    }

    Row(
        modifier = modifier,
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
            text = mode.label,
            color = Color.White.copy(alpha = 0.45f),
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun ModeLabel(mode: DPadMode) {
    val color = when (mode) {
        DPadMode.Media -> AccentBlue
        DPadMode.Presentation -> StatusGreen
        DPadMode.Desktop -> Color(0xFFFFB74D)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = mode.label,
            color = color,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun DisconnectedOverlay(
    state: NapperState,
    viewModel: NapperViewModel,
    onChangeDevice: () -> Unit,
) {
    val isConnecting = state.connectionState == ConnectionState.Connecting ||
            state.connectionState == ConnectionState.Reconnecting

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Disconnected",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White.copy(alpha = 0.6f),
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Tap Reconnect or choose a different device",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(32.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .clip(RoundedCornerShape(14.dp))
                .background(AccentBlue.copy(alpha = 0.15f))
                .clickable(enabled = !isConnecting) {
                    val host = state.lastConnectedHost
                    if (host != null) {
                        viewModel.dispatch(
                            NapperIntent.Connection.ManualConnect(host, state.lastConnectedPort)
                        )
                    }
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isConnecting) "Connecting..." else "Reconnect",
                color = if (isConnecting) AccentBlue.copy(alpha = 0.5f) else AccentBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
            )
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .clickable(onClick = onChangeDevice)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Change Device",
                color = Color.White.copy(alpha = 0.6f),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
            )
        }
    }
}
