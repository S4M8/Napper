package com.napper.mvi

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.napper.transport.Transport
import com.napper.util.ConnectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class NapperViewModel @Inject constructor(
    private val transport: Transport,
    private val connectionStore: ConnectionStore,
) : ViewModel() {

    companion object {
        private const val TAG = "NapperViewModel"
    }

    private val _state = MutableStateFlow(NapperState())
    val state: StateFlow<NapperState> = _state.asStateFlow()

    private val _effects = Channel<NapperEffect>(Channel.BUFFERED)
    val effects: Flow<NapperEffect> = _effects.receiveAsFlow()

    private var savedHost: String? = null
    private var savedPort: Int = 5420

    init {
        observeTransportState()
        processEffects()
        autoConnect()
    }

    private fun autoConnect() {
        val host = connectionStore.lastHost ?: return
        val port = connectionStore.lastPort
        savedHost = host
        savedPort = port
        _state.value = _state.value.copy(
            lastConnectedHost = host,
            lastConnectedPort = port,
        )
        logD("auto-connect to $host:$port")
        dispatch(NapperIntent.Connection.ManualConnect(host, port))
    }

    fun dispatch(intent: NapperIntent) {
        logD("dispatch: $intent")
        val (newState, effects) = napperReducer(_state.value, intent)
        _state.value = newState
        logD("new state: ${newState.connectionState}, effects: ${effects.size}")
        viewModelScope.launch {
            effects.forEach { effect ->
                logD("sending effect: $effect")
                _effects.send(effect)
            }
        }
    }

    private fun observeTransportState() {
        viewModelScope.launch {
            transport.connectionState.collect { transportState ->
                logD("transport state changed: $transportState")
                when (transportState) {
                    ConnectionState.Connected -> {
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Connected,
                            error = null
                        )
                    }
                    ConnectionState.Disconnected -> {
                        val wasConnected = _state.value.connectionState == ConnectionState.Connected
                        if (wasConnected) {
                            _state.value = _state.value.copy(
                                connectionState = ConnectionState.Disconnected,
                                connectedDevice = null
                            )
                        }
                    }
                    ConnectionState.Error -> {
                        val wasConnecting = _state.value.connectionState == ConnectionState.Connecting
                        if (wasConnecting) {
                            _state.value = _state.value.copy(
                                connectionState = ConnectionState.Error,
                                error = NapperError.ConnectionFailed("Connection failed")
                            )
                        }
                    }
                    else -> {}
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
        logD("handleTransportEvent: $event")
        if (event is TransportEvent.Command) {
            handleCommand(event)
            return
        }
        val result = withContext(Dispatchers.IO) {
            val json = when (event) {
                is TransportEvent.MouseMove -> """{"type":"mouse_move","dx":${event.dx},"dy":${event.dy}}"""
                is TransportEvent.MouseClick -> """{"type":"mouse_click","button":"${event.button}","action":"${event.action}"}"""
                is TransportEvent.MouseScroll -> """{"type":"mouse_scroll","delta":${event.delta},"horizontal":${event.horizontal}}"""
                is TransportEvent.KeyPress -> """{"type":"key_press","key":"${event.key}","modifiers":[${event.modifiers.joinToString(",") { "\"$it\"" }}]}"""
                is TransportEvent.KeyHold -> """{"type":"key_hold","key":"${event.key}","modifiers":[${event.modifiers.joinToString(",") { "\"$it\"" }}]}"""
                is TransportEvent.KeyRelease -> """{"type":"key_release","key":"${event.key}"}"""
                is TransportEvent.MediaAction -> """{"type":"media","action":"${event.action}"}"""
                else -> return@withContext Result.success(Unit)
            }
            logD("sending $json")
            transport.send(json)
        }
        if (result.isFailure) {
            logW("send failed: ${result.exceptionOrNull()?.message}, disconnecting")
            transport.disconnect()
        }
    }

    private suspend fun handleCommand(event: TransportEvent.Command) {
        when (event.name) {
            "connect" -> {
                val parts = event.args.firstOrNull()?.split(":") ?: run {
                    logW("connect: no args")
                    _state.value = _state.value.copy(
                        connectionState = ConnectionState.Error,
                        error = NapperError.ConnectionFailed("No host specified")
                    )
                    return
                }
                if (parts.size == 2) {
                    val host = parts[0]
                    val port = parts[1].toIntOrNull() ?: 5420
                    logD("connect: calling transport.connect($host, $port)")
                    val result = withContext(Dispatchers.IO) {
                        transport.connect(host, port)
                    }
                    logD("connect: result = $result")
                    result.onSuccess {
                        logD("connect succeeded, saving connection")
                        savedHost = host
                        savedPort = port
                        connectionStore.lastHost = host
                        connectionStore.lastPort = port
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Connected,
                            error = null,
                            lastConnectedHost = host,
                            lastConnectedPort = port,
                        )
                    }
                    result.onFailure { error ->
                        logD("connect failed, setting state to Error")
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Error,
                            error = NapperError.ConnectionFailed(error.message ?: "Connection failed")
                        )
                    }
                } else {
                    logW("connect: unexpected parts size=${parts.size}: $parts")
                    _state.value = _state.value.copy(
                        connectionState = ConnectionState.Error,
                        error = NapperError.ConnectionFailed("Invalid address format: ${event.args.firstOrNull()}")
                    )
                }
            }
            "disconnect" -> {
                logD("disconnect")
                transport.disconnect()
                _state.value = _state.value.copy(
                    connectionState = ConnectionState.Disconnected,
                    connectedDevice = null
                )
            }
        }
    }

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (_: RuntimeException) {}
    }
}
