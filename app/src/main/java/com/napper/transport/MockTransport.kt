package com.napper.transport

import com.napper.mvi.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockTransport @Inject constructor() : Transport {

    private val _connectionState = MutableStateFlow(ConnectionState.Idle)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    var shouldFail: Boolean = false

    override suspend fun connect(host: String, port: Int): Result<Unit> {
        _connectionState.value = ConnectionState.Connecting
        delay(1000L)
        return if (shouldFail) {
            _connectionState.value = ConnectionState.Error
            Result.failure(Exception("Connection refused by $host:$port"))
        } else {
            _connectionState.value = ConnectionState.Connected
            Result.success(Unit)
        }
    }

    override suspend fun send(message: String): Result<Unit> {
        if (_connectionState.value != ConnectionState.Connected) {
            return Result.failure(Exception("Not connected"))
        }
        return Result.success(Unit)
    }

    override fun disconnect() {
        _connectionState.value = ConnectionState.Disconnected
    }

    fun reset() {
        _connectionState.value = ConnectionState.Idle
        shouldFail = false
    }
}
