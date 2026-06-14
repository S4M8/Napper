package com.napper.transport

import com.napper.mvi.ConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TcpTransportTest {

    private val transport = TcpTransport()

    @Test
    fun `initial state is idle`() {
        assertEquals(ConnectionState.Idle, transport.connectionState.value)
    }

    @Test
    fun `connect to unreachable host returns failure`() {
        val result = runBlockingWithTimeout {
            transport.connect("192.0.2.1", 5420)
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun `disconnect when idle is safe`() {
        transport.disconnect()
        assertEquals(ConnectionState.Disconnected, transport.connectionState.value)
    }

    @Test
    fun `backoff increases with attempts`() {
        val transport = TcpTransport()
        val method = transport.javaClass.getDeclaredMethod("calculateBackoff", Int::class.javaPrimitiveType)
        method.isAccessible = true

        val attempt1 = method.invoke(transport, 1) as Long
        val attempt2 = method.invoke(transport, 2) as Long
        val attempt3 = method.invoke(transport, 3) as Long
        val attempt4 = method.invoke(transport, 4) as Long
        val attempt5 = method.invoke(transport, 5) as Long
        val attempt10 = method.invoke(transport, 10) as Long

        assertEquals(1000L, attempt1)
        assertEquals(2000L, attempt2)
        assertEquals(4000L, attempt3)
        assertEquals(8000L, attempt4)
        assertEquals(16000L, attempt5)
        assertTrue(attempt10 <= 30000L)
    }
}

private fun <T> runBlockingWithTimeout(block: suspend () -> T): T {
    return kotlinx.coroutines.runBlocking {
        withTimeout(10000L) { block() }
    }
}

private suspend fun <T> withTimeout(timeMillis: Long, block: suspend () -> T): T {
    return kotlinx.coroutines.withTimeout(timeMillis) { block() }
}
