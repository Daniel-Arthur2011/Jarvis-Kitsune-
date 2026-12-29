package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque
import java.util.UUID

private const val TAG = "BleDeviceManager"

private val UUID_SERVICE_GENERIC_ACCESS = UUID.fromString("00001800-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_GENERIC_ATTR = UUID.fromString("00001801-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_IMMEDIATE_ALERT = UUID.fromString("00001802-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_LINK_LOSS = UUID.fromString("00001803-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_CURRENT_TIME = UUID.fromString("00001805-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_DEVICE_INFO = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_HEART_RATE = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_BATTERY = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_ALERT_NOTIF = UUID.fromString("00001811-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_HEALTH_THERM = UUID.fromString("00001809-0000-1000-8000-00805f9b34fb")
private val UUID_SERVICE_NORDIC_UART = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")

private val UUID_CHAR_ALERT_LEVEL = UUID.fromString("00002a06-0000-1000-8000-00805f9b34fb")
private val UUID_CHAR_BATTERY_LEVEL = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
private val UUID_CHAR_MODEL_NUMBER = UUID.fromString("00002a24-0000-1000-8000-00805f9b34fb")
private val UUID_CHAR_FIRMWARE_REV = UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")
private val UUID_CHAR_HARDWARE_REV = UUID.fromString("00002a27-0000-1000-8000-00805f9b34fb")
private val UUID_CHAR_MANUFACTURER = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isConnectable: Boolean,
    val advertisedServices: List<String>
)

data class DiscoveredCharacteristic(
    val uuid: String,
    val label: String,
    val properties: List<String>
)

data class DiscoveredService(
    val uuid: String,
    val label: String,
    val characteristics: List<DiscoveredCharacteristic>
)

enum class GattConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCOVERING_SERVICES,
    READY
}

data class ConnectedDeviceProfile(
    val address: String,
    val name: String,
    val manufacturer: String? = null,
    val modelNumber: String? = null,
    val hardwareRevision: String? = null,
    val firmwareRevision: String? = null,
    val batteryPercent: Int? = null,
    val supportsImmediateAlert: Boolean = false,
    val supportsHeartRate: Boolean = false,
    val supportsNordicUart: Boolean = false,
    val services: List<DiscoveredService> = emptyList()
) {
    fun toSummaryText(): String = buildString {
        appendLine("Dispositivo BLE: $name ($address)")
        appendLine("Fabricante exposto: ${manufacturer ?: "Não exposto via BLE"}")
        appendLine("Modelo exposto: ${modelNumber ?: "Não exposto via BLE"}")
        appendLine("Revisão de hardware: ${hardwareRevision ?: "Não exposto via BLE"}")
        appendLine("Revisão de firmware: ${firmwareRevision ?: "Não exposto via BLE"}")
        appendLine("Bateria exposta: ${batteryPercent?.let { "$it%" } ?: "Não exposto via BLE"}")
        appendLine("Alerta Imediato (0x1802): ${if (supportsImmediateAlert) "Suportado" else "Não exposto"}")
        appendLine("Frequência Cardíaca (0x180D): ${if (supportsHeartRate) "Suportado" else "Não exposto"}")
        appendLine("Nordic UART (BLE serial aberto): ${if (supportsNordicUart) "Suportado" else "Não exposto"}")
        appendLine("Serviços GATT reais descobertos (${services.size}):")
        services.forEach { svc ->
            appendLine("- ${svc.label} [${svc.uuid}]")
            svc.characteristics.forEach { ch ->
                appendLine("  • ${ch.label} [${ch.uuid}] (${ch.properties.joinToString("/")})")
            }
        }
    }
}

data class BleUiState(
    val isBluetoothSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val discoveredDevices: List<ScannedBleDevice> = emptyList(),
    val connectionState: GattConnectionState = GattConnectionState.DISCONNECTED,
    val connectedProfile: ConnectedDeviceProfile? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class BleDeviceManager(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        BleUiState(
            isBluetoothSupported = bluetoothAdapter != null,
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true
        )
    )
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private val deviceCache = LinkedHashMap<String, ScannedBleDevice>()
    private val rawDeviceCache = LinkedHashMap<String, BluetoothDevice>()
    private var scanner: BluetoothLeScanner? = null
    private var activeGatt: BluetoothGatt? = null
    private var immediateAlertChar: BluetoothGattCharacteristic? = null
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var isReadingQueue = false

    fun refreshAdapterState() {
        val adapter = bluetoothAdapter
        _state.update {
            it.copy(
                isBluetoothSupported = adapter != null,
                isBluetoothEnabled = adapter?.isEnabled == true
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshAdapterState()
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.update { it.copy(errorMessage = "Este aparelho não possui hardware Bluetooth.") }
            return
        }
        if (!adapter.isEnabled) {
            _state.update { it.copy(errorMessage = "O Bluetooth está desligado. Ative-o para escanear dispositivos reais.") }
            return
        }

        val leScanner = adapter.bluetoothLeScanner
        if (leScanner == null) {
            _state.update { it.copy(errorMessage = "Scanner Bluetooth Low Energy indisponível neste aparelho.") }
            return
        }

        stopScan()
        deviceCache.clear()
        rawDeviceCache.clear()
        scanner = leScanner

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            leScanner.startScan(null, settings, scanCallback)
            _state.update {
                it.copy(
                    isScanning = true,
                    discoveredDevices = emptyList(),
                    errorMessage = null,
                    statusMessage = "Buscando dispositivos BLE reais próximos…"
                )
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing BLE scan permission", se)
            _state.update { it.copy(isScanning = false, errorMessage = "Permissão de varredura Bluetooth negada.") }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start BLE scan", e)
            _state.update {
                it.copy(
                    isScanning = false,
                    errorMessage = "Não foi possível iniciar o scanner BLE: ${e.localizedMessage ?: "erro"}"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        try {
            scanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping scan", e)
        }
        _state.update {
            if (it.isScanning) it.copy(isScanning = false, statusMessage = "Varredura encerrada.")
            else it
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val safeName = try {
                device.name?.takeIf { it.isNotBlank() }
            } catch (_: SecurityException) {
                null
            } ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: "Dispositivo BLE sem nome"

            val advertised = result.scanRecord?.serviceUuids
                ?.map { mapServiceName(it.uuid) }
                ?.distinct()
                .orEmpty()

            val connectable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                result.isConnectable
            } else {
                true
            }

            rawDeviceCache[address] = device
            deviceCache[address] = ScannedBleDevice(
                address = address,
                name = safeName,
                rssi = result.rssi,
                isConnectable = connectable,
                advertisedServices = advertised
            )

            val sorted = deviceCache.values.sortedWith(
                compareByDescending<ScannedBleDevice> { it.name != "Dispositivo BLE sem nome" }
                    .thenByDescending { it.rssi }
            )
            _state.update { it.copy(discoveredDevices = sorted) }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed with code $errorCode")
            _state.update {
                it.copy(
                    isScanning = false,
                    errorMessage = "Falha na varredura BLE (código $errorCode)."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        stopScan()
        disconnect()

        val device = rawDeviceCache[address]
        if (device == null) {
            _state.update { it.copy(errorMessage = "Dispositivo não está mais no cache de varredura. Escaneie novamente.") }
            return
        }

        val displayName = deviceCache[address]?.name ?: address
        _state.update {
            it.copy(
                connectionState = GattConnectionState.CONNECTING,
                connectedProfile = ConnectedDeviceProfile(address = address, name = displayName),
                errorMessage = null,
                statusMessage = "Conectando ao GATT de $displayName…"
            )
        }

        try {
            activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing BLUETOOTH_CONNECT permission", se)
            _state.update {
                it.copy(
                    connectionState = GattConnectionState.DISCONNECTED,
                    errorMessage = "Permissão de conexão Bluetooth negada."
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "connectGatt failed", e)
            _state.update {
                it.copy(
                    connectionState = GattConnectionState.DISCONNECTED,
                    errorMessage = "Erro ao conectar: ${e.localizedMessage ?: "falha GATT"}"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        readQueue.clear()
        isReadingQueue = false
        immediateAlertChar = null
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: SecurityException) {
        } catch (e: Exception) {
            Log.w(TAG, "Error closing GATT", e)
        } finally {
            activeGatt = null
        }
        _state.update {
            it.copy(
                connectionState = GattConnectionState.DISCONNECTED,
                connectedProfile = null,
                statusMessage = null
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun sendImmediateAlert(highAlert: Boolean = true): String? {
        val gatt = activeGatt ?: return "Nenhum dispositivo conectado."
        val alertChar = immediateAlertChar
            ?: return "Este dispositivo não expõe o serviço padrão Immediate Alert (0x1802)."

        val payload = byteArrayOf(if (highAlert) 0x02 else 0x01)
        return try {
            val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(
                    alertChar,
                    payload,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                ) == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                alertChar.value = payload
                alertChar.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(alertChar)
            }
            if (ok) {
                _state.update { it.copy(statusMessage = "Pulso real de alerta BLE (0x1802) enviado.") }
                null
            } else {
                "O dispositivo recusou a escrita no alerta imediato."
            }
        } catch (se: SecurityException) {
            "Permissão BLUETOOTH_CONNECT necessária."
        } catch (e: Exception) {
            "Falha ao enviar alerta BLE: ${e.localizedMessage ?: "erro"}"
        }
    }

    fun clearMessages() {
        _state.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w(TAG, "GATT disconnected with status=$status")
                _state.update {
                    it.copy(
                        connectionState = GattConnectionState.DISCONNECTED,
                        connectedProfile = null,
                        errorMessage = "Conexão GATT encerrada (status $status)."
                    )
                }
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _state.update {
                        it.copy(
                            connectionState = GattConnectionState.DISCOVERING_SERVICES,
                            statusMessage = "Conectado! Lendo serviços GATT reais…"
                        )
                    }
                    try {
                        gatt.discoverServices()
                    } catch (se: SecurityException) {
                        _state.update { it.copy(errorMessage = "Sem permissão para descobrir serviços.") }
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    _state.update {
                        it.copy(
                            connectionState = GattConnectionState.DISCONNECTED,
                            connectedProfile = null,
                            statusMessage = "Dispositivo desconectado."
                        )
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update {
                    it.copy(
                        connectionState = GattConnectionState.CONNECTED,
                        errorMessage = "Não foi possível ler serviços GATT (status $status)."
                    )
                }
                return
            }

            readQueue.clear()
            immediateAlertChar = null
            val servicesList = gatt.services.orEmpty()
            var hasHeartRate = false
            var hasNordicUart = false

            val mappedServices = servicesList.map { service: BluetoothGattService ->
                when (service.uuid) {
                    UUID_SERVICE_HEART_RATE -> hasHeartRate = true
                    UUID_SERVICE_NORDIC_UART -> hasNordicUart = true
                }
                val chars = service.characteristics.orEmpty().map { ch ->
                    if (service.uuid == UUID_SERVICE_IMMEDIATE_ALERT && ch.uuid == UUID_CHAR_ALERT_LEVEL) {
                        immediateAlertChar = ch
                    }
                    if (ch.uuid in READABLE_STANDARD_CHARS &&
                        (ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    ) {
                        readQueue.add(ch)
                    }
                    DiscoveredCharacteristic(
                        uuid = shortUuidOrFull(ch.uuid),
                        label = mapCharacteristicName(ch.uuid),
                        properties = decodeProperties(ch.properties)
                    )
                }
                DiscoveredService(
                    uuid = shortUuidOrFull(service.uuid),
                    label = mapServiceName(service.uuid),
                    characteristics = chars
                )
            }

            _state.update { current ->
                val base = current.connectedProfile ?: ConnectedDeviceProfile(
                    address = gatt.device.address,
                    name = gatt.device.address
                )
                current.copy(
                    connectionState = GattConnectionState.READY,
                    connectedProfile = base.copy(
                        supportsImmediateAlert = immediateAlertChar != null,
                        supportsHeartRate = hasHeartRate,
                        supportsNordicUart = hasNordicUart,
                        services = mappedServices
                    ),
                    statusMessage = "Leitura concluída: ${mappedServices.size} serviços GATT encontrados."
                )
            }

            drainReadQueue(gatt)
        }

        // API 33+ callback
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                applyCharacteristicValue(characteristic.uuid, value)
            }
            isReadingQueue = false
            drainReadQueue(gatt)
        }

        // Legacy API <= 32 callback
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    @Suppress("DEPRECATION")
                    val bytes = characteristic.value
                    if (bytes != null) {
                        applyCharacteristicValue(characteristic.uuid, bytes)
                    }
                }
                isReadingQueue = false
                drainReadQueue(gatt)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun drainReadQueue(gatt: BluetoothGatt) {
        if (isReadingQueue) return
        val next = readQueue.pollFirst() ?: return
        isReadingQueue = true
        try {
            val started = gatt.readCharacteristic(next)
            if (!started) {
                isReadingQueue = false
                drainReadQueue(gatt)
            }
        } catch (_: SecurityException) {
            isReadingQueue = false
        } catch (e: Exception) {
            Log.w(TAG, "readCharacteristic failed for ${next.uuid}", e)
            isReadingQueue = false
            drainReadQueue(gatt)
        }
    }

    private fun applyCharacteristicValue(uuid: UUID, bytes: ByteArray) {
        _state.update { current ->
            val profile = current.connectedProfile ?: return@update current
            val updated = when (uuid) {
                UUID_CHAR_MANUFACTURER -> profile.copy(manufacturer = bytes.toSafeString())
                UUID_CHAR_MODEL_NUMBER -> profile.copy(modelNumber = bytes.toSafeString())
                UUID_CHAR_HARDWARE_REV -> profile.copy(hardwareRevision = bytes.toSafeString())
                UUID_CHAR_FIRMWARE_REV -> profile.copy(firmwareRevision = bytes.toSafeString())
                UUID_CHAR_BATTERY_LEVEL -> profile.copy(
                    batteryPercent = bytes.firstOrNull()?.toInt()?.and(0xFF)?.coerceIn(0, 100)
                )
                else -> profile
            }
            current.copy(connectedProfile = updated)
        }
    }

    private fun ByteArray.toSafeString(): String =
        String(this, Charsets.UTF_8).trim().trim('\u0000')

    private fun decodeProperties(props: Int): List<String> = buildList {
        if (props and BluetoothGattCharacteristic.PROPERTY_READ != 0) add("READ")
        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add("WRITE")
        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) add("WRITE_NR")
        if (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add("NOTIFY")
        if (props and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add("INDICATE")
    }

    private fun shortUuidOrFull(uuid: UUID): String {
        val text = uuid.toString().lowercase()
        return if (text.startsWith("0000") && text.endsWith("-0000-1000-8000-00805f9b34fb")) {
            "0x${text.substring(4, 8).uppercase()}"
        } else {
            text.uppercase()
        }
    }

    private fun mapServiceName(uuid: UUID): String = when (uuid) {
        UUID_SERVICE_GENERIC_ACCESS -> "Generic Access"
        UUID_SERVICE_GENERIC_ATTR -> "Generic Attribute"
        UUID_SERVICE_IMMEDIATE_ALERT -> "Immediate Alert (Vibração/Alarme)"
        UUID_SERVICE_LINK_LOSS -> "Link Loss"
        UUID_SERVICE_CURRENT_TIME -> "Current Time"
        UUID_SERVICE_DEVICE_INFO -> "Device Information"
        UUID_SERVICE_HEART_RATE -> "Heart Rate"
        UUID_SERVICE_BATTERY -> "Battery Service"
        UUID_SERVICE_ALERT_NOTIF -> "Alert Notification"
        UUID_SERVICE_HEALTH_THERM -> "Health Thermometer"
        UUID_SERVICE_NORDIC_UART -> "Nordic UART (Serial BLE)"
        else -> "Serviço Proprietário / Vendor"
    }

    private fun mapCharacteristicName(uuid: UUID): String = when (uuid) {
        UUID_CHAR_ALERT_LEVEL -> "Alert Level"
        UUID_CHAR_BATTERY_LEVEL -> "Battery Level"
        UUID_CHAR_MODEL_NUMBER -> "Model Number"
        UUID_CHAR_FIRMWARE_REV -> "Firmware Revision"
        UUID_CHAR_HARDWARE_REV -> "Hardware Revision"
        UUID_CHAR_MANUFACTURER -> "Manufacturer Name"
        else -> "Característica ${shortUuidOrFull(uuid)}"
    }

    fun release() {
        stopScan()
        disconnect()
    }

    companion object {
        private val READABLE_STANDARD_CHARS = setOf(
            UUID_CHAR_MANUFACTURER,
            UUID_CHAR_MODEL_NUMBER,
            UUID_CHAR_HARDWARE_REV,
            UUID_CHAR_FIRMWARE_REV,
            UUID_CHAR_BATTERY_LEVEL
        )
    }
}
