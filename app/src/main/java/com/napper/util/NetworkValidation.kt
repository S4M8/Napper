package com.napper.util

object NetworkValidation {

    fun isValidIpOrHostname(host: String): Boolean {
        if (host.isBlank()) return false
        if (host.startsWith("-") || host.startsWith(".")) return false
        if (host.contains(" ")) return false

        val ipPattern = Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")
        if (ipPattern.matches(host)) {
            return host.split(".").all { it.toIntOrNull() in 0..255 }
        }

        if (host.length == 1) return host[0].isLetterOrDigit()
        val hostnamePattern = Regex("^[a-zA-Z0-9][a-zA-Z0-9.-]*[a-zA-Z0-9]$")
        return hostnamePattern.matches(host)
    }

    fun isValidPort(port: String): Boolean {
        val portNum = port.toIntOrNull()
        return portNum != null && portNum in 1..65535
    }
}
