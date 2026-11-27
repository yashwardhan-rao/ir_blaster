package dev.irblaster.ac

import dev.irblaster.ac.DaikinCommon.ALL_FANS
import dev.irblaster.ac.DaikinCommon.ALL_MODES
import dev.irblaster.ac.DaikinCommon.clamp
import dev.irblaster.ac.DaikinCommon.fan
import dev.irblaster.ac.DaikinCommon.mode
import dev.irblaster.ir.PulseBuilder

// Ports of IRremoteESP8266 src/ir_Daikin.{h,cpp} (LGPL-2.1). Byte/bit positions
// follow the library's union layouts.

private const val UNUSED_TIME = 0x600

/** DAIKIN (280-bit). Remotes ARC433**, ARC466A12/A33, ARC443A5; FTXM-M, M series. */
object Daikin280 : AcProtocol {
    override val id = "daikin280"
    override val displayName = "Daikin (ARC433/ARC466)"
    override val minTemp = 10
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V, Feature.SWING_H, Feature.POWERFUL, Feature.ECONO)

    private fun reset() = IntArray(35).also {
        it[0] = 0x11; it[1] = 0xDA; it[2] = 0x27; it[4] = 0xC5
        it[8] = 0x11; it[9] = 0xDA; it[10] = 0x27; it[12] = 0x42
        it[16] = 0x11; it[17] = 0xDA; it[18] = 0x27
        it[21] = 0x49; it[22] = 0x1E; it[24] = 0xB0
        it[27] = 0x06; it[28] = 0x60; it[31] = 0xC0
    }

    override fun encodeState(state: AcState): IntArray = reset().also { r ->
        r.setBit(21, 0, state.power)
        r.setBits(21, 4, 3, mode(state.mode))
        r[22] = clamp(state.tempC, minTemp, maxTemp) * 2
        r.setBits(24, 0, 4, if (state.swingV) 0xF else 0)
        r.setBits(24, 4, 4, fan(state.fan))
        r.setBits(25, 0, 4, if (state.swingH) 0xF else 0)
        r.setBit(29, 0, state.powerful)
        r.setBit(32, 2, state.econo)
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[7] = raw.sumBytes(0, 7)
        raw[15] = raw.sumBytes(8, 7)
        raw[34] = raw.sumBytes(16, 18)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        val bit = 428; val one = 1280; val zero = 428; val gap = 29000
        generic(0, 0, bit, one, bit, zero, bit, zero + gap, 0L, 5)
        generic(3650, 1623, bit, one, bit, zero, bit, zero + gap, raw, 0, 8)
        generic(3650, 1623, bit, one, bit, zero, bit, zero + gap, raw, 8, 8)
        generic(3650, 1623, bit, one, bit, zero, bit, zero + gap, raw, 16, raw.size - 16)
    }
}

