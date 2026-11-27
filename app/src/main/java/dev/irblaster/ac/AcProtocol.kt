package dev.irblaster.ac

import dev.irblaster.ir.IrSignal
import dev.irblaster.ir.PulseBuilder

/** One AC IR "language". Each implementation is a port of an IRremoteESP8266 class. */
interface AcProtocol {
    /** Stable id, persisted in profiles. Never rename. */
    val id: String
    val displayName: String
    val minTemp: Int
    val maxTemp: Int
    val modes: Set<AcMode>
    val fanSpeeds: List<FanSpeed>
    val features: Set<Feature>

    /** Full protocol state bytes (0..255) for [state], checksums included. */
    fun encodeState(state: AcState): IntArray

    /** Recompute checksum bytes in place. */
    fun fixChecksum(raw: IntArray)

    /** Pulse train for an already-encoded state. */
    fun pulses(raw: IntArray): PulseBuilder

    fun encode(state: AcState): IrSignal = pulses(encodeState(state)).build()
}

/** Shared helpers for the classic 0x11 0xDA 0x27 family. */
internal object DaikinCommon {
    fun mode(m: AcMode): Int = when (m) {
        AcMode.AUTO -> 0b000; AcMode.DRY -> 0b010; AcMode.COOL -> 0b011
        AcMode.HEAT -> 0b100; AcMode.FAN -> 0b110
    }

    /** IRDaikinESP::setFan: steps 1..5 encode as 2+n, auto 0xA, quiet 0xB. */
    fun fan(f: FanSpeed): Int = when (f) {
        FanSpeed.AUTO -> 0xA; FanSpeed.QUIET -> 0xB
        FanSpeed.LOW -> 3; FanSpeed.MED_LOW -> 4; FanSpeed.MED -> 5
        FanSpeed.MED_HIGH -> 6; FanSpeed.HIGH -> 7
    }

    val ALL_MODES = AcMode.entries.toSet()
    val ALL_FANS = FanSpeed.entries.toList()

    fun clamp(t: Int, lo: Int, hi: Int) = t.coerceIn(lo, hi)
}
