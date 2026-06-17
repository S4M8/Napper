package com.napper.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import com.napper.mvi.ConnectionState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class BleHidTransport @Inject constructor(
    @ApplicationContext private val context: Context,
) : Transport {

    companion object {
        private const val TAG = "BleHidTransport"

        private val HID_SERVICE_UUID = UUID.fromString("00001812-0000-1000-8000-00805F9B34FB")
        private val HID_INFORMATION_UUID = UUID.fromString("00002A4A-0000-1000-8000-00805F9B34FB")
        private val REPORT_MAP_UUID = UUID.fromString("00002A4B-0000-1000-8000-00805F9B34FB")
        private val HID_CONTROL_POINT_UUID = UUID.fromString("00002A4C-0000-1000-8000-00805F9B34FB")
        private val REPORT_UUID = UUID.fromString("00002A4D-0000-1000-8000-00805F9B34FB")
        private val PROTOCOL_MODE_UUID = UUID.fromString("00002A4E-0000-1000-8000-00805F9B34FB")
        private val REPORT_REFERENCE_UUID = UUID.fromString("00002908-0000-1000-8000-00805F9B34FB")
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

        private fun b(vararg ints: Int): ByteArray = ByteArray(ints.size) { i -> ints[i].toByte() }

        private val HID_REPORT_DESCRIPTOR = b(
            // Mouse (Report ID 1)
            0x05, 0x01, 0x09, 0x02, 0xA1, 0x01,
            0x85, 0x01,
            0x09, 0x01, 0xA1, 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03,
            0x15, 0x00, 0x25, 0x01,
            0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x05, 0x81, 0x03,
            0x05, 0x01,
            0x09, 0x30, 0x15, 0x81, 0x25, 0x7F,
            0x75, 0x08, 0x95, 0x01, 0x81, 0x06,
            0x09, 0x31, 0x95, 0x01, 0x81, 0x06,
            0x09, 0x38, 0x95, 0x01, 0x81, 0x06,
            0xC0, 0xC0,

            // Keyboard (Report ID 2)
            0x05, 0x07, 0x09, 0x06, 0xA1, 0x01,
            0x85, 0x02,
            0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7,
            0x15, 0x00, 0x25, 0x01,
            0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
            0x95, 0x06, 0x75, 0x08,
            0x15, 0x00, 0x26, 0xFF, 0x00,
            0x05, 0x07, 0x19, 0x00, 0x2A, 0xFF, 0x00,
            0x81, 0x00,
            0xC0,
        )
    }

    private val _connectionState = MutableStateFlow(ConnectionState.Idle)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var gattServer: BluetoothGattServer? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var connectedDevice: BluetoothDevice? = null
    private var mouseNotifyEnabled = false
    private var keyboardNotifyEnabled = false
    private var adCallback: AdvertiseCallback? = null
    private var originalBtName: String? = null

    private var dxAccum = 0f
    private var dyAccum = 0f

    @SuppressLint("MissingPermission")
    override suspend fun connect(host: String, port: Int): Result<Unit> {
        logD("connect: starting BLE HID advertising")
        disconnect()

        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: return Result.failure(Exception("Bluetooth not available"))
            val adapter = manager.adapter
            if (adapter == null || !adapter.isEnabled) {
                return Result.failure(Exception("Bluetooth not enabled"))
            }

            _connectionState.value = ConnectionState.Connecting

            setAdapterName(adapter, "Napper")

            gattServer = setupGattServer(manager)
            if (gattServer == null) {
                return Result.failure(Exception("Failed to create GATT server"))
            }

            val advResult = startAdvertising(adapter)
            if (!advResult) {
                teardownGattServer()
                return Result.failure(Exception("Failed to start advertising"))
            }

            _connectionState.value = ConnectionState.Scanning
            logD("BLE HID advertising, waiting for PC connection")
            Result.success(Unit)
        } catch (e: SecurityException) {
            logE("permission denied", e)
            teardownAll()
            _connectionState.value = ConnectionState.Error
            Result.failure(e)
        } catch (e: Exception) {
            logE("failed to start BLE HID", e)
            teardownAll()
            _connectionState.value = ConnectionState.Error
            Result.failure(e)
        }
    }

    override suspend fun send(message: String): Result<Unit> {
        return try {
            val dev = connectedDevice ?: return Result.failure(Exception("Not connected"))
            val server = gattServer ?: return Result.failure(Exception("GATT server not available"))

            val reports = buildHidReports(message)
            for ((i, report) in reports.withIndex()) {
                sendHidReport(dev, server, report)
                if (i < reports.size - 1) {
                    kotlinx.coroutines.delay(15)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            logW("send failed: ${e.message}")
            Result.failure(e)
        }
    }

    override fun disconnect() {
        logD("disconnect")
        teardownAll()
        _connectionState.value = ConnectionState.Disconnected
    }

    @SuppressLint("MissingPermission")
    private fun setupGattServer(manager: BluetoothManager): BluetoothGattServer? {
        val server = manager.openGattServer(context, gattServerCallback) ?: return null

        val hidService = BluetoothGattService(HID_SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

        val hidInfoChar = BluetoothGattCharacteristic(
            HID_INFORMATION_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply { value = byteArrayOf(0x11, 0x01, 0x00, 0x01) }
        hidService.addCharacteristic(hidInfoChar)

        val reportMapChar = BluetoothGattCharacteristic(
            REPORT_MAP_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply { value = HID_REPORT_DESCRIPTOR }
        hidService.addCharacteristic(reportMapChar)

        val mouseReportChar = BluetoothGattCharacteristic(
            REPORT_UUID,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply {
            addDescriptor(BluetoothGattDescriptor(
                REPORT_REFERENCE_UUID,
                BluetoothGattDescriptor.PERMISSION_READ,
            ).apply { value = byteArrayOf(0x01, 0x01) })
            addDescriptor(BluetoothGattDescriptor(
                CCCD_UUID,
                BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
            ).apply { value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE })
            value = byteArrayOf(0x01, 0x00, 0x00, 0x00, 0x00)
        }
        hidService.addCharacteristic(mouseReportChar)

        val keyboardReportChar = BluetoothGattCharacteristic(
            REPORT_UUID,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply {
            addDescriptor(BluetoothGattDescriptor(
                REPORT_REFERENCE_UUID,
                BluetoothGattDescriptor.PERMISSION_READ,
            ).apply { value = byteArrayOf(0x02, 0x01) })
            addDescriptor(BluetoothGattDescriptor(
                CCCD_UUID,
                BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
            ).apply { value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE })
            value = byteArrayOf(0x02, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        }
        hidService.addCharacteristic(keyboardReportChar)

        val controlPointChar = BluetoothGattCharacteristic(
            HID_CONTROL_POINT_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )
        hidService.addCharacteristic(controlPointChar)

        val protocolModeChar = BluetoothGattCharacteristic(
            PROTOCOL_MODE_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE,
        ).apply { value = byteArrayOf(0x01) }
        hidService.addCharacteristic(protocolModeChar)

        server.addService(hidService)
        return server
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertising(adapter: BluetoothAdapter): Boolean {
        val leAdvertiser = adapter.bluetoothLeAdvertiser ?: return false
        advertiser = leAdvertiser

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(HID_SERVICE_UUID))
            .build()

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                logD("advertising started successfully")
            }

            override fun onStartFailure(errorCode: Int) {
                logW("advertising failed: errorCode=$errorCode")
                _connectionState.value = ConnectionState.Error
            }
        }
        adCallback = callback
        leAdvertiser.startAdvertising(settings, data, callback)
        return true
    }

    private val gattServerCallback = object : BluetoothGattServerCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            logD("GATT onConnectionStateChange: dev=${device.address} status=$status newState=$newState")
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    mouseNotifyEnabled = false
                    keyboardNotifyEnabled = false
                    dxAccum = 0f
                    dyAccum = 0f
                    _connectionState.value = ConnectionState.Connected
                    logD("PC connected: ${device.name ?: device.address}")
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (device == connectedDevice) {
                        connectedDevice = null
                        mouseNotifyEnabled = false
                        keyboardNotifyEnabled = false
                        _connectionState.value = ConnectionState.Disconnected
                        logD("PC disconnected")
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic,
        ) {
            val uuid = characteristic.uuid
            val valStr = characteristic.value?.let { bytesToHex(it) } ?: "null"
            logD("GATT onCharRead: uuid=$uuid offset=$offset valueLen=${characteristic.value?.size} val=$valStr")
            val responseValue = when (uuid) {
                REPORT_MAP_UUID -> characteristic.value
                REPORT_UUID -> {
                    val reportId = characteristic.getDescriptor(REPORT_REFERENCE_UUID)?.value?.get(0)
                    when (reportId) {
                        0x01.toByte() -> byteArrayOf(0x01, 0x00, 0x00, 0x00, 0x00)
                        0x02.toByte() -> byteArrayOf(0x02, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
                        else -> characteristic.value
                    }
                }
                else -> characteristic.value
            }
            gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, responseValue)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            descriptor: BluetoothGattDescriptor,
        ) {
            val uuid = descriptor.uuid
            val valStr = descriptor.value?.let { bytesToHex(it) } ?: "null"
            logD("GATT onDescRead: uuid=$uuid offset=$offset val=$valStr")
            gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, descriptor.value)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?,
        ) {
            logD("GATT onDescWrite: uuid=${descriptor.uuid} offset=$offset val=${value?.let { bytesToHex(it) }} prepared=$preparedWrite respond=$responseNeeded")
            if (value != null && descriptor.uuid == CCCD_UUID) {
                val enabled = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                val parentChar = descriptor.characteristic
                if (parentChar?.uuid == REPORT_UUID) {
                    val refDesc = parentChar.getDescriptor(REPORT_REFERENCE_UUID)
                    val reportId = refDesc?.value?.get(0) ?: 0
                    when (reportId) {
                        0x01.toByte() -> mouseNotifyEnabled = enabled
                        0x02.toByte() -> keyboardNotifyEnabled = enabled
                    }
                    logD("notification ${if (enabled) "enabled" else "disabled"} for report ID ${reportId.toInt() and 0xFF}")
                }
            }
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?,
        ) {
            logD("GATT onCharWrite: uuid=${characteristic.uuid} offset=$offset val=${value?.let { bytesToHex(it) }} prepared=$preparedWrite respond=$responseNeeded")
            if (value != null) {
                when (characteristic.uuid) {
                    HID_CONTROL_POINT_UUID -> logD("HID control point: ${value.firstOrNull()}")
                    PROTOCOL_MODE_UUID -> logD("protocol mode: ${value.firstOrNull()}")
                }
            }
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                logW("notification send failed: status=$status")
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
            logD("GATT onMtuChanged: dev=${device.address} mtu=$mtu")
        }

        @SuppressLint("MissingPermission")
        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            logD("GATT onServiceAdded: uuid=${service.uuid} status=$status")
        }

        @SuppressLint("MissingPermission")
        override fun onExecuteWrite(device: BluetoothDevice, requestId: Int, execute: Boolean) {
            logD("GATT onExecuteWrite: dev=${device.address} execute=$execute")
            gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendHidReport(
        device: BluetoothDevice,
        server: BluetoothGattServer,
        report: HidReport,
    ) {
        when (report) {
            is HidReport.Mouse -> {
                if (!mouseNotifyEnabled) return
                val char = findCharacteristic(0x01) ?: return
                char.value = report.toBytes()
                server.notifyCharacteristicChanged(device, char, false)
            }
            is HidReport.Keyboard -> {
                if (!keyboardNotifyEnabled) return
                val char = findCharacteristic(0x02) ?: return
                char.value = report.toBytes()
                server.notifyCharacteristicChanged(device, char, false)
            }
        }
    }

    private fun findCharacteristic(reportId: Byte): BluetoothGattCharacteristic? {
        val service = gattServer?.getService(HID_SERVICE_UUID) ?: return null
        for (char in service.characteristics) {
            if (char.uuid == REPORT_UUID) {
                val ref = char.getDescriptor(REPORT_REFERENCE_UUID)
                if (ref?.value?.get(0) == reportId) {
                    return char
                }
            }
        }
        return null
    }

    private fun sendKeyPress(device: BluetoothDevice, server: BluetoothGattServer, key: String) {
        val usage = stringToHidUsage(key)
        val report = HidReport.Keyboard(modifiers = 0, keycodes = byteArrayOf(usage))
        sendHidReport(device, server, report)
    }

    private fun sendKeyRelease(device: BluetoothDevice, server: BluetoothGattServer) {
        val report = HidReport.Keyboard(modifiers = 0, keycodes = byteArrayOf(0, 0, 0, 0, 0, 0))
        sendHidReport(device, server, report)
    }

    private fun sendMouseClick(
        device: BluetoothDevice,
        server: BluetoothGattServer,
        button: Int,
        down: Boolean,
    ) {
        val buttons = if (down) button else 0
        val report = HidReport.Mouse(buttons = buttons, dx = 0, dy = 0, wheel = 0)
        sendHidReport(device, server, report)
    }

    private fun buildHidReports(json: String): List<HidReport> {
        return try {
            when {
                json.contains("\"type\":\"mouse_move\"") -> {
                    val dx = extractFloat(json, "dx")
                    val dy = extractFloat(json, "dy")
                    dxAccum += dx
                    dyAccum += dy
                    val intDx = dxAccum.toInt()
                    val intDy = dyAccum.toInt()
                    if (intDx != 0) dxAccum -= intDx
                    if (intDy != 0) dyAccum -= intDy
                    if (intDx == 0 && intDy == 0) return emptyList()
                    listOf(HidReport.Mouse(
                        buttons = 0,
                        dx = clamp(intDx),
                        dy = clamp(intDy),
                        wheel = 0,
                    ))
                }
                json.contains("\"type\":\"mouse_click\"") -> {
                    val button = when {
                        json.contains("\"button\":\"right\"") -> 2
                        json.contains("\"button\":\"middle\"") -> 4
                        else -> 1
                    }
                    if (json.contains("\"action\":\"click\"")) {
                        listOf(
                            HidReport.Mouse(buttons = button, dx = 0, dy = 0, wheel = 0),
                            HidReport.Mouse(buttons = 0, dx = 0, dy = 0, wheel = 0),
                        )
                    } else {
                        val down = json.contains("\"action\":\"down\"")
                        listOf(HidReport.Mouse(
                            buttons = if (down) button else 0,
                            dx = 0, dy = 0, wheel = 0,
                        ))
                    }
                }
                json.contains("\"type\":\"mouse_scroll\"") -> {
                    val delta = extractInt(json, "delta")
                    listOf(HidReport.Mouse(
                        buttons = 0, dx = 0, dy = 0, wheel = clamp(delta),
                    ))
                }
                json.contains("\"type\":\"key_press\"") -> {
                    val key = extractString(json, "key")
                    val modifiers = extractModifiers(json)
                    val usage = stringToHidUsage(key)
                    listOf(HidReport.Keyboard(
                        modifiers = modifiers,
                        keycodes = byteArrayOf(usage, 0, 0, 0, 0, 0),
                    ))
                }
                json.contains("\"type\":\"key_release\"") -> {
                    listOf(HidReport.Keyboard(
                        modifiers = 0, keycodes = byteArrayOf(0, 0, 0, 0, 0, 0),
                    ))
                }
                json.contains("\"type\":\"key_hold\"") -> {
                    val key = extractString(json, "key")
                    val modifiers = extractModifiers(json)
                    val usage = stringToHidUsage(key)
                    listOf(HidReport.Keyboard(
                        modifiers = modifiers,
                        keycodes = byteArrayOf(usage, 0, 0, 0, 0, 0),
                    ))
                }
                json.contains("\"type\":\"media\"") -> {
                    val action = extractString(json, "action")
                    val usage = when (action) {
                        "play_pause" -> 0xCD.toByte()
                        "next" -> 0xB5.toByte()
                        "prev" -> 0xB6.toByte()
                        "vol_up" -> 0x80.toByte()
                        "vol_down" -> 0x81.toByte()
                        "mute" -> 0x7F.toByte()
                        else -> 0
                    }
                    listOf(HidReport.Keyboard(
                        modifiers = 0, keycodes = byteArrayOf(usage, 0, 0, 0, 0, 0),
                    ))
                }
                else -> emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun clamp(value: Int): Int {
        return when {
            value < -127 -> -127
            value > 127 -> 127
            else -> value
        }
    }

    private fun extractInt(json: String, key: String): Int {
        val regex = "\"$key\":(-?\\d+)".toRegex()
        return regex.find(json)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private fun extractFloat(json: String, key: String): Float {
        val regex = "\"$key\":(-?[\\d.]+)".toRegex()
        return regex.find(json)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
    }

    private fun extractString(json: String, key: String): String {
        val regex = "\"$key\":\"([^\"]+)\"".toRegex()
        return regex.find(json)?.groupValues?.get(1) ?: ""
    }

    private fun extractModifiers(json: String): Int {
        var mods = 0
        val regex = "\"modifiers\":\\[([^\\]]+)\\]".toRegex()
        val match = regex.find(json)?.groupValues?.get(1) ?: return 0
        val parts = match.split(",").map { it.trim().removeSurrounding("\"") }
        for (part in parts) {
            mods = mods or (modifierToBit(part))
        }
        return mods
    }

    private fun stringToHidUsage(key: String): Byte {
        return when (key) {
            "a", "A" -> 0x04; "b", "B" -> 0x05; "c", "C" -> 0x06
            "d", "D" -> 0x07; "e", "E" -> 0x08; "f", "F" -> 0x09
            "g", "G" -> 0x0A; "h", "H" -> 0x0B; "i", "I" -> 0x0C
            "j", "J" -> 0x0D; "k", "K" -> 0x0E; "l", "L" -> 0x0F
            "m", "M" -> 0x10; "n", "N" -> 0x11; "o", "O" -> 0x12
            "p", "P" -> 0x13; "q", "Q" -> 0x14; "r", "R" -> 0x15
            "s", "S" -> 0x16; "t", "T" -> 0x17; "u", "U" -> 0x18
            "v", "V" -> 0x19; "w", "W" -> 0x1A; "x", "X" -> 0x1B
            "y", "Y" -> 0x1C; "z", "Z" -> 0x1D
            "1" -> 0x1E; "2" -> 0x1F; "3" -> 0x20; "4" -> 0x21
            "5" -> 0x22; "6" -> 0x23; "7" -> 0x24; "8" -> 0x25
            "9" -> 0x26; "0" -> 0x27
            "Enter" -> 0x28; "Escape" -> 0x29; "Backspace" -> 0x2A
            "Tab" -> 0x2B; "Space" -> 0x2C
            "-", "Minus" -> 0x2D; "=", "Equals" -> 0x2E
            "[" -> 0x2F; "]" -> 0x30; "\\" -> 0x31
            ";" -> 0x33; "'" -> 0x34; "`" -> 0x35
            "," -> 0x36; "." -> 0x37; "/" -> 0x38
            "CapsLock" -> 0x39
            "F1" -> 0x3A; "F2" -> 0x3B; "F3" -> 0x3C; "F4" -> 0x3D
            "F5" -> 0x3E; "F6" -> 0x3F; "F7" -> 0x40; "F8" -> 0x41
            "F9" -> 0x42; "F10" -> 0x43; "F11" -> 0x44; "F12" -> 0x45
            "PrintScreen" -> 0x46; "ScrollLock" -> 0x47; "Pause" -> 0x48
            "Insert" -> 0x49; "Home" -> 0x4A; "PageUp" -> 0x4B
            "Delete" -> 0x4C; "End" -> 0x4D; "PageDown" -> 0x4E
            "ArrowRight" -> 0x4F; "ArrowLeft" -> 0x50
            "ArrowDown" -> 0x51; "ArrowUp" -> 0x52
            "NumLock" -> 0x53
            "F13" -> 0x68; "F14" -> 0x69; "F15" -> 0x6A
            "F16" -> 0x6B; "F17" -> 0x6C; "F18" -> 0x6D
            "F19" -> 0x6E; "F20" -> 0x6F; "F21" -> 0x70
            "F22" -> 0x71; "F23" -> 0x72; "F24" -> 0x73
            else -> 0x00
        }
    }

    private fun modifierToBit(mod: String): Int {
        return when (mod) {
            "Ctrl", "ControlLeft", "ControlRight" -> 1
            "Shift", "ShiftLeft", "ShiftRight" -> 2
            "Alt", "AltLeft", "AltRight" -> 4
            "Meta", "MetaLeft", "MetaRight" -> 8
            else -> 0
        }
    }

    private fun setAdapterName(adapter: BluetoothAdapter, name: String) {
        try {
            if (adapter.name != name) {
                originalBtName = adapter.name
                adapter.setName(name)
                logD("bluetooth name set to '$name' (was '$originalBtName')")
            }
        } catch (e: SecurityException) {
            logW("cannot set bluetooth name: ${e.message}")
        }
    }

    private fun restoreAdapterName() {
        originalBtName?.let { name ->
            try {
                BluetoothAdapter.getDefaultAdapter()?.setName(name)
                logD("bluetooth name restored to '$name'")
            } catch (e: SecurityException) {
                logW("cannot restore bluetooth name: ${e.message}")
            }
            originalBtName = null
        }
    }

    private fun teardownAll() {
        restoreAdapterName()
        stopAdvertising()
        teardownGattServer()
        connectedDevice = null
        mouseNotifyEnabled = false
        keyboardNotifyEnabled = false
        dxAccum = 0f
        dyAccum = 0f
    }

    @SuppressLint("MissingPermission")
    private fun stopAdvertising() {
        adCallback?.let { advertiser?.stopAdvertising(it) }
        adCallback = null
        advertiser = null
    }

    @SuppressLint("MissingPermission")
    private fun teardownGattServer() {
        connectedDevice?.let { gattServer?.cancelConnection(it) }
        gattServer?.close()
        gattServer = null
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (_: RuntimeException) {}
    }

    private fun logE(msg: String, e: Exception? = null) {
        try { Log.e(TAG, msg, e) } catch (_: RuntimeException) {}
    }

    private sealed interface HidReport {
        data class Mouse(
            val buttons: Int,
            val dx: Int,
            val dy: Int,
            val wheel: Int,
        ) : HidReport {
            fun toBytes(): ByteArray = byteArrayOf(0x01, buttons.toByte(), dx.toByte(), dy.toByte(), wheel.toByte())
        }

        data class Keyboard(
            val modifiers: Int,
            val keycodes: ByteArray,
        ) : HidReport {
            fun toBytes(): ByteArray {
                val kc = if (keycodes.size >= 6) keycodes.copyOf(6) else keycodes + ByteArray(6 - keycodes.size)
                return byteArrayOf(0x02, modifiers.toByte(), 0) + kc
            }

            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (other !is Keyboard) return false
                return modifiers == other.modifiers && keycodes.contentEquals(other.keycodes)
            }

            override fun hashCode(): Int {
                var result = modifiers
                result = 31 * result + keycodes.contentHashCode()
                return result
            }
        }
    }
}
