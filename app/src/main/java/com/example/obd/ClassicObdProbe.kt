package com.example.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class ObdSnapshot(val readings: Map<ObdMetric, Double>, val advertised: Set<Int>)

internal enum class ProbeStage(val failureMessage: String) {
    PAIRING("The selected reader is not paired or does not advertise Bluetooth Classic."),
    CONNECTION("Could not establish secure Classic serial connection. Check pairing and reader profile."),
    SETUP("Bluetooth connected, but ELM adapter setup was not confirmed."),
    SUPPORTED_PIDS("ELM setup succeeded; the vehicle did not return supported-PID data."),
    MEASUREMENTS("Connection was lost or invalid while reading advertised PIDs.")
}

internal class ProbeFailure(val stage: ProbeStage) : IOException(stage.failureMessage)

/**
 * One bounded, read-only experiment against a user-selected paired Classic SPP reader.
 * There is no automatic reconnect, background polling or persistence. Cancellation
 * closes the socket; Android specifies that close aborts ongoing socket operations.
 */
internal object ClassicObdProbe {
    private val spp = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission") // Caller requests CONNECT and selects an already bonded device.
    suspend fun read(device: BluetoothDevice): ObdSnapshot = withTimeout(30_000L) {
        suspendCancellableCoroutine { continuation ->
            val socketRef = AtomicReference<BluetoothSocket?>()
            continuation.invokeOnCancellation {
                runCatching { socketRef.getAndSet(null)?.close() }
            }
            thread(name = "LumaNAV-obd-probe", isDaemon = true) {
                var socket: BluetoothSocket? = null
                var stage = ProbeStage.PAIRING
                try {
                    if (!continuation.isActive) return@thread
                    check(device.bondState == BluetoothDevice.BOND_BONDED) { "Reader must be paired first" }
                    check(device.type == BluetoothDevice.DEVICE_TYPE_CLASSIC ||
                        device.type == BluetoothDevice.DEVICE_TYPE_DUAL) { "Reader does not advertise Bluetooth Classic" }
                    stage = ProbeStage.CONNECTION
                    val connected = device.createRfcommSocketToServiceRecord(spp)
                    socket = connected
                    socketRef.set(connected)
                    if (!continuation.isActive) return@thread
                    connected.connect()
                    val input = connected.inputStream
                    val output = connected.outputStream
                    fun exchange(command: String): String {
                        check(ObdReadOnlyProtocol.allowed(command)) { "Command outside read-only allowlist" }
                        if (!continuation.isActive) throw IOException("Connection cancelled")
                        output.write((command + "\r").toByteArray(Charsets.US_ASCII))
                        output.flush()
                        val response = StringBuilder()
                        // Bound the reply even if the adapter is malformed or never sends '>'.
                        repeat(4096) {
                            val value = input.read()
                            if (value < 0) throw IOException("Reader disconnected")
                            if (value == '>'.code) return response.toString()
                            response.append(value.toChar())
                        }
                        throw IOException("Reader response too large")
                    }
                    stage = ProbeStage.SETUP
                    for (command in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")) {
                        if (!ObdReadOnlyProtocol.setupAccepted(exchange(command)))
                            throw IOException("Adapter did not confirm ELM setup")
                    }
                    stage = ProbeStage.SUPPORTED_PIDS
                    val supported = ObdReadOnlyProtocol.supported(exchange("0100"), 0x00)?.toMutableSet()
                        ?: throw IOException("No supported-PID response from vehicle")
                    if (0x20 in supported) ObdReadOnlyProtocol.supported(exchange("0120"), 0x20)?.let(supported::addAll)
                    if (0x40 in supported) ObdReadOnlyProtocol.supported(exchange("0140"), 0x40)?.let(supported::addAll)
                    stage = ProbeStage.MEASUREMENTS
                    val readings = buildMap {
                        for (metric in ObdMetric.entries) if (metric.pid in supported) {
                            ObdReadOnlyProtocol.measurement(exchange(ObdReadOnlyProtocol.command(metric.pid)), metric)?.let {
                                put(metric, it)
                            }
                        }
                    }
                    // Release the radio before publishing a completed snapshot.
                    runCatching { connected.close() }
                    socketRef.compareAndSet(connected, null)
                    continuation.resume(ObdSnapshot(readings, supported.toSet()))
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(
                        if (error is SecurityException) error else ProbeFailure(stage))
                } finally {
                    socketRef.compareAndSet(socket, null)
                    runCatching { socket?.close() }
                }
            }
        }
    }
}
