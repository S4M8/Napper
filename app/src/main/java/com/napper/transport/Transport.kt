package com.napper.transport

import com.napper.mvi.ConnectionState
import kotlinx.coroutines.flow.StateFlow

interface Transport {
    val connectionState: StateFlow<ConnectionState>

    suspend fun connect(host: String, port: Int): Result<Unit>
    suspend fun send(message: String): Result<Unit>
    fun disconnect()
}