/** DAIKIN2 (312-bit). Remote ARC477A1; FTXZ**NV1B. */
object Daikin2 : AcProtocol {
    override val id = "daikin2"
    override val displayName = "Daikin2 (ARC477)"
    override val minTemp = 18
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V, Feature.SWING_H, Feature.POWERFUL, Feature.ECONO)

    private fun reset() = IntArray(39).also {
        it[0] = 0x11; it[1] = 0xDA; it[2] = 0x27; it[4] = 0x01; it[6] = 0xC0
        it[7] = 0x70; it[8] = 0x08; it[9] = 0x0C; it[10] = 0x80; it[11] = 0x04
        it[12] = 0xB0; it[13] = 0x16; it[14] = 0x24; it[17] = 0xBE; it[18] = 0xD0
        it[20] = 0x11; it[21] = 0xDA; it[22] = 0x27; it[25] = 0x08; it[28] = 0xA0
        it[35] = 0xC1; it[36] = 0x80; it[37] = 0x60
        disableTimers(it)
    }

    /** OnTime/OffTime are 12-bit fields packed across bytes 30..32. */
    internal fun disableTimers(r: IntArray) {
        val packed = UNUSED_TIME or (UNUSED_TIME shl 12)
        r[30] = packed and 0xFF; r[31] = (packed ushr 8) and 0xFF; r[32] = (packed ushr 16) and 0xFF
        r.setBit(25, 1, false) // OnTimer
        r.setBit(25, 2, false) // OffTimer
        r.setBit(36, 5, false) // SleepTimer
    }

    override fun encodeState(state: AcState): IntArray = reset().also { r ->
        r.setBit(25, 0, state.power)
        r.setBit(6, 7, !state.power) // Power2
        r.setBits(25, 4, 3, mode(state.mode))
        val lo = if (state.mode == AcMode.COOL) 18 else 10
        r.setBits(26, 1, 6, clamp(state.tempC, lo, maxTemp))
        r.setBits(28, 4, 4, fan(state.fan))
        r.setBits(18, 0, 4, if (state.swingV) 0xF else 0xE)
        r[17] = if (state.swingH) 0xBE else 0xBF
        r.setBit(33, 0, state.powerful)
        r.setBit(36, 2, state.econo)
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[19] = raw.sumBytes(0, 19)
        raw[38] = raw.sumBytes(20, 18)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(36700).apply {
        val gap = 10024 + 25180
        mark(10024); space(25180)
        generic(3500, 1728, 460, 1270, 460, 420, 460, gap, raw, 0, 20)
        generic(3500, 1728, 460, 1270, 460, 420, 460, gap, raw, 20, raw.size - 20)
    }
}

/** DAIKIN216. Remotes ARC433B69, ARC484A4; FTQ60TV16U2. */
object Daikin216 : AcProtocol {
    override val id = "daikin216"
    override val displayName = "Daikin216 (ARC433B/ARC484)"
    override val minTemp = 10
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V, Feature.SWING_H, Feature.POWERFUL)

    override fun encodeState(state: AcState): IntArray = IntArray(27).also { r ->
        r[0] = 0x11; r[1] = 0xDA; r[2] = 0x27; r[3] = 0xF0
        r[8] = 0x11; r[9] = 0xDA; r[10] = 0x27; r[23] = 0xC0
        r.setBit(13, 0, state.power)
        r.setBits(13, 4, 3, mode(state.mode))
        r.setBits(14, 1, 6, clamp(state.tempC, minTemp, maxTemp))
        r.setBits(16, 0, 4, if (state.swingV) 0xF else 0)
        r.setBits(16, 4, 4, fan(state.fan))
        r.setBits(17, 0, 4, if (state.swingH) 0xF else 0)
        r.setBit(21, 0, state.powerful)
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[7] = raw.sumBytes(0, 7)
        raw[26] = raw.sumBytes(8, 18)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        generic(3440, 1750, 420, 1300, 420, 450, 420, 29650, raw, 0, 8)
        generic(3440, 1750, 420, 1300, 420, 450, 420, 29650, raw, 8, raw.size - 8)
    }
}

/** DAIKIN160. Remote ARC423A5. */
object Daikin160 : AcProtocol {
    override val id = "daikin160"
    override val displayName = "Daikin160 (ARC423)"
    override val minTemp = 10
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V)

    override fun encodeState(state: AcState): IntArray = IntArray(20).also { r ->
        r[0] = 0x11; r[1] = 0xDA; r[2] = 0x27; r[3] = 0xF0; r[4] = 0x0D
        r[7] = 0x11; r[8] = 0xDA; r[9] = 0x27; r[11] = 0xD3; r[12] = 0x30
        r[13] = 0x11; r[16] = 0x1E; r[17] = 0x0A; r[18] = 0x08
        r.setBit(12, 0, state.power)
        r.setBits(12, 4, 3, mode(state.mode))
        // SwingV: 0xF = auto; otherwise a fixed vane position (1 = lowest .. 5 = highest).
        // 1 is the library's reset default and what the real-remote capture shows.
        r.setBits(13, 4, 4, if (state.swingV) 0xF else 0x1)
        r.setBits(16, 1, 6, clamp(state.tempC, minTemp, maxTemp) - 10)
        r.setBits(17, 0, 4, fan(state.fan))
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[6] = raw.sumBytes(0, 6)
        raw[19] = raw.sumBytes(7, 12)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        generic(5000, 2145, 342, 1786, 342, 700, 342, 29650, raw, 0, 7)
        generic(5000, 2145, 342, 1786, 342, 700, 342, 29650, raw, 7, raw.size - 7)
    }
}

