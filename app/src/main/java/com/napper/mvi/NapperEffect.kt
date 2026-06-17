package com.napper.mvi

sealed interface NapperEffect {
    data class SendTransport(val event: TransportEvent) : NapperEffect
    data object StartBleScan : NapperEffect
    data object StopBleScan : NapperEffect
    data class StartMdnsDiscovery(val serviceType: String) : NapperEffect
    data object StopMdnsDiscovery : NapperEffect
    data object TriggerHaptic : NapperEffect
    data class ShowToast(val message: String) : NapperEffect
    data class LaunchPairing(val deviceAddress: String) : NapperEffect
    data object AcquireWakeLock : NapperEffect
    data object ReleaseWakeLock : NapperEffect
}

sealed interface TransportEvent {
    data class MouseMove(val dx: Float, val dy: Float) : TransportEvent
    data class MouseClick(val button: String, val action: String) : TransportEvent
    data class MouseScroll(val delta: Int, val horizontal: Boolean = false) : TransportEvent
    data class KeyPress(val key: String, val modifiers: List<String> = emptyList()) : TransportEvent
    data class KeyHold(val key: String, val modifiers: List<String> = emptyList()) : TransportEvent
    data class KeyRelease(val key: String) : TransportEvent
    data class MediaAction(val action: String) : TransportEvent
    data class Command(val name: String, val args: List<String> = emptyList()) : TransportEvent
}
