package com.example.obd

import java.util.Locale

/** Standard SAE Mode 01 current data only. No DTC clearing, coding or actuator commands. */
internal enum class ObdMetric(val pid: Int, val label: String, val unit: String, val bytes: Int) {
    RPM(0x0C, "Engine RPM", "rpm", 2),
    SPEED(0x0D, "ECU speed", "km/h", 1),
    COOLANT(0x05, "Coolant temperature", "°C", 1),
    LOAD(0x04, "Calculated engine load", "%", 1),
    INTAKE(0x0F, "Intake air temperature", "°C", 1),
    THROTTLE(0x11, "Throttle position", "%", 1),
    FUEL_LEVEL(0x2F, "Fuel level", "%", 1),
    ECU_VOLTAGE(0x42, "Control module voltage", "V", 2);

    fun decode(bytes: List<Int>): Double? {
        if (bytes.size != this.bytes || bytes.any { it !in 0..255 }) return null
        val a = bytes[0].toDouble()
        return when (this) {
            RPM -> (a * 256 + bytes[1]) / 4
            SPEED -> a
            COOLANT, INTAKE -> a - 40
            LOAD, THROTTLE, FUEL_LEVEL -> a * 100 / 255
            ECU_VOLTAGE -> (a * 256 + bytes[1]) / 1000
        }
    }
}

/** Parses ELM replies with headers disabled. Rejects partial, unrelated and conflicting data. */
internal object ObdReadOnlyProtocol {
    private val hex = Regex("^[0-9A-F]+$")
    private val spaces = Regex("\\s+")
    private val searching = Regex("^SEARCHING\\.{0,3}\\s*")
    private val init = Regex("^BUS INIT:?\\s*\\.?\\s*OK\\s*")
    private val setup = setOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")
    private val pages = setOf(0x00, 0x20, 0x40)

    fun command(pid: Int): String = "01" + "%02X".format(Locale.ROOT, pid)

    fun allowed(value: String): Boolean = value in setup ||
        pages.any { value == command(it) } || ObdMetric.entries.any { value == command(it.pid) }

    private fun responseFrames(reply: String, pid: Int, count: Int): List<List<Int>> {
        val prefix = "41" + "%02X".format(Locale.ROOT, pid)
        return reply.split('\r', '\n', '>').mapNotNull { raw ->
            val line = raw.trim().uppercase(Locale.ROOT).replace(searching, "").replace(init, "").replace(spaces, "")
            if (line.length != 4 + count * 2 || !line.startsWith(prefix) || !hex.matches(line)) null
            else line.drop(4).chunked(2).map { it.toInt(16) }
        }
    }

    fun supported(reply: String, basePid: Int): Set<Int>? {
        if (basePid !in pages) return null
        val frames = responseFrames(reply, basePid, 4)
        if (frames.isEmpty()) return null
        // Different ECUs can advertise different PIDs. Union support; later
        // ambiguous numeric replies are rejected rather than picking an ECU.
        return buildSet {
            for (frame in frames) for (bit in 0 until 32) {
                if (frame[bit / 8] and (1 shl (7 - bit % 8)) != 0) add(basePid + bit + 1)
            }
        }
    }

    fun measurement(reply: String, metric: ObdMetric): Double? {
        val results = responseFrames(reply, metric.pid, metric.bytes).distinct()
        return results.singleOrNull()?.let(metric::decode)
    }

    fun setupAccepted(reply: String): Boolean =
        reply.split('\r', '\n', '>').any { it.trim().equals("OK", ignoreCase = true) }
}