/** DAIKIN176. Remotes BRC4C151/BRC4C153; FFQ35B8V1B. */
object Daikin176 : AcProtocol {
    override val id = "daikin176"
    override val displayName = "Daikin176 (BRC4C15x)"
    override val minTemp = 10
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = listOf(FanSpeed.LOW, FanSpeed.HIGH)
    override val features = setOf(Feature.SWING_H)

    private fun mode176(m: AcMode) = when (m) {
        AcMode.FAN -> 0b000; AcMode.HEAT -> 0b001; AcMode.COOL -> 0b010
        AcMode.AUTO -> 0b011; AcMode.DRY -> 0b111
    }

    override fun encodeState(state: AcState): IntArray = IntArray(22).also { r ->
        r[0] = 0x11; r[1] = 0xDA; r[2] = 0x17; r[3] = 0x18; r[4] = 0x04
        r[7] = 0x11; r[8] = 0xDA; r[9] = 0x17; r[10] = 0x18
        r[12] = 0x73; r[14] = 0x20; r[18] = 0x16; r[20] = 0x20
        r.setBit(14, 0, state.power)
        r.setBits(14, 4, 3, mode176(state.mode))
        r.setBits(12, 4, 3, when (state.mode) { AcMode.DRY -> 2; AcMode.FAN -> 6; else -> 7 }) // AltMode
        val t = if (state.mode == AcMode.DRY || state.mode == AcMode.FAN) 17
                else clamp(state.tempC, minTemp, maxTemp)
        r.setBits(17, 1, 6, t - 9)
        r.setBits(18, 4, 4, if (state.fan == FanSpeed.LOW || state.fan == FanSpeed.QUIET) 1 else 3)
        r.setBits(18, 0, 4, if (state.swingH) 0x5 else 0x6)
        r[13] = 0 // ModeButton
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[6] = raw.sumBytes(0, 6)
        raw[21] = raw.sumBytes(7, 14)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        generic(5070, 2140, 370, 1780, 370, 710, 370, 29410, raw, 0, 7)
        generic(5070, 2140, 370, 1780, 370, 710, 370, 29410, raw, 7, raw.size - 7)
    }
}

/** DAIKIN152. Remote ARC480A5. */
object Daikin152 : AcProtocol {
    override val id = "daikin152"
    override val displayName = "Daikin152 (ARC480)"
    override val minTemp = 10
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V, Feature.POWERFUL, Feature.ECONO)

    override fun encodeState(state: AcState): IntArray = IntArray(19).also { r ->
        r[0] = 0x11; r[1] = 0xDA; r[2] = 0x27; r[15] = 0xC5
        r.setBit(5, 0, state.power)
        r.setBits(5, 4, 3, mode(state.mode))
        val t = when (state.mode) {
            AcMode.FAN -> 0x60
            AcMode.DRY -> 18
            AcMode.HEAT -> clamp(state.tempC, 10, maxTemp)
            else -> clamp(state.tempC, 18, maxTemp)
        }
        r.setBits(6, 1, 7, t)
        r.setBits(8, 0, 4, if (state.swingV) 0xF else 0)
        r.setBits(8, 4, 4, fan(state.fan))
        r.setBit(13, 0, state.powerful)
        r.setBit(16, 2, state.econo)
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) { raw[18] = raw.sumBytes(0, 18) }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        generic(0, 0, 433, 1529, 433, 433, 433, 25182, 0L, 5)
        generic(3492, 1718, 433, 1529, 433, 433, 433, 25182, raw, 0, raw.size)
    }
}

