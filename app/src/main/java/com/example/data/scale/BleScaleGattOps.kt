package com.example.data.scale

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal sealed class BleGattOp {
    data class EnableNotify(
        val descriptor: BluetoothGattDescriptor,
        val characteristic: BluetoothGattCharacteristic
    ) : BleGattOp()

    data class WriteCharacteristic(
        val characteristic: BluetoothGattCharacteristic,
        val payload: ByteArray
    ) : BleGattOp()
}

internal class BleScaleGattQueue(
    private val scope: CoroutineScope
) {
    private var opWorkerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var opChannel: Channel<BleGattOp>? = null
    private var pendingAck: CompletableDeferred<Unit>? = null

    fun start(
        gatt: BluetoothGatt,
        notifyChar: BluetoothGattCharacteristic,
        writeChar: BluetoothGattCharacteristic?,
        adapter: ScaleProtocolAdapter
    ) {
        stop()
        val queue = Channel<BleGattOp>(Channel.UNLIMITED)
        opChannel = queue
        opWorkerJob = scope.launch {
            for (op in queue) {
                executeOp(gatt, op)
            }
        }

        val cccd = notifyChar.getDescriptor(ScaleUuids.CCCD_DESCRIPTOR)
        if (cccd != null) {
            queue.trySend(BleGattOp.EnableNotify(cccd, notifyChar))
        } else {
            try {
                @SuppressLint("MissingPermission")
                val ignored = gatt.setCharacteristicNotification(notifyChar, true)
            } catch (_: Throwable) {
            }
        }

        if (writeChar != null) {
            adapter.initialCommands().forEach { cmd ->
                queue.trySend(BleGattOp.WriteCharacteristic(writeChar, cmd))
            }
            val hbInterval = adapter.heartbeatIntervalMs
            val hbCmd = adapter.heartbeatCommand()
            if (hbInterval > 0L && hbCmd != null) {
                heartbeatJob = scope.launch {
                    while (isActive) {
                        delay(hbInterval)
                        opChannel?.trySend(BleGattOp.WriteCharacteristic(writeChar, hbCmd))
                    }
                }
            }
        }
    }

    fun enqueueWrite(characteristic: BluetoothGattCharacteristic, payload: ByteArray) {
        opChannel?.trySend(BleGattOp.WriteCharacteristic(characteristic, payload))
    }

    fun onAck() {
        pendingAck?.complete(Unit)
    }

    fun stop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        opWorkerJob?.cancel()
        opWorkerJob = null
        opChannel?.close()
        opChannel = null
        pendingAck?.cancel()
        pendingAck = null
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun executeOp(gatt: BluetoothGatt, op: BleGattOp) {
        val ack = CompletableDeferred<Unit>()
        pendingAck = ack
        val dispatched = try {
            when (op) {
                is BleGattOp.EnableNotify -> {
                    gatt.setCharacteristicNotification(op.characteristic, true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(op.descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == 0
                    } else {
                        op.descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        gatt.writeDescriptor(op.descriptor)
                    }
                }
                is BleGattOp.WriteCharacteristic -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val writeType = if ((op.characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        } else {
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        }
                        gatt.writeCharacteristic(op.characteristic, op.payload, writeType) == 0
                    } else {
                        op.characteristic.value = op.payload
                        gatt.writeCharacteristic(op.characteristic)
                    }
                }
            }
        } catch (_: Throwable) {
            false
        }
        if (dispatched) {
            withTimeoutOrNull(1_500L) { ack.await() }
        }
        if (pendingAck === ack) pendingAck = null
    }
}
