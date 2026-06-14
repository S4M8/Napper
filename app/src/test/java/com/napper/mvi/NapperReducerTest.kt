package com.napper.mvi

import com.napper.mvi.NapperIntent.Connection.ManualConnect
import com.napper.mvi.NapperIntent.Mode.SetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NapperReducerTest {

    private val initialState = NapperState()

    @Test
    fun `cycle mode cycles through media presentation desktop`() {
        val (state1, _) = napperReducer(initialState, NapperIntent.Mode.CycleMode)
        assertEquals(DPadMode.Presentation, state1.activeMode)

        val (state2, _) = napperReducer(state1, NapperIntent.Mode.CycleMode)
        assertEquals(DPadMode.Desktop, state2.activeMode)

        val (state3, _) = napperReducer(state2, NapperIntent.Mode.CycleMode)
        assertEquals(DPadMode.Media, state3.activeMode)
    }

    @Test
    fun `set mode changes to specified mode`() {
        val (state, _) = napperReducer(initialState, SetMode(DPadMode.Desktop))
        assertEquals(DPadMode.Desktop, state.activeMode)
    }

    @Test
    fun `set mode to same mode emits no effects`() {
        val (state, effects) = napperReducer(initialState, SetMode(DPadMode.Media))
        assertEquals(DPadMode.Media, state.activeMode)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `cycle mode triggers haptic effect`() {
        val (_, effects) = napperReducer(initialState, NapperIntent.Mode.CycleMode)
        assertTrue(effects.any { it is NapperEffect.TriggerHaptic })
    }

    @Test
    fun `connect transitions to connecting state`() {
        val device = DeviceInfo(name = "test-pc", address = "192.168.1.100", port = 5420)
        val (state, effects) = napperReducer(initialState, NapperIntent.Connection.Connect(device))

        assertEquals(ConnectionState.Connecting, state.connectionState)
        assertEquals(device, state.connectedDevice)
        assertTrue(effects.any { it is NapperEffect.SendTransport })
    }

    @Test
    fun `connect when already connected does nothing`() {
        val connectedState = initialState.copy(
            connectionState = ConnectionState.Connected,
            connectedDevice = DeviceInfo(name = "pc1", address = "1.2.3.4"),
        )
        val device = DeviceInfo(name = "pc2", address = "5.6.7.8")
        val (state, effects) = napperReducer(connectedState, NapperIntent.Connection.Connect(device))

        assertEquals(ConnectionState.Connected, state.connectionState)
        assertEquals("pc1", state.connectedDevice?.name)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `manual connect creates device and transitions to connecting`() {
        val (state, effects) = napperReducer(initialState, ManualConnect("192.168.1.50", 5420))

        assertEquals(ConnectionState.Connecting, state.connectionState)
        assertEquals("192.168.1.50", state.connectedDevice?.name)
        assertEquals(5420, state.connectedDevice?.port)
        assertEquals(TransportType.TcpIp, state.connectedDevice?.transport)
        assertTrue(effects.any { it is NapperEffect.SendTransport })
    }

    @Test
    fun `disconnect when connected clears connection`() {
        val connectedState = initialState.copy(
            connectionState = ConnectionState.Connected,
            connectedDevice = DeviceInfo(name = "pc", address = "1.2.3.4"),
        )
        val (state, effects) = napperReducer(
            connectedState,
            NapperIntent.Connection.Disconnect(connectedState.connectedDevice!!)
        )

        assertEquals(ConnectionState.Disconnected, state.connectionState)
        assertEquals(null, state.connectedDevice)
        assertTrue(effects.any { it is NapperEffect.SendTransport })
    }

    @Test
    fun `disconnect when idle does nothing`() {
        val device = DeviceInfo(name = "pc", address = "1.2.3.4")
        val (state, effects) = napperReducer(initialState, NapperIntent.Connection.Disconnect(device))

        assertEquals(ConnectionState.Idle, state.connectionState)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `forget device removes from list`() {
        val device = DeviceInfo(name = "pc", address = "1.2.3.4")
        val stateWithDevice = initialState.copy(knownDevices = listOf(device))

        val (state, _) = napperReducer(stateWithDevice, NapperIntent.Connection.ForgetDevice(device))
        assertTrue(state.knownDevices.isEmpty())
    }

    @Test
    fun `start scan transitions to scanning state`() {
        val (state, effects) = napperReducer(initialState, NapperIntent.Connection.StartScan)

        assertEquals(ConnectionState.Scanning, state.connectionState)
        assertTrue(effects.any { it is NapperEffect.StartBleScan })
        assertTrue(effects.any { it is NapperEffect.StartMdnsDiscovery })
    }

    @Test
    fun `joystick move when not connected does nothing`() {
        val (state, effects) = napperReducer(initialState, NapperIntent.Input.JoystickMove(10f, 20f))
        assertEquals(TouchState.Idle, state.touchState)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `joystick move when connected sends transport event`() {
        val connectedState = initialState.copy(connectionState = ConnectionState.Connected)
        val (state, effects) = napperReducer(connectedState, NapperIntent.Input.JoystickMove(10f, 20f))
        assertEquals(TouchState.JoystickActive, state.touchState)
        assertTrue(effects.any { it is NapperEffect.SendTransport })
    }

    @Test
    fun `dpad press in media mode sends media action`() {
        val connectedState = initialState.copy(
            connectionState = ConnectionState.Connected,
            activeMode = DPadMode.Media,
        )
        val (state, effects) = napperReducer(
            connectedState,
            NapperIntent.Input.DPadPress(DPadDirection.Up)
        )

        assertEquals(connectedState.activeMode, state.activeMode)
        val transportEvents = effects.filterIsInstance<NapperEffect.SendTransport>()
        assertTrue(transportEvents.isNotEmpty())
    }

    @Test
    fun `dpad ok long press cycles mode`() {
        val connectedState = initialState.copy(connectionState = ConnectionState.Connected)
        val (state, effects) = napperReducer(
            connectedState,
            NapperIntent.Input.DPadOKPress(TapKind.Long)
        )

        assertEquals(DPadMode.Presentation, state.activeMode)
        assertTrue(effects.any { it is NapperEffect.TriggerHaptic })
    }

    @Test
    fun `dpad ok single press in media mode sends play_pause`() {
        val connectedState = initialState.copy(
            connectionState = ConnectionState.Connected,
            activeMode = DPadMode.Media,
        )
        val (_, effects) = napperReducer(
            connectedState,
            NapperIntent.Input.DPadOKPress(TapKind.Single)
        )

        val transportEvent = effects.filterIsInstance<NapperEffect.SendTransport>().firstOrNull()
        assertTrue(transportEvent != null)
    }

    @Test
    fun `clear error resets error state`() {
        val errorState = initialState.copy(error = NapperError.ConnectionFailed("timeout"))
        val (state, _) = napperReducer(errorState, NapperIntent.ClearError)
        assertEquals(null, state.error)
    }

    @Test
    fun `update settings stores settings`() {
        val newSettings = Settings(keepScreenOn = false)
        val (state, _) = napperReducer(initialState, NapperIntent.Settings.UpdateSettings(newSettings))
        assertEquals(newSettings, state.settings)
    }

    @Test
    fun `two finger gesture triggers right click`() {
        val connectedState = initialState.copy(connectionState = ConnectionState.Connected)
        val (_, effects) = napperReducer(
            connectedState,
            NapperIntent.Input.GestureDetected(Gesture.TwoFingerTap)
        )

        val transportEvents = effects.filterIsInstance<NapperEffect.SendTransport>()
        assertEquals(1, transportEvents.size)
    }
}
