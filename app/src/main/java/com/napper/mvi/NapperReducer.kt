package com.napper.mvi

import com.napper.mvi.NapperIntent.Connection.ManualConnect

typealias ReducerResult = Pair<NapperState, List<NapperEffect>>

fun napperReducer(state: NapperState, intent: NapperIntent): ReducerResult {
    return when (intent) {
        is NapperIntent.Connection.Connect -> reduceConnect(state, intent)
        is NapperIntent.Connection.Disconnect -> reduceDisconnect(state, intent)
        is NapperIntent.Connection.ForgetDevice -> reduceForgetDevice(state, intent)
        is ManualConnect -> reduceManualConnect(state, intent)
        is NapperIntent.Connection.StartScan -> reduceStartScan(state)
        is NapperIntent.Connection.StopScan -> reduceStopScan(state)

        is NapperIntent.Input.JoystickMove -> reduceJoystickMove(state, intent)
        is NapperIntent.Input.JoystickTap -> reduceJoystickTap(state, intent)
        is NapperIntent.Input.DPadPress -> reduceDPadPress(state, intent)
        is NapperIntent.Input.DPadRelease -> reduceDPadRelease(state, intent)
        is NapperIntent.Input.DPadOKPress -> reduceDPadOKPress(state, intent)
        is NapperIntent.Input.GestureDetected -> reduceGesture(state, intent)
        is NapperIntent.Input.KeyInput -> reduceKeyInput(state, intent)

        is NapperIntent.Mode.CycleMode -> reduceCycleMode(state)
        is NapperIntent.Mode.SetMode -> reduceSetMode(state, intent)

        is NapperIntent.Settings.UpdateSettings -> reduceUpdateSettings(state, intent)
        is NapperIntent.Settings.SetCalibration -> reduceSetCalibration(state, intent)

        is NapperIntent.BleDeviceFound -> reduceBleDeviceFound(state, intent)
        is NapperIntent.BleScanFinished -> reduceBleScanFinished(state)
        is NapperIntent.BleScanFailed -> reduceBleScanFailed(state)
        is NapperIntent.ClearError -> state.copy(error = null) to emptyList()
    }
}

private fun reduceConnect(state: NapperState, intent: NapperIntent.Connection.Connect): ReducerResult {
    if (state.connectionState == ConnectionState.Connected) {
        return state to emptyList()
    }
    val newState = state.copy(
        connectionState = ConnectionState.Connecting,
        connectedDevice = intent.device,
        error = null,
    )
    val effects = listOf(
        NapperEffect.SendTransport(
            TransportEvent.Command("connect", listOf(intent.device.address))
        )
    )
    return newState to effects
}

private fun reduceDisconnect(state: NapperState, intent: NapperIntent.Connection.Disconnect): ReducerResult {
    if (state.connectionState != ConnectionState.Connected &&
        state.connectionState != ConnectionState.Scanning) {
        return state to emptyList()
    }
    val newState = state.copy(
        connectionState = ConnectionState.Disconnected,
        connectedDevice = null,
        error = null,
    )
    return newState to listOf(
        NapperEffect.SendTransport(TransportEvent.Command("disconnect", emptyList()))
    )
}

private fun reduceForgetDevice(state: NapperState, intent: NapperIntent.Connection.ForgetDevice): ReducerResult {
    val updatedDevices = state.knownDevices.filter { it.id != intent.device.id }
    val newState = state.copy(knownDevices = updatedDevices)
    val effects = if (intent.device.id == state.connectedDevice?.id) {
        listOf(NapperEffect.SendTransport(TransportEvent.Command("disconnect", emptyList())))
    } else {
        emptyList()
    }
    return newState to effects
}