/** DAIKIN312. Remotes ARC466A58/A67; FTXM20R5V1B. */
object Daikin312 : AcProtocol {
    override val id = "daikin312"
    override val displayName = "Daikin312 (ARC466A5x/6x)"
    override val minTemp = 18
    override val maxTemp = 32
    override val modes = ALL_MODES
    override val fanSpeeds = ALL_FANS
    override val features = setOf(Feature.SWING_V, Feature.SWING_H, Feature.POWERFUL, Feature.ECONO)

    private fun reset() = intArrayOf(
        0x11, 0xDA, 0x27, 0x00, 0x02, 0x58, 0x64, 0x00, 0x64, 0x00,
        0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x11, 0xDA, 0x27, 0x00, 0x00, 0x08, 0x2C, 0x00, 0x00, 0x00,
        0x00, 0x06, 0x60, 0x00, 0x00, 0xC5, 0x00, 0x08, 0x00,
    ).also { Daikin2.disableTimers(it) } // identical OnTime/OffTime/flag layout

    override fun encodeState(state: AcState): IntArray = reset().also { r ->
        r.setBit(25, 0, state.power)
        r.setBit(6, 7, !state.power) // Power2
        r.setBits(25, 4, 3, mode(state.mode))
        val lo = if (state.mode == AcMode.COOL) 18 else 10
        r.setBits(26, 0, 7, clamp(state.tempC, lo, maxTemp) * 2)
        r.setBits(28, 0, 4, if (state.swingV) 0xF else 0)
        r.setBits(28, 4, 4, fan(state.fan))
        r.setBits(29, 0, 4, if (state.swingH) 0xF else 0)
        r.setBit(33, 0, state.powerful)
        r.setBit(36, 2, state.econo)
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        raw[19] = raw.sumBytes(0, 19)
        raw[38] = raw.sumBytes(20, 18)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(36700).apply {
        generic(0, 0, 453, 1275, 453, 414, 453, 25100, 0L, 5)
        generic(3518, 1688, 453, 1275, 453, 414, 453, 35512, raw, 0, 20)
        generic(3518, 1688, 453, 1275, 453, 414, 453, 35512, raw, 20, raw.size - 20)
    }
}

/**
 * DAIKIN128. Remote BRC52B63; 17 Series FTXB**AXVJU.
 * NOTE: the power bit is a *toggle*, so a send with power=true flips power.
 */
object Daikin128 : AcProtocol {
    override val id = "daikin128"
    override val displayName = "Daikin128 (BRC52B63)"
    override val minTemp = 16
    override val maxTemp = 30
    override val modes = ALL_MODES
    override val fanSpeeds = listOf(FanSpeed.AUTO, FanSpeed.QUIET, FanSpeed.LOW, FanSpeed.MED, FanSpeed.HIGH)
    override val features = setOf(Feature.SWING_V, Feature.POWERFUL, Feature.ECONO)

    override fun encodeState(state: AcState): IntArray = IntArray(16).also { r ->
        r[0] = 0x16; r[7] = 0x04; r[8] = 0xA1
        r.setBits(1, 0, 4, when (state.mode) {
            AcMode.DRY -> 0x1; AcMode.COOL -> 0x2; AcMode.FAN -> 0x4; AcMode.HEAT -> 0x8; AcMode.AUTO -> 0xA
        })
        var f = when (state.fan) {
            FanSpeed.AUTO -> 0x1; FanSpeed.QUIET -> 0x9; FanSpeed.LOW, FanSpeed.MED_LOW -> 0x8
            FanSpeed.MED -> 0x4; FanSpeed.MED_HIGH, FanSpeed.HIGH -> 0x2
        }
        if (state.powerful) f = 0x3
        if (state.mode == AcMode.AUTO && (f == 0x3 || f == 0x9)) f = 0x1
        r.setBits(1, 4, 4, f)
        r[6] = toBcd(clamp(state.tempC, minTemp, maxTemp))
        r.setBit(7, 0, state.swingV)
        r.setBit(7, 3, state.power) // power toggle
        r.setBit(9, 2, state.econo && (state.mode == AcMode.COOL || state.mode == AcMode.HEAT))
        fixChecksum(r)
    }

