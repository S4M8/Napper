package com.napper.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.napper.transport.Transport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NapperViewModel @Inject constructor(
    private val transport: Transport,
) : ViewModel() {

    private val _state = MutableStateFlow(NapperState())
    val state: StateFlow<NapperState> = _state.asStateFlow()

    private val _effects = Channel<NapperEffect>(Channel.BUFFERED)
    val effects: Flow<NapperEffect> = _effects.receiveAsFlow()

    init {
        observeTransportState()
        processEffects()
    }

    fun dispatch(intent: NapperIntent) {
        val (newState, effects) = napperReducer(_state.value, intent)
        _state.value = newState
        viewModelScope.launch {
            effects.forEach { effect ->
                _effects.send(effect)
            }
        }
    }

    private fun observeTransportState() {
        viewModelScope.launch {
            transport.connectionState.collect { transportState ->
                val current = _state.value
                if (transportState == ConnectionState.Connected &&
                    current.connectionState == ConnectionState.Connecting
                ) {
                    _state.value = current.copy(
                        connectionState = ConnectionState.Connected,
                        error = null,
                    )
                } else if (transportState == ConnectionState.Error &&
                    current.connectionState == ConnectionState.Connecting
                ) {
                    _state.value = current.copy(
                        connectionState = ConnectionState.Error,
                        error = NapperError.ConnectionFailed("Connection failed"),
                    )
                } else if (transportState == ConnectionState.Disconnected &&
                    current.connectionState == ConnectionState.Connected
                ) {
                    _state.value = current.copy(
                        connectionState = ConnectionState.Disconnected,
                        connectedDevice = null,
                    )
                }
            }
        }
    }

    private fun processEffects() {
        viewModelScope.launch {
            effects.collect { effect ->
                handleEffect(effect)
            }
        }
    }

    private suspend fun handleEffect(effect: NapperEffect) {
        when (effect) {
            is NapperEffect.SendTransport -> handleTransportEvent(effect.event)
            is NapperEffect.StartBleScan -> { }
            is NapperEffect.StopBleScan -> { }
            is NapperEffect.StartMdnsDiscovery -> { }
            is NapperEffect.StopMdnsDiscovery -> { }
            is NapperEffect.TriggerHaptic -> { }
            is NapperEffect.ShowToast -> { }
            is NapperEffect.LaunchPairing -> { }
            is NapperEffect.AcquireWakeLock -> { }
            is NapperEffect.ReleaseWakeLock -> { }
        }
    }

    private suspend fun handleTransportEvent(event: TransportEvent) {
        when (event) {
            is TransportEvent.MouseMove -> transport.send(
                """{"type":"mouse_move","dx":${event.dx},"dy":${event.dy}}"""
            )
            is TransportEvent.MouseClick -> transport.send(
                """{"type":"mouse_click","button":"${event.button}","action":"${event.action}"}"""
            )
            is TransportEvent.MouseScroll -> transport.send(
                """{"type":"mouse_scroll","delta":${event.delta},"horizontal":${event.horizontal}}"""
            )
            is TransportEvent.KeyPress -> transport.send(
                """{"type":"key_press","key":"${event.key}","modifiers":[${event.modifiers.joinToString(",") { "\"$it\"" }}]}"""
            )
            is TransportEvent.KeyHold -> transport.send(
                """{"type":"key_hold","key":"${event.key}","modifiers":[${event.modifiers.joinToString(",") { "\"$it\"" }}]}"""
            )
            is TransportEvent.KeyRelease -> transport.send(
                """{"type":"key_release","key":"${event.key}"}"""
            )
            is TransportEvent.MediaAction -> transport.send(
                """{"type":"media","action":"${event.action}"}"""
            )
            is TransportEvent.Command -> handleCommand(event)
        }
    }

    private suspend fun handleCommand(event: TransportEvent.Command) {
        when (event.name) {
            "connect" -> {
                val parts = event.args.firstOrNull()?.split(":") ?: return
                if (parts.size == 2) {
                    transport.connect(parts[0], parts[1].toIntOrNull() ?: 5420)
                }
            }
            "disconnect" -> transport.disconnect()
        }
    }
}