private fun reduceManualConnect(state: NapperState, intent: ManualConnect): ReducerResult {
    val device = DeviceInfo(
        name = intent.host,
        transport = TransportType.TcpIp,
        address = intent.host,
        port = intent.port,
        lastConnected = System.currentTimeMillis(),
    )
    return state.copy(
        connectionState = ConnectionState.Connecting,
        connectedDevice = device,
        error = null,
    ) to listOf(
        NapperEffect.SendTransport(
            TransportEvent.Command("connect", listOf("${intent.host}:${intent.port}"))
        )
    )
}

private fun reduceStartScan(state: NapperState): ReducerResult {
    if (state.connectionState == ConnectionState.Scanning) {
        return state to emptyList()
    }
    return state.copy(connectionState = ConnectionState.Scanning, error = null) to
        listOf(NapperEffect.StartBleScan, NapperEffect.StartMdnsDiscovery("_napper._tcp"))
}

private fun reduceStopScan(state: NapperState): ReducerResult {
    return state.copy(connectionState = ConnectionState.Idle) to
        listOf(NapperEffect.StopBleScan, NapperEffect.StopMdnsDiscovery)
}

private fun reduceJoystickMove(state: NapperState, intent: NapperIntent.Input.JoystickMove): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    val effects = mutableListOf<NapperEffect>()
    effects.add(NapperEffect.SendTransport(TransportEvent.MouseMove(intent.dx, intent.dy)))
    return state.copy(touchState = TouchState.JoystickActive) to effects
}

private fun reduceJoystickTap(state: NapperState, intent: NapperIntent.Input.JoystickTap): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    val effects = mutableListOf<NapperEffect>()
    when (intent.kind) {
        TapKind.Single -> {
            effects.add(NapperEffect.SendTransport(TransportEvent.MouseClick("left", "click")))
        }
        TapKind.Double -> {
            val newTouchState = if (state.touchState == TouchState.ClickLock) TouchState.Idle else TouchState.ClickLock
            effects.add(NapperEffect.SendTransport(TransportEvent.MouseClick("left", if (newTouchState == TouchState.ClickLock) "down" else "up")))
            effects.add(NapperEffect.TriggerHaptic)
            return state.copy(touchState = newTouchState) to effects
        }
        TapKind.Long -> {
            effects.add(NapperEffect.SendTransport(TransportEvent.MouseClick("right", "click")))
        }
    }
    return state to effects
}

private fun reduceDPadPress(state: NapperState, intent: NapperIntent.Input.DPadPress): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    val event = when (state.activeMode) {
        DPadMode.Media -> when (intent.direction) {
            DPadDirection.Up -> TransportEvent.MediaAction("vol_up")
            DPadDirection.Down -> TransportEvent.MediaAction("vol_down")
            DPadDirection.Left -> TransportEvent.MediaAction("prev")
            DPadDirection.Right -> TransportEvent.MediaAction("next")
        }
        DPadMode.Presentation -> when (intent.direction) {
            DPadDirection.Up -> TransportEvent.KeyPress("PageUp")
            DPadDirection.Down -> TransportEvent.KeyPress("PageDown")
            DPadDirection.Left -> TransportEvent.KeyPress("ArrowLeft")
            DPadDirection.Right -> TransportEvent.KeyPress("ArrowRight")
        }
        DPadMode.Desktop -> when (intent.direction) {
            DPadDirection.Up -> TransportEvent.KeyPress("ArrowUp")
            DPadDirection.Down -> TransportEvent.KeyPress("ArrowDown")
            DPadDirection.Left -> TransportEvent.KeyPress("ArrowLeft")
            DPadDirection.Right -> TransportEvent.KeyPress("ArrowRight")
        }
    }
    return state to listOf(NapperEffect.SendTransport(event))
}

private fun reduceDPadRelease(state: NapperState, intent: NapperIntent.Input.DPadRelease): ReducerResult {
    return state to emptyList()
}

