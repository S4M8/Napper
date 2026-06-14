package com.napper.mvi

import java.util.UUID

data class DeviceInfo(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val transport: TransportType = TransportType.TcpIp,
    val address: String,
    val port: Int? = null,
    val lastConnected: Long = 0L,
    val preferredMode: DPadMode = DPadMode.Media,
)

enum class TransportType { BleHid, TcpIp }

enum class ConnectionState {
    Idle,
    Scanning,
    Pairing,
    Connecting,
    Connected,
    Reconnecting,
    Disconnected,
    Error,
}

enum class DPadMode(val label: String) {
    Media("Media"),
    Presentation("Presentation"),
    Desktop("Desktop"),
}

enum class TouchState {
    Idle,
    JoystickActive,
    ClickLock,
    Gesture,
}

data class Calibration(
    val deadZone: Float = 0.05f,
    val fineThreshold: Float = 0.20f,
    val mediumThreshold: Float = 0.60f,
    val fineSensitivity: Float = 1.0f,
    val mediumSensitivity: Float = 3.0f,
    val fastSensitivity: Float = 8.0f,
    val scrollMultiplier: Float = 2.0f,
    val invertScroll: Boolean = false,
) {
    companion object {
        val Default = Calibration()
    }
}

data class Settings(
    val keepScreenOn: Boolean = true,
    val hapticFeedback: Boolean = true,
    val calibrations: Calibration = Calibration.Default,
) {
    companion object {
        val Default = Settings()
    }
}

sealed interface NapperError {
    data class ConnectionFailed(val reason: String) : NapperError
    data class TransportError(val reason: String) : NapperError
    data class PermissionDenied(val permission: String) : NapperError
    data object BluetoothUnavailable : NapperError
}

data class NapperState(
    val connectionState: ConnectionState = ConnectionState.Idle,
    val connectedDevice: DeviceInfo? = null,
    val activeMode: DPadMode = DPadMode.Media,
    val touchState: TouchState = TouchState.Idle,
    val calibration: Calibration = Calibration.Default,
    val knownDevices: List<DeviceInfo> = emptyList(),
    val settings: Settings = Settings.Default,
    val error: NapperError? = null,
    val discoveredDevices: List<DeviceInfo> = emptyList(),
    val lastConnectedHost: String? = null,
    val lastConnectedPort: Int = 5420,
)
