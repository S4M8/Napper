package com.napper.transport

import android.util.Log
import com.napper.mvi.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow
import kotlin.math.roundToInt

@Singleton
class TcpTransport @Inject constructor() : Transport {

    companion object {
        private const val TAG = "TcpTransport"
    }

    private val _connectionState = MutableStateFlow(ConnectionState.Idle)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var socket: Socket? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var readJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0
    private var generation = 0L
    private val scope = CoroutineScope(Dispatchers.IO)

    private var _hostname = ""
    private var _port = 5420

    override suspend fun connect(host: String, port: Int): Result<Unit> {
        logD("connect: host=$host port=$port")
        cleanup()
        val gen = ++generation
        _hostname = host
        _port = port
        _connectionState.value = ConnectionState.Connecting

        return try {
            logD("creating socket...")
            val sock = Socket()
            logD("connecting to $host:$port (5s timeout)...")
            sock.connect(InetSocketAddress(host, port), 5000)
            logD("socket connected")
            sock.keepAlive = true
            sock.soTimeout = 3000
            socket = sock
            writer = OutputStreamWriter(sock.getOutputStream())
            reader = BufferedReader(InputStreamReader(sock.getInputStream()))

            logD("sending hello...")
            sendOrThrow("""{"type":"hello","version":1}""")
            logD("hello sent, waiting for welcome...")
            val response = reader?.readLine()
            logD("welcome response: $response")
            if (response == null || !response.contains("welcome")) {
                cleanup()
                return Result.failure(Exception("Unexpected handshake response: $response"))
            }

            logD("connection established")
            _connectionState.value = ConnectionState.Connected
            reconnectAttempts = 0
            startReader(gen)
            Result.success(Unit)
        } catch (e: Exception) {
            logE("connect failed: ${e.message}", e)
            cleanup()
            _connectionState.value = ConnectionState.Error
            Result.failure(e)
        }
    }

    override suspend fun send(message: String): Result<Unit> {
        return try {
            sendOrThrow(message)
            Result.success(Unit)
        } catch (e: Exception) {
            logW("send failed: ${e.message}")
            Result.failure(e)
        }
    }

    override fun disconnect() {
        logD("disconnect")
        cleanup()
        _connectionState.value = ConnectionState.Disconnected
        reconnectAttempts = 0
    }

    private fun cleanup() {
        readJob?.cancel()
        readJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        try {
            writer?.close()
            socket?.close()
        } catch (_: Exception) {}
        writer = null
        reader = null
        socket = null
    }

    private fun sendOrThrow(message: String) {
        val w = writer ?: throw Exception("Not connected")
        w.write(message)
        w.write("\n")
        w.flush()
    }

    private fun startReader(gen: Long) {
        readJob?.cancel()
        readJob = scope.launch {
            val r = reader ?: return@launch
            try {
                while (isActive) {
                    val line = try {
                        r.readLine()
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    if (line == null) break
                }
            } catch (_: Exception) { }
            if (_connectionState.value == ConnectionState.Connected && gen == generation) {
                scheduleReconnect(gen)
            }
        }
    }

    private fun scheduleReconnect(gen: Long) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            reconnectAttempts++
            val delayMs = calculateBackoff(reconnectAttempts)
            logD("reconnect in ${delayMs}ms (attempt $reconnectAttempts)")
            _connectionState.value = ConnectionState.Reconnecting
            delay(delayMs)
            if (_connectionState.value == ConnectionState.Reconnecting && gen == generation) {
                connect(_hostname, _port)
            }
        }
    }

    private fun calculateBackoff(attempt: Int): Long {
        val base = 1000L
        val cap = 30000L
        val exponential = (base * 2.0.pow((attempt - 1).toDouble())).roundToInt().toLong()
        return minOf(exponential, cap)
    }

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logE(msg: String, e: Exception? = null) {
        try { Log.e(TAG, msg, e) } catch (_: RuntimeException) {}
    }
}
