package com.paincave.app.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED
}

data class ScannedBleDevice(
    val name: String,
    val address: String,
    val rssi: Int
)

data class BleUiState(
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val currentBpm: Int? = null,
    val scannedDevices: List<ScannedBleDevice> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Native Android BLE Heart Rate Monitor manager (GATT Service 0x180D / Char 0x2A37).
 */
class BleHeartRateManager(
    private val context: Context,
    private val onDeviceConnected: (address: String, name: String) -> Unit = { _, _ -> }
) {
    companion object {
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BleUiState())
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var scanStopJob: Job? = null
    private var activeScanCallback: ScanCallback? = null

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan(filterHrServiceOnly: Boolean = true) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _state.update { it.copy(errorMessage = "Activa el Bluetooth en tu teléfono para buscar el pulsómetro.") }
            return
        }
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner == null) {
            _state.update { it.copy(errorMessage = "Escáner BLE no disponible en este dispositivo.") }
            return
        }

        stopScan()
        _state.update {
            it.copy(
                connectionState = if (it.connectionState == BleConnectionState.CONNECTED) {
                    BleConnectionState.CONNECTED
                } else {
                    BleConnectionState.SCANNING
                },
                scannedDevices = emptyList(),
                errorMessage = null
            )
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val address = device.address ?: return
                val rawName = result.scanRecord?.deviceName ?: device.name
                val name = rawName?.trim()?.takeIf { it.isNotEmpty() } ?: "Sensor BLE (${address.takeLast(5)})"

                _state.update { cur ->
                    val updated = cur.scannedDevices
                        .filterNot { it.address == address }
                        .plus(ScannedBleDevice(name = name, address = address, rssi = result.rssi))
                        .sortedByDescending { it.rssi }
                    cur.copy(scannedDevices = updated)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _state.update {
                    it.copy(
                        connectionState = if (gatt != null) BleConnectionState.CONNECTED else BleConnectionState.DISCONNECTED,
                        errorMessage = "Error al escanear sensores BLE (código $errorCode)."
                    )
                }
            }
        }

        activeScanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val filters = if (filterHrServiceOnly) {
            listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE_UUID)).build())
        } else {
            emptyList()
        }

        try {
            scanner.startScan(filters, settings, callback)
        } catch (e: SecurityException) {
            _state.update {
                it.copy(
                    connectionState = BleConnectionState.DISCONNECTED,
                    errorMessage = "Permisos de Bluetooth requeridos para escanear."
                )
            }
            return
        }

        scanStopJob = scope.launch {
            delay(12_000L)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanStopJob?.cancel()
        scanStopJob = null
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        try {
            adapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Exception) {
        }
        _state.update { cur ->
            if (cur.connectionState == BleConnectionState.SCANNING) {
                cur.copy(connectionState = BleConnectionState.DISCONNECTED)
            } else {
                cur
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, fallbackName: String? = null) {
        stopScan()
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _state.update { it.copy(errorMessage = "Activa el Bluetooth para conectar el pulsómetro.") }
            return
        }

        disconnect()
        val device: BluetoothDevice = try {
            btAdapter.getRemoteDevice(address)
        } catch (_: Exception) {
            _state.update { it.copy(errorMessage = "Dirección BLE inválida.") }
            return
        }

        val label = fallbackName ?: device.name ?: "Pulsómetro BLE"
        _state.update {
            it.copy(
                connectionState = BleConnectionState.CONNECTING,
                connectedDeviceName = label,
                connectedDeviceAddress = address,
                errorMessage = null
            )
        }

        try {
            gatt = device.connectGatt(context, true, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _state.update {
                it.copy(
                    connectionState = BleConnectionState.DISCONNECTED,
                    errorMessage = "Permiso BLUETOOTH_CONNECT no concedido."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        _state.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                currentBpm = null
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                val devName = gatt.device?.name ?: _state.value.connectedDeviceName ?: "Pulsómetro BLE"
                val devAddr = gatt.device?.address ?: _state.value.connectedDeviceAddress.orEmpty()
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.CONNECTED,
                        connectedDeviceName = devName,
                        connectedDeviceAddress = devAddr,
                        errorMessage = null
                    )
                }
                if (devAddr.isNotEmpty()) {
                    onDeviceConnected(devAddr, devName)
                }
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        currentBpm = null
                    )
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val hrService = gatt.getService(HR_SERVICE_UUID)
            val hrChar = hrService?.getCharacteristic(HR_MEASUREMENT_UUID)
            if (hrChar == null) {
                _state.update {
                    it.copy(errorMessage = "El dispositivo conectado no expone servicio de Frecuencia Cardíaca (0x180D).")
                }
                return
            }

            gatt.setCharacteristicNotification(hrChar, true)
            val cccd = hrChar.getDescriptor(CCCD_UUID) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(cccd)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                parseHeartRate(value)?.let { bpm ->
                    _state.update { it.copy(currentBpm = bpm) }
                }
            }
        }

        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                val bytes = characteristic.value ?: return
                parseHeartRate(bytes)?.let { bpm ->
                    _state.update { it.copy(currentBpm = bpm) }
                }
            }
        }
    }

    private fun parseHeartRate(data: ByteArray): Int? {
        if (data.size < 2) return null
        val flags = data[0].toInt() and 0xFF
        val is16Bit = (flags and 0x01) != 0
        val bpm = if (is16Bit && data.size >= 3) {
            (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
        } else {
            data[1].toInt() and 0xFF
        }
        return bpm.takeIf { it in 30..240 }
    }
}
