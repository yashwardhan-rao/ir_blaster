package dev.irblaster

import dev.irblaster.ac.AcMode
import dev.irblaster.ac.AcProtocol
import dev.irblaster.ac.AcState
import dev.irblaster.ac.DAIKIN_PROTOCOLS
import dev.irblaster.ac.Daikin280
import dev.irblaster.ac.Daikin64
import dev.irblaster.ac.FanSpeed
import dev.irblaster.ac.protocolById
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/** Daikin200 (BRC4M150W16, ducted) has no state class upstream and is out of scope. */
private val SUPPORTED = setOf("Daikin", "Daikin2", "Daikin216", "Daikin160", "Daikin128", "Daikin152", "Daikin312")

class DaikinGoldenTest {

    private fun protocolFor(name: String): AcProtocol =
        if (name == "Daikin") Daikin280 else protocolById(name.lowercase())
            ?: error("No protocol for $name")

    @Test fun goldenVectorsPresent() {
        assertTrue(GOLDEN.size >= 8)
    }

    /** Bit-for-bit identical to IRremoteESP8266's own sendDaikin() output. */
    @Test fun exactOutputMatchesLibrary() {
        GOLDEN.filter { it.kind == "exact" }.forEach { g ->
            assertEquals(g.test, g.expected, protocolFor(g.protocol).pulses(g.state).outputStr())
        }
    }

    /** Our pulse train for the decoded state lines up with a real remote's capture. */
    @Test fun encoderMatchesRealRemoteCaptures() {
        val failures = mutableListOf<String>()
        GOLDEN.filter { it.kind == "capture" && it.protocol in SUPPORTED }.forEach { g ->
            val ours = protocolFor(g.protocol).pulses(g.state).build().pattern
            if (ours.size != g.raw.size) {
                failures += "${g.test}: length ours=${ours.size} capture=${g.raw.size}"
                return@forEach
            }
            for (i in ours.indices) {
                val tol = max(g.raw[i] * 0.30, 200.0)
                if (abs(ours[i] - g.raw[i]) > tol) {
                    failures += "${g.test}: index $i ours=${ours[i]} capture=${g.raw[i]}"
                    break
                }
            }
        }
        if (failures.isNotEmpty()) fail(failures.joinToString("\n"))
    }

    /** Our checksum algorithm reproduces the checksums real remotes sent. */
    @Test fun checksumsMatchRealRemotes() {
        GOLDEN.filter { it.kind == "capture" && it.protocol in SUPPORTED }.forEach { g ->
            val copy = g.state.copyOf()
            protocolFor(g.protocol).fixChecksum(copy)
            assertEquals(g.test, g.state.toList(), copy.toList())
        }
    }

    @Test fun daikin64KnownGoodStateChecksum() {
        val known = intArrayOf(0x16, 0x42, 0x20, 0x07, 0x16, 0x16, 0x16, 0x7C)
        val copy = known.copyOf().also { Daikin64.fixChecksum(it) }
        assertEquals(known.toList(), copy.toList())
    }

    @Test fun everyProtocolProducesATransmittableSignal() {
        val states = listOf(
            AcState(),
            AcState(power = false),
            AcState(mode = AcMode.HEAT, tempC = 30, fan = FanSpeed.HIGH, swingV = true, swingH = true),
            AcState(mode = AcMode.DRY, powerful = true, econo = true),
        )
        for (p in DAIKIN_PROTOCOLS) for (s in states) {
            val sig = p.encode(s)
            assertTrue("${p.id} must start and end with a mark", sig.pattern.size % 2 == 1)
            assertTrue("${p.id} too long: ${sig.totalMicros}", sig.totalMicros < 2_000_000)
            assertTrue(sig.pattern.all { it > 0 })
        }
    }

    @Test fun daikin280FieldsLandWhereTheLibraryPutsThem() {
        val r = Daikin280.encodeState(AcState(power = true, mode = AcMode.COOL, tempC = 24, fan = FanSpeed.AUTO))
        assertEquals(0x39, r[21]) // power=1, always-1 bit, mode=cool(3)
        assertEquals(48, r[22])   // 24C * 2
        assertEquals(0xA0, r[24]) // fan auto, swing off
    }
}