private fun reduceDPadOKPress(state: NapperState, intent: NapperIntent.Input.DPadOKPress): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    when (intent.kind) {
        TapKind.Long -> return reduceCycleMode(state)
        TapKind.Single -> {
            val event = when (state.activeMode) {
                DPadMode.Media -> TransportEvent.MediaAction("play_pause")
                DPadMode.Presentation -> TransportEvent.KeyPress("b")
                DPadMode.Desktop -> TransportEvent.KeyPress("Enter")
            }
            return state to listOf(NapperEffect.SendTransport(event))
        }
        TapKind.Double -> return state to emptyList()
    }
}

private fun reduceGesture(state: NapperState, intent: NapperIntent.Input.GestureDetected): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    val effects = when (intent.gesture) {
        Gesture.TwoFingerTap -> listOf(
            NapperEffect.SendTransport(TransportEvent.MouseClick("right", "click"))
        )
        is Gesture.TwoFingerVerticalSwipe -> {
            val delta = (intent.gesture.delta * state.calibration.scrollMultiplier).toInt()
            listOf(NapperEffect.SendTransport(TransportEvent.MouseScroll(delta)))
        }
        is Gesture.TwoFingerHorizontalSwipe -> {
            val delta = (intent.gesture.delta * state.calibration.scrollMultiplier).toInt()
            listOf(NapperEffect.SendTransport(TransportEvent.MouseScroll(delta, horizontal = true)))
        }
        is Gesture.ThreeFingerSwipe -> listOf(
            NapperEffect.SendTransport(
                TransportEvent.KeyPress(
                    key = "Tab",
                    modifiers = listOf("Ctrl", "Alt")
                )
            )
        )
    }
    return state.copy(touchState = TouchState.Gesture) to effects
}

private fun reduceKeyInput(state: NapperState, intent: NapperIntent.Input.KeyInput): ReducerResult {
    if (state.connectionState != ConnectionState.Connected) {
        return state to emptyList()
    }
    return state to listOf(
        NapperEffect.SendTransport(TransportEvent.KeyPress(intent.key, intent.modifiers))
    )
}

private fun reduceBleDeviceFound(state: NapperState, intent: NapperIntent.BleDeviceFound): ReducerResult {
    val found = intent.device
    if (state.discoveredDevices.any { it.address == found.address }) {
        return state to emptyList()
    }
    return state.copy(discoveredDevices = state.discoveredDevices + found) to emptyList()
}

private fun reduceBleScanFinished(state: NapperState): ReducerResult {
    return state.copy(connectionState = ConnectionState.Idle) to
        listOf(NapperEffect.StopBleScan)
}

private fun reduceBleScanFailed(state: NapperState): ReducerResult {
    return state.copy(
        connectionState = ConnectionState.Idle,
        error = NapperError.ConnectionFailed("Bluetooth scan failed"),
    ) to listOf(NapperEffect.StopBleScan)
}

private fun reduceCycleMode(state: NapperState): ReducerResult {
    val nextMode = when (state.activeMode) {
        DPadMode.Media -> DPadMode.Presentation
        DPadMode.Presentation -> DPadMode.Desktop
        DPadMode.Desktop -> DPadMode.Media
    }
    return state.copy(activeMode = nextMode) to listOf(NapperEffect.TriggerHaptic)
}

private fun reduceSetMode(state: NapperState, intent: NapperIntent.Mode.SetMode): ReducerResult {
    if (intent.mode == state.activeMode) {
        return state to emptyList()
    }
    return state.copy(activeMode = intent.mode) to listOf(NapperEffect.TriggerHaptic)
}

private fun reduceUpdateSettings(state: NapperState, intent: NapperIntent.Settings.UpdateSettings): ReducerResult {
    return state.copy(settings = intent.settings) to emptyList()
}

private fun reduceSetCalibration(state: NapperState, intent: NapperIntent.Settings.SetCalibration): ReducerResult {
    return state.copy(calibration = intent.calibration) to
        listOf(NapperEffect.TriggerHaptic)
}
