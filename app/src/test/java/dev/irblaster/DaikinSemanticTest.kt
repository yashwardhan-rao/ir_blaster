package dev.irblaster

import dev.irblaster.ac.AcMode
import dev.irblaster.ac.AcProtocol
import dev.irblaster.ac.AcState
import dev.irblaster.ac.Daikin128
import dev.irblaster.ac.Daikin152
import dev.irblaster.ac.Daikin160
import dev.irblaster.ac.Daikin216
import dev.irblaster.ac.Daikin280
import dev.irblaster.ac.Daikin312
import dev.irblaster.ac.Daikin64
import dev.irblaster.ac.FanSpeed
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * encodeState() vs real remotes: each case takes a real capture, the settings
 * IRremoteESP8266 decodes it to (its toString() in ir_Daikin_test.cpp), and
 * checks that encoding those settings reproduces the captured bytes. Bytes we
 * don't model (clock, timers, quiet, ...) are masked out explicitly.
 */
class DaikinSemanticTest {

    /** mask[i] = which bits of byte i must match; absent = 0xFF; 0 = ignore. */
    private fun check(p: AcProtocol, protocolName: String, state: AcState, ignore: Map<Int, Int> = emptyMap()) {
        val captured = GOLDEN.first { it.kind == "capture" && it.protocol == protocolName }.state
        val ours = p.encodeState(state)
        assertEquals("length", captured.size, ours.size)
        for (i in captured.indices) {
            val mask = 0xFF and (ignore[i] ?: 0).inv()
            assertEquals(
                "$protocolName byte $i: ours=%02X captured=%02X".format(ours[i], captured[i]),
                captured[i] and mask, ours[i] and mask,
            )
        }
    }

    private fun all(vararg idx: Int) = idx.associateWith { 0xFF }

    // "Power: Off, Mode: 0 (Auto), Temp: 19C, Fan: 10 (Auto), Swing(H): Off, Swing(V): Off, Quiet: Off, Powerful: Off"
    @Test fun daikin216() = check(Daikin216, "Daikin216", AcState(power = false, mode = AcMode.AUTO, tempC = 19))

    // "Power: Off, Mode: 3 (Cool), Temp: 25C, Fan: 10 (Auto), Swing(V): 1 (Lowest)"
    @Test fun daikin160() = check(Daikin160, "Daikin160", AcState(power = false, mode = AcMode.COOL, tempC = 25))

    // "Power: Off, Mode: 0 (Auto), Temp: 26C, Fan: 2, Swing(V): Off, Powerful: Off, Quiet: On, Econo: Off"
    // Quiet (byte 13) is unmodeled; byte 16 bit 6 is set by the real remote but not the library default.
    @Test fun daikin152() = check(
        Daikin152, "Daikin152", AcState(power = false, mode = AcMode.AUTO, tempC = 26, fan = FanSpeed.MED_LOW),
        all(13, 18) + mapOf(16 to 0x40),
    )

    // "Power: On, Mode: 3 (Cool), Temp: 29C, Fan: 10 (Auto), Powerful: On, Swing off, Clock 22:18,
    //  On Timer: 21:30, Off Timer: 06:10, Weekly Timer: On"  -> clock/timers/checksums ignored.
    @Test fun daikin280() = check(
        Daikin280, "Daikin", AcState(power = true, mode = AcMode.COOL, tempC = 29, powerful = true),
        all(13, 14, 15, 26, 27, 28, 32, 34) + mapOf(21 to 0b0000_0110),
    )

    // "Power: On, Mode: 3 (Cool), Temp: 21C, Fan: 10 (Auto), Swing(V): Off, Swing(H): Off, Light: High, ..."
    // Section 1 (clock, light, announce) is unmodeled: compare section 2 only.
    @Test fun daikin312() = check(
        Daikin312, "Daikin312", AcState(power = true, mode = AcMode.COOL, tempC = 21),
        (0..19).associateWith { 0xFF },
    )

    // "Power Toggle: On, Mode: 2 (Cool), Temp: 26C, Fan: 1 (Auto), Swing(V): On, Sleep: Off, Econo: Off,
    //  Clock: 19:20, timers..." -> clock, timers, checksums ignored.
    @Test fun daikin128() = check(
        Daikin128, "Daikin128", AcState(power = true, mode = AcMode.COOL, tempC = 26, swingV = true),
        all(2, 3, 4, 5, 15) + mapOf(7 to 0xF0),
    )

    // Known-good 0x7C16161607204216: "Power Toggle: On, Mode: 2 (Cool), Temp: 16C, Fan: 4 (Medium), Clock: 07:20"
    @Test fun daikin64() {
        val ours = Daikin64.encodeState(AcState(power = true, mode = AcMode.COOL, tempC = 16, fan = FanSpeed.MED))
        assertEquals(0x7C16161607204216L, Daikin64.toLong(ours))
    }
}
