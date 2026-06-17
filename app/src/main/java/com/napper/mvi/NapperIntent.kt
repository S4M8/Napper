package com.napper.mvi

sealed interface NapperIntent {

    sealed interface Connection : NapperIntent {
        data class Connect(val device: DeviceInfo) : Connection
        data class Disconnect(val device: DeviceInfo) : Connection
        data class ForgetDevice(val device: DeviceInfo) : Connection
        data class ManualConnect(val host: String, val port: Int) : Connection
        data object StartScan : Connection
        data object StopScan : Connection
    }

    sealed interface Input : NapperIntent {
        data class JoystickMove(val dx: Float, val dy: Float) : Input
        data class JoystickTap(val kind: TapKind) : Input
        data class DPadPress(val direction: DPadDirection) : Input
        data class DPadRelease(val direction: DPadDirection) : Input
        data class DPadOKPress(val kind: TapKind) : Input
        data class GestureDetected(val gesture: Gesture) : Input
        data class KeyInput(val key: String, val modifiers: List<String>) : Input
    }

    sealed interface Mode : NapperIntent {
        data object CycleMode : Mode
        data class SetMode(val mode: DPadMode) : Mode
    }

    sealed interface Settings : NapperIntent {
        data class UpdateSettings(val settings: com.napper.mvi.Settings) : Settings
        data class SetCalibration(val calibration: Calibration) : Settings
    }

    data object ClearError : NapperIntent

    data class BleDeviceFound(val device: DeviceInfo) : NapperIntent
    data object BleScanFinished : NapperIntent
    data object BleScanFailed : NapperIntent
}

enum class TapKind { Single, Double, Long }

enum class DPadDirection { Up, Down, Left, Right }

sealed interface Gesture {
    data object TwoFingerTap : Gesture
    data class TwoFingerVerticalSwipe(val delta: Float) : Gesture
    data class TwoFingerHorizontalSwipe(val delta: Float) : Gesture
    data class ThreeFingerSwipe(val direction: SwipeDirection) : Gesture
}

enum class SwipeDirection { Left, Right }
