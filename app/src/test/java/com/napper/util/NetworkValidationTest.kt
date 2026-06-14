package com.napper.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkValidationTest {

    @Test
    fun `valid IPv4 addresses`() {
        assertTrue(NetworkValidation.isValidIpOrHostname("192.168.1.1"))
        assertTrue(NetworkValidation.isValidIpOrHostname("10.0.0.1"))
        assertTrue(NetworkValidation.isValidIpOrHostname("172.16.0.1"))
        assertTrue(NetworkValidation.isValidIpOrHostname("0.0.0.0"))
        assertTrue(NetworkValidation.isValidIpOrHostname("255.255.255.255"))
        assertTrue(NetworkValidation.isValidIpOrHostname("8.8.8.8"))
    }

    @Test
    fun `invalid IPv4 addresses`() {
        assertFalse(NetworkValidation.isValidIpOrHostname("256.1.2.3"))
        assertFalse(NetworkValidation.isValidIpOrHostname(""))
        assertFalse(NetworkValidation.isValidIpOrHostname("   "))
        assertFalse(NetworkValidation.isValidIpOrHostname("host name"))
        assertFalse(NetworkValidation.isValidIpOrHostname("-host"))
        assertFalse(NetworkValidation.isValidIpOrHostname(".host"))
    }

    @Test
    fun `valid hostnames`() {
        assertTrue(NetworkValidation.isValidIpOrHostname("localhost"))
        assertTrue(NetworkValidation.isValidIpOrHostname("my-pc"))
        assertTrue(NetworkValidation.isValidIpOrHostname("napper.local"))
        assertTrue(NetworkValidation.isValidIpOrHostname("desktop"))
        assertTrue(NetworkValidation.isValidIpOrHostname("a"))
        assertTrue(NetworkValidation.isValidIpOrHostname("abc.def.ghi.jkl"))
        assertFalse(NetworkValidation.isValidIpOrHostname("host-"))
    }

    @Test
    fun `valid port numbers`() {
        assertTrue(NetworkValidation.isValidPort("5420"))
        assertTrue(NetworkValidation.isValidPort("1"))
        assertTrue(NetworkValidation.isValidPort("65535"))
        assertTrue(NetworkValidation.isValidPort("80"))
        assertTrue(NetworkValidation.isValidPort("443"))
    }

    @Test
    fun `invalid port numbers`() {
        assertFalse(NetworkValidation.isValidPort("0"))
        assertFalse(NetworkValidation.isValidPort("65536"))
        assertFalse(NetworkValidation.isValidPort(""))
        assertFalse(NetworkValidation.isValidPort("abc"))
        assertFalse(NetworkValidation.isValidPort("12.5"))
        assertFalse(NetworkValidation.isValidPort("-1"))
    }
}
