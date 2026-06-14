package com.napper.transport

import com.napper.mvi.ConnectionState
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockTransportTest {

    private val transport = MockTransport()

    @Test
    fun `initial state is idle`() {
        assertEquals(ConnectionState.Idle, transport.connectionState.value)
    }

    @Test
    fun `successful connect transitions to connected`() = runTest {
        val result = transport.connect("192.168.1.100", 5420)
        assertTrue(result.isSuccess)
        assertEquals(ConnectionState.Connected, transport.connectionState.value)
    }

    @Test
    fun `failed connect transitions to error`() = runTest {
        transport.shouldFail = true
        val result = transport.connect("192.168.1.100", 5420)
        assertTrue(result.isFailure)
        assertEquals(ConnectionState.Error, transport.connectionState.value)
    }

    @Test
    fun `send fails when not connected`() = runTest {
        val result = transport.send("test")
        assertTrue(result.isFailure)
    }

    @Test
    fun `send succeeds when connected`() = runTest {
        transport.connect("192.168.1.100", 5420)
        val result = transport.send("test")
        assertTrue(result.isSuccess)
    }

    @Test
    fun `disconnect transitions to disconnected`() = runTest {
        transport.connect("192.168.1.100", 5420)
        transport.disconnect()
        assertEquals(ConnectionState.Disconnected, transport.connectionState.value)
    }

    @Test
    fun `reset returns to idle`() {
        transport.disconnect()
        transport.reset()
        assertEquals(ConnectionState.Idle, transport.connectionState.value)
    }

    @Test
    fun `connecting state is reported during connection`() = runTest {
        backgroundScope.launch {
            transport.connect("192.168.1.100", 5420)
        }
        yield()
        assertEquals(ConnectionState.Connecting, transport.connectionState.value)
    }
}
