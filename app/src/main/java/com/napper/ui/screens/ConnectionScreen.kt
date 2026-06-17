package com.napper.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.napper.mvi.ConnectionState
import com.napper.mvi.DeviceInfo
import com.napper.mvi.NapperError
import com.napper.mvi.NapperIntent
import com.napper.mvi.NapperViewModel
import com.napper.mvi.TransportType
import com.napper.ui.theme.StatusGreen
import com.napper.ui.theme.StatusRed
import com.napper.util.NetworkValidation

@Composable
fun ConnectionScreen(
    onNavigateToControl: () -> Unit = {},
    viewModel: NapperViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("5420") }
    var hostError by remember { mutableStateOf<String?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }
    var needsBtPerm by remember { mutableStateOf(false) }

    val isConnected = state.connectionState == ConnectionState.Connected
    val isConnecting = state.connectionState == ConnectionState.Connecting
    val isAdvertising = state.connectionState == ConnectionState.Scanning

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        needsBtPerm = !allGranted
        if (allGranted) {
            val device = DeviceInfo(
                name = "Napper",
                transport = TransportType.BleHid,
                address = "BLE_HID",
            )
            viewModel.dispatch(NapperIntent.Connection.Connect(device))
        }
    }

    LaunchedEffect(state.lastConnectedHost) {
        val savedHost = state.lastConnectedHost
        if (savedHost != null && host.isEmpty()) {
            host = savedHost
            port = state.lastConnectedPort.toString()
        }
    }

    LaunchedEffect(isConnected) {
        if (isConnected && state.connectedDevice?.address != null) {
            onNavigateToControl()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (isConnected) "Connected" else "Connect to Device",
            style = MaterialTheme.typography.headlineMedium,
            color = if (isConnected) StatusGreen else MaterialTheme.colorScheme.onBackground,
        )

        Spacer(Modifier.height(24.dp))

        if (!isConnected && !isAdvertising) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("TCP/IP") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Bluetooth") },
                )
            }

            Spacer(Modifier.height(24.dp))

            when (selectedTab) {
                0 -> TcpConnectSection(
                    host = host,
                    port = port,
                    hostError = hostError,
                    portError = portError,
                    onHostChange = { host = it; hostError = null },
                    onPortChange = { port = it; portError = null },
                    onConnect = {
                        var valid = true
                        if (!NetworkValidation.isValidIpOrHostname(host)) {
                            hostError = if (host.isBlank()) "Host is required" else "Invalid host"
                            valid = false
                        }
                        if (!NetworkValidation.isValidPort(port)) {
                            portError = "Port must be 1-65535"
                            valid = false
                        }
                        if (valid) {
                            viewModel.dispatch(NapperIntent.Connection.ManualConnect(host, port.toInt()))
                        }
                    },
                    enabled = !isConnecting,
                )
                1 -> BleAdvertiseSection(
                    needsPermission = needsBtPerm,
                    onStartAdvertising = {
                        val bt = BluetoothAdapter.getDefaultAdapter()
                        if (bt == null || !bt.isEnabled) {
                            needsBtPerm = true
                            return@BleAdvertiseSection
                        }
                        val permissions = mutableListOf<String>()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE)
                                != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissions.add(Manifest.permission.BLUETOOTH_ADVERTISE)
                            }
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                                != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }
                        if (permissions.isNotEmpty()) {
                            permLauncher.launch(permissions.toTypedArray())
                        } else {
                            val device = DeviceInfo(
                                name = "Napper",
                                transport = TransportType.BleHid,
                                address = "BLE_HID",
                            )
                            viewModel.dispatch(NapperIntent.Connection.Connect(device))
                        }
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
        }

        if (isAdvertising) {
            BleAdvertiseActive(viewModel = viewModel, state = state)
            Spacer(Modifier.height(16.dp))
        }

        ConnectionStatus(state.connectionState, state.connectedDevice?.name, state.error)

        if (isConnected) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onNavigateToControl,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
                ) {
                    Text("Controls")
                }
                OutlinedButton(
                    onClick = {
                        val device = state.connectedDevice
                        if (device != null) {
                            viewModel.dispatch(NapperIntent.Connection.Disconnect(device))
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
                ) {
                    Text("Disconnect")
                }
            }
        }
    }
}

@Composable
private fun TcpConnectSection(
    host: String,
    port: String,
    hostError: String?,
    portError: String?,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    enabled: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = host,
            onValueChange = onHostChange,
            label = { Text("Host") },
            placeholder = { Text("192.168.1.100") },
            isError = hostError != null,
            supportingText = hostError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = port,
            onValueChange = onPortChange,
            label = { Text("Port") },
            placeholder = { Text("5420") },
            isError = portError != null,
            supportingText = portError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onConnect,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Connect")
        }
    }
}

@Composable
private fun BleAdvertiseSection(
    needsPermission: Boolean,
    onStartAdvertising: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (needsPermission) {
            Text(
                text = "Bluetooth permission required to advertise as a HID device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = "Your phone will appear as a Bluetooth keyboard and mouse. " +
                "Open Bluetooth settings on your PC and pair with 'Napper'.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onStartAdvertising,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Start Advertising")
        }
    }
}

@Composable
private fun BleAdvertiseActive(
    viewModel: NapperViewModel = hiltViewModel(),
    state: com.napper.mvi.NapperState = com.napper.mvi.NapperState(),
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Discoverable as 'Napper'",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Open Bluetooth settings on your PC and connect.\n" +
                "Make sure Bluetooth is enabled on both devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = {
                val device = state.connectedDevice
                if (device != null) {
                    viewModel.dispatch(NapperIntent.Connection.Disconnect(device))
                }
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
        ) {
            Text("Stop Advertising")
        }
    }
}

@Composable
private fun ConnectionStatus(
    connectionState: ConnectionState,
    deviceName: String?,
    error: NapperError?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        when (connectionState) {
            ConnectionState.Idle, ConnectionState.Disconnected -> {
                Text(
                    text = "Ready to connect",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ConnectionState.Scanning -> {
                Text(
                    text = "Waiting for PC connection...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            ConnectionState.Pairing -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(text = "Pairing...", style = MaterialTheme.typography.bodyMedium)
            }
            ConnectionState.Connecting -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(text = "Connecting...", style = MaterialTheme.typography.bodyMedium)
            }
            ConnectionState.Connected -> {
                Text(
                    text = "Connected to ${deviceName ?: "device"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusGreen,
                )
            }
            ConnectionState.Reconnecting -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(text = "Reconnecting...", style = MaterialTheme.typography.bodyMedium)
            }
            ConnectionState.Error -> {
                val message = when (val e = error) {
                    is NapperError.ConnectionFailed -> e.reason
                    is NapperError.PermissionDenied -> "Permission denied: ${e.permission}"
                    is NapperError.BluetoothUnavailable -> "Bluetooth not available"
                    else -> "Connection failed"
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
