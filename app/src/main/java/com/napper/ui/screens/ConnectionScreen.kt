package com.napper.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.napper.mvi.ConnectionState
import com.napper.mvi.NapperError
import com.napper.mvi.NapperIntent
import com.napper.mvi.NapperViewModel
import com.napper.ui.theme.StatusGreen
import com.napper.ui.theme.StatusRed
import com.napper.util.NetworkValidation

@Composable
fun ConnectionScreen(
    onNavigateToControl: () -> Unit = {},
    viewModel: NapperViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("5420") }
    var hostError by remember { mutableStateOf<String?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }

    val isConnected = state.connectionState == ConnectionState.Connected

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

        Spacer(Modifier.height(32.dp))

        OutlinedTextField(
            value = host,
            onValueChange = {
                host = it
                hostError = null
            },
            label = { Text("Host") },
            placeholder = { Text("192.168.1.100") },
            isError = hostError != null,
            supportingText = hostError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            singleLine = true,
            enabled = !isConnected,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = port,
            onValueChange = {
                port = it.filter { c -> c.isDigit() }
                portError = null
            },
            label = { Text("Port") },
            placeholder = { Text("5420") },
            isError = portError != null,
            supportingText = portError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            singleLine = true,
            enabled = !isConnected,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )

        Spacer(Modifier.height(24.dp))

        ConnectionStatus(state.connectionState, state.connectedDevice?.name, state.error)

        Spacer(Modifier.height(16.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isConnected) {
                Button(
                    onClick = onNavigateToControl,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusGreen,
                    )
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
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = StatusRed,
                    )
                ) {
                    Text("Disconnect")
                }
            } else {
                Button(
                    onClick = {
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
                    enabled = state.connectionState != ConnectionState.Connecting
                ) {
                    Text("Connect")
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatus(connectionState: ConnectionState, deviceName: String?, error: NapperError?) {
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
            ConnectionState.Scanning, ConnectionState.Pairing -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Scanning...",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ConnectionState.Connecting -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Connecting...",
                    style = MaterialTheme.typography.bodyMedium,
                )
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
                Text(
                    text = "Reconnecting...",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ConnectionState.Error -> {
                val message = when (val e = error) {
                    is NapperError.ConnectionFailed -> e.reason
                    is NapperError.PermissionDenied -> "Permission denied: ${e.permission}"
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
