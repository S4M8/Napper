package com.napper.mvi

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.annotation.SuppressLint
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.napper.transport.BleHidTransport
import com.napper.transport.TcpTransport
import com.napper.transport.Transport
import com.napper.util.ConnectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class NapperViewModel @Inject constructor(
    private val tcpTransport: TcpTransport,
    private val bleTransport: BleHidTransport,
    private val connectionStore: ConnectionStore,
    @ApplicationContext private val context: Context,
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

    private var bleScanReceiver: BroadcastReceiver? = null
    private var tcpObserverJob: Job? = null
    private var bleObserverJob: Job? = null

    init {
        observeTransport(tcpTransport) { tcpObserverJob = it }
        observeTransport(bleTransport) { bleObserverJob = it }
        processEffects()
        autoConnect()
    }

    private fun activeTransport(): Transport = when (_state.value.connectedDevice?.transport) {
        TransportType.BleHid -> bleTransport
        TransportType.TcpIp, null -> tcpTransport
    }

    private fun observeTransport(transport: Transport, storeJob: (Job) -> Unit) {
        storeJob(viewModelScope.launch {
            transport.connectionState.collect { transportState ->
                val active = activeTransport()
                if (transport !== active) return@collect
                logD("transport[${transport::class.simpleName}] state: $transportState")
                when (transportState) {
                    ConnectionState.Connected -> {
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Connected,
                            error = null,
                        )
                    }
                    ConnectionState.Disconnected -> {
                        val wasConnected = _state.value.connectionState == ConnectionState.Connected
                        if (wasConnected) {
                            _state.value = _state.value.copy(
                                connectionState = ConnectionState.Disconnected,
                                connectedDevice = null,
                            )
                        }
                    }
                    ConnectionState.Scanning -> {
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Scanning,
                        )
                    }
                    ConnectionState.Error -> {
                        val wasConnecting = _state.value.connectionState == ConnectionState.Connecting
                        if (wasConnecting) {
                            _state.value = _state.value.copy(
                                connectionState = ConnectionState.Error,
                                error = NapperError.ConnectionFailed("Connection failed"),
                            )
                        }
                    }
                    else -> {}
                }
            }
        })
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
            is NapperEffect.StartBleScan -> startBleScan()
            is NapperEffect.StopBleScan -> stopBleScan()
            is NapperEffect.LaunchPairing -> launchPairing(effect.deviceAddress)
            is NapperEffect.StartMdnsDiscovery -> { }
            is NapperEffect.StopMdnsDiscovery -> { }
            is NapperEffect.TriggerHaptic -> { }
            is NapperEffect.ShowToast -> { }
            is NapperEffect.AcquireWakeLock -> { }
            is NapperEffect.ReleaseWakeLock -> { }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleScan() {
        logD("startBleScan")
        stopBleScan()
        _state.value = _state.value.copy(discoveredDevices = emptyList())
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            _state.value = _state.value.copy(
                connectionState = ConnectionState.Idle,
                error = NapperError.BluetoothUnavailable,
            )
            return
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? =
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        if (device != null && device.name != null) {
                            dispatch(NapperIntent.BleDeviceFound(
                                DeviceInfo(
                                    name = device.name ?: "Unknown",
                                    address = device.address,
                                    transport = TransportType.BleHid,
                                )
                            ))
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        dispatch(NapperIntent.BleScanFinished)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        bleScanReceiver = receiver
        adapter.startDiscovery()
    }

    @SuppressLint("MissingPermission")
    private fun stopBleScan() {
        logD("stopBleScan")
        bleScanReceiver?.let {
            try { context.unregisterReceiver(it) } catch (_: Exception) {}
        }
        bleScanReceiver = null
        BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery()
    }

    @SuppressLint("MissingPermission")
    private fun launchPairing(address: String) {
        logD("launchPairing: $address")
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
            val device = adapter.getRemoteDevice(address)
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                device.createBond()
            }
        } catch (e: SecurityException) {
            logW("cannot pair: ${e.message}")
        }
    }

    private suspend fun handleTransportEvent(event: TransportEvent) {
        logD("handleTransportEvent: $event")
        if (event is TransportEvent.Command) {
            handleCommand(event)
            return
        }
        val transport = activeTransport()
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
                val device = _state.value.connectedDevice
                if (device == null) {
                    _state.value = _state.value.copy(
                        connectionState = ConnectionState.Error,
                        error = NapperError.ConnectionFailed("No device selected"),
                    )
                    return
                }
                val transport = activeTransport()
                logD("connect: transport=${transport::class.simpleName}, device=$device")

                val result = withContext(Dispatchers.IO) {
                    when (device.transport) {
                        TransportType.TcpIp -> {
                            val host = device.address
                            val port = device.port ?: 5420
                            transport.connect(host, port)
                        }
                        TransportType.BleHid -> {
                            transport.connect(device.address, 0)
                        }
                    }
                }

                result.onSuccess {
                    logD("connect succeeded")
                    if (device.transport == TransportType.TcpIp) {
                        savedHost = device.address
                        savedPort = device.port ?: 5420
                        connectionStore.lastHost = device.address
                        connectionStore.lastPort = device.port ?: 5420
                        _state.value = _state.value.copy(
                            connectionState = ConnectionState.Connected,
                            error = null,
                            lastConnectedHost = device.address,
                            lastConnectedPort = device.port ?: 5420,
                        )
                    }
                }
                result.onFailure { error ->
                    logD("connect failed: ${error.message}")
                    _state.value = _state.value.copy(
                        connectionState = ConnectionState.Error,
                        error = NapperError.ConnectionFailed(error.message ?: "Connection failed"),
                    )
                }
            }
            "disconnect" -> {
                logD("disconnect")
                activeTransport().disconnect()
                _state.value = _state.value.copy(
                    connectionState = ConnectionState.Disconnected,
                    connectedDevice = null,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopBleScan()
    }

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (_: RuntimeException) {}
    }
}
