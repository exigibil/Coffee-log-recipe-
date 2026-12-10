package com.example.data.scale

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
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class BleScaleClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onRememberScale: (address: String, name: String) -> Unit
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private var rememberedName: String? = null
    private var rememberedAddress: String? = null

    val _state = MutableStateFlow<ScaleConnectionState>(ScaleConnectionState.Disconnected())
    val state: StateFlow<ScaleConnectionState> = _state.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, DiscoveredScale>()
    private val gattQueue = BleScaleGattQueue(scope)
    private var activeGatt: BluetoothGatt? = null
    private var activeAdapter: ScaleProtocolAdapter? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var scanJob: Job? = null
    private var activeScanCallback: ScanCallback? = null

    fun setRememberedScale(address: String?, name: String?) {
        rememberedAddress = address?.takeIf { it.isNotBlank() }
        rememberedName = name?.takeIf { it.isNotBlank() }
        if (_state.value is ScaleConnectionState.Disconnected) {
            val prevErr = (_state.value as? ScaleConnectionState.Disconnected)?.errorMessage
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, prevErr)
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan(timeoutMs: Long = 12_000L) {
        if (!BleScalePermissions.hasBleHardware(context)) {
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                "Bluetooth Low Energy is unavailable on this device."
            )
            return
        }
        if (!BleScalePermissions.hasAllPermissions(context)) {
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                "Bluetooth permission is required to scan for scales."
            )
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                "Turn on Bluetooth to scan for coffee scales."
            )
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                "BLE scanner unavailable on this device."
            )
            return
        }

        stopScanInternal(keepState = false)
        discoveredMap.clear()
        _state.value = ScaleConnectionState.Scanning(
            devices = emptyList(),
            rememberedName = rememberedName,
            rememberedAddress = rememberedAddress
        )

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val address = device.address ?: return
                val rawName = try {
                    result.scanRecord?.deviceName ?: device.name
                } catch (_: SecurityException) {
                    null
                }?.trim().orEmpty()
                val uuids = result.scanRecord?.serviceUuids?.mapNotNull { it.uuid }.orEmpty()
                val protocolHint = ScaleProtocolRegistry.inferProtocolFromScan(rawName, uuids)
                if (rawName.isBlank() && protocolHint == null) return
                if (!ScaleProtocolRegistry.isLikelyCoffeeScaleScan(rawName, uuids) && rawName.isBlank()) return

                discoveredMap[address] = DiscoveredScale(
                    address = address,
                    name = rawName.ifBlank { protocolHint?.displayName ?: "BLE Scale" },
                    rssi = result.rssi,
                    protocolHint = protocolHint
                )
                val sorted = discoveredMap.values.sortedWith(
                    compareByDescending<DiscoveredScale> { it.protocolHint != null }.thenByDescending { it.rssi }
                )
                if (_state.value is ScaleConnectionState.Scanning) {
                    _state.value = ScaleConnectionState.Scanning(
                        devices = sorted,
                        rememberedName = rememberedName,
                        rememberedAddress = rememberedAddress
                    )
                }
            }

            override fun onScanFailed(errorCode: Int) {
                stopScanInternal(keepState = false)
                _state.value = ScaleConnectionState.Disconnected(
                    rememberedName,
                    rememberedAddress,
                    "BLE scan failed (code $errorCode)."
                )
            }
        }

        activeScanCallback = callback
        try {
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner.startScan(null, settings, callback)
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to start BLE scan", t)
            activeScanCallback = null
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                t.localizedMessage ?: "Unable to start BLE scan."
            )
            return
        }

        scanJob?.cancel()
        scanJob = scope.launch {
            delay(timeoutMs)
            if (_state.value is ScaleConnectionState.Scanning) {
                stopScanInternal(keepState = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        stopScanInternal(keepState = false)
        if (_state.value is ScaleConnectionState.Scanning) {
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal(keepState: Boolean) {
        scanJob?.cancel()
        scanJob = null
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Throwable) {
        }
        if (!keepState && _state.value is ScaleConnectionState.Scanning) {
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress)
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, deviceName: String) {
        if (!BleScalePermissions.hasAllPermissions(context)) {
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Bluetooth permission missing.")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Turn on Bluetooth first.")
            return
        }

        stopScanInternal(keepState = false)
        closeActiveGattOnly()
        val displayName = deviceName.ifBlank { "Coffee Scale" }
        _state.value = ScaleConnectionState.Connecting(displayName, address)

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: Throwable) {
            _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Invalid scale Bluetooth address.")
            return
        }

        val callback = createGattCallback(displayName, address)
        try {
            activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, false, callback)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "connectGatt failed", t)
            _state.value = ScaleConnectionState.Disconnected(
                rememberedName,
                rememberedAddress,
                t.localizedMessage ?: "Failed to connect to scale."
            )
        }
    }

    fun tare() {
        val adapter = activeAdapter ?: return
        val characteristic = writeChar ?: return
        val cmd = adapter.tareCommand() ?: return
        gattQueue.enqueueWrite(characteristic, cmd)
    }

    fun disconnect() {
        stopScanInternal(keepState = false)
        closeActiveGattOnly()
        _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress)
    }

    fun release() {
        disconnect()
    }

    @SuppressLint("MissingPermission")
    private fun closeActiveGattOnly() {
        gattQueue.stop()
        activeAdapter = null
        writeChar = null
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null) {
            try {
                gatt.disconnect()
                gatt.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun createGattCallback(displayName: String, address: String): BluetoothGattCallback {
        return object : BluetoothGattCallback() {
            @SuppressLint("MissingPermission")
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    try {
                        gatt.discoverServices()
                    } catch (t: Throwable) {
                        closeActiveGattOnly()
                        _state.value = ScaleConnectionState.Disconnected(
                            rememberedName,
                            rememberedAddress,
                            t.localizedMessage ?: "Service discovery failed."
                        )
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    closeActiveGattOnly()
                    val errorMsg = if (status != BluetoothGatt.GATT_SUCCESS) "Scale disconnected (BLE status $status)" else null
                    _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, errorMsg)
                }
            }

            @SuppressLint("MissingPermission")
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    closeActiveGattOnly()
                    _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Failed to read scale services.")
                    return
                }

                val discovered = gatt.services.map { svc ->
                    DiscoveredGattService(svc.uuid, svc.characteristics.map { it.uuid })
                }
                val resolvedName = try {
                    gatt.device?.name?.takeIf { it.isNotBlank() } ?: displayName
                } catch (_: SecurityException) {
                    displayName
                }
                val protocolAdapter = ScaleProtocolRegistry.matchFromDiscoveredServices(resolvedName, discovered)
                if (protocolAdapter == null) {
                    closeActiveGattOnly()
                    _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Unsupported scale profile on $resolvedName.")
                    return
                }

                val service = gatt.getService(protocolAdapter.serviceUuid)
                val notifyChar = service?.getCharacteristic(protocolAdapter.notifyCharacteristicUuid)
                if (notifyChar == null) {
                    closeActiveGattOnly()
                    _state.value = ScaleConnectionState.Disconnected(rememberedName, rememberedAddress, "Weight stream characteristic not found.")
                    return
                }

                activeAdapter = protocolAdapter
                writeChar = protocolAdapter.writeCharacteristicUuid?.let { service.getCharacteristic(it) }
                rememberedAddress = address
                rememberedName = resolvedName
                onRememberScale(address, resolvedName)

                _state.value = ScaleConnectionState.Connected(
                    deviceName = resolvedName,
                    address = address,
                    protocol = protocolAdapter.protocol,
                    telemetry = ScaleTelemetry(weightGrams = 0.0)
                )
                gattQueue.start(gatt, notifyChar, writeChar, protocolAdapter)
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                gattQueue.onAck()
            }

            override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                gattQueue.onAck()
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                handleIncomingBytes(characteristic, value)
            }

            @Suppress("DEPRECATION")
            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    characteristic.value?.let { handleIncomingBytes(characteristic, it) }
                }
            }
        }
    }

    private fun handleIncomingBytes(characteristic: BluetoothGattCharacteristic, bytes: ByteArray) {
        val adapter = activeAdapter ?: return
        if (characteristic.uuid != adapter.notifyCharacteristicUuid) return
        val telemetry = adapter.parseNotification(bytes) ?: return
        _state.update { cur ->
            if (cur is ScaleConnectionState.Connected) {
                cur.copy(telemetry = telemetry.copy(batteryPercent = telemetry.batteryPercent ?: cur.telemetry.batteryPercent))
            } else cur
        }
    }

    companion object {
        private const val TAG = "BleScaleClient"
    }
}