    override fun fixChecksum(raw: IntArray) {
        val s1 = raw.sumNibbles(0, 7, raw[7] and 0x0F) and 0x0F
        raw.setBits(7, 4, 4, s1)
        raw[15] = raw.sumNibbles(8, 7)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        repeat(2) { mark(9800); space(9800) }
        generic(4600, 2500, 350, 954, 350, 382, 350, 20300, raw, 0, 8)
        generic(0, 0, 350, 954, 350, 382, 4600, 20300, raw, 8, raw.size - 8)
    }
}

/**
 * DAIKIN64. Remote DGS01; FFN-C/FCN-F, FTWX35AXV1.
 * NOTE: the power bit is a *toggle*.
 */
object Daikin64 : AcProtocol {
    override val id = "daikin64"
    override val displayName = "Daikin64 (DGS01)"
    override val minTemp = 16
    override val maxTemp = 30
    override val modes = setOf(AcMode.COOL, AcMode.DRY, AcMode.HEAT, AcMode.FAN)
    override val fanSpeeds = listOf(FanSpeed.AUTO, FanSpeed.QUIET, FanSpeed.LOW, FanSpeed.MED, FanSpeed.HIGH)
    override val features = setOf(Feature.SWING_V, Feature.POWERFUL)

    /** 0x7C16161607204216 (library's known-good state) as little-endian bytes. */
    private fun reset() = intArrayOf(0x16, 0x42, 0x20, 0x07, 0x16, 0x16, 0x16, 0x7C)

    override fun encodeState(state: AcState): IntArray = reset().also { r ->
        r.setBits(1, 0, 4, when (state.mode) {
            AcMode.DRY -> 0x1; AcMode.HEAT -> 0x8; AcMode.FAN -> 0x4; else -> 0x2
        })
        val f = if (state.powerful) 0x3 else when (state.fan) {
            FanSpeed.AUTO -> 0x1; FanSpeed.QUIET -> 0x9; FanSpeed.LOW, FanSpeed.MED_LOW -> 0x8
            FanSpeed.MED -> 0x4; FanSpeed.MED_HIGH, FanSpeed.HIGH -> 0x2
        }
        r.setBits(1, 4, 4, f)
        r[6] = toBcd(clamp(state.tempC, minTemp, maxTemp))
        r.setBit(7, 0, state.swingV)
        r.setBit(7, 3, state.power) // power toggle
        fixChecksum(r)
    }

    fun toLong(raw: IntArray): Long =
        raw.foldIndexed(0L) { i, acc, b -> acc or ((b.toLong() and 0xFF) shl (8 * i)) }

    override fun fixChecksum(raw: IntArray) {
        var data = toLong(raw) and ((1L shl 60) - 1)
        var sum = 0
        while (data != 0L) { sum += (data and 0xF).toInt(); data = data ushr 4 }
        raw.setBits(7, 4, 4, sum and 0xF)
    }

    override fun pulses(raw: IntArray) = PulseBuilder(38000).apply {
        repeat(2) { mark(9800); space(9800) }
        generic(4600, 2500, 350, 954, 350, 382, 350, 20300, toLong(raw), 64)
        mark(4600); space(100000)
    }
}

/** Order used by test-fire. Daikin216 first: FTQ60TV16U2 shares the "TV16" series naming. */
val DAIKIN_PROTOCOLS: List<AcProtocol> = listOf(
    Daikin216, Daikin280, Daikin152, Daikin160, Daikin2, Daikin312, Daikin176, Daikin128, Daikin64,
)

fun protocolById(id: String): AcProtocol? = DAIKIN_PROTOCOLS.firstOrNull { it.id == id }
