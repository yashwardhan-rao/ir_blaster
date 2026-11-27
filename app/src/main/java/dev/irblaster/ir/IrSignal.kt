package dev.irblaster.ir

/**
 * A ready-to-transmit IR signal: alternating on/off durations in microseconds,
 * always starting with an "on" (mark), as ConsumerIrManager.transmit expects.
 */
class IrSignal(val carrierHz: Int, val pattern: IntArray) {
    val totalMicros: Long get() = pattern.fold(0L) { acc, v -> acc + v }
}

/**
 * Builds mark/space sequences the same way IRremoteESP8266's IRsend does,
 * merging consecutive marks (or spaces) and dropping zero-length entries.
 * Port of IRsend::sendGeneric / sendData (LSB-first by default).
 */
class PulseBuilder(private val carrierHz: Int, private val dutyCycle: Int = 50) {
    private val out = ArrayList<Int>()

    fun mark(us: Int) = add(us, isMark = true)
    fun space(us: Int) = add(us, isMark = false)

    private fun add(us: Int, isMark: Boolean) {
        if (us <= 0) return
        val lastIsMark = out.size % 2 == 1
        if (out.isEmpty()) {
            if (!isMark) return // leading silence is meaningless
            out.add(us)
        } else if (lastIsMark == isMark) {
            out[out.size - 1] += us
        } else {
            out.add(us)
        }
    }

    /** IRsend::sendData for up to 64 bits. */
    fun bits(
        oneMark: Int, oneSpace: Int, zeroMark: Int, zeroSpace: Int,
        data: Long, nbits: Int, msbFirst: Boolean = false,
    ) {
        for (i in 0 until nbits) {
            val bit = if (msbFirst) (data ushr (nbits - 1 - i)) and 1L else (data ushr i) and 1L
            if (bit == 1L) { mark(oneMark); space(oneSpace) } else { mark(zeroMark); space(zeroSpace) }
        }
    }

    /** IRsend::sendGeneric, 64-bit-value variant. */
    fun generic(
        hdrMark: Int, hdrSpace: Int,
        oneMark: Int, oneSpace: Int, zeroMark: Int, zeroSpace: Int,
        footerMark: Int, gap: Int, data: Long, nbits: Int, msbFirst: Boolean = false,
    ) {
        mark(hdrMark); space(hdrSpace)
        bits(oneMark, oneSpace, zeroMark, zeroSpace, data, nbits, msbFirst)
        mark(footerMark); space(gap)
    }

    /** IRsend::sendGeneric, byte-array variant (each byte sent as 8 bits). */
    fun generic(
        hdrMark: Int, hdrSpace: Int,
        oneMark: Int, oneSpace: Int, zeroMark: Int, zeroSpace: Int,
        footerMark: Int, gap: Int, bytes: IntArray, from: Int, count: Int, msbFirst: Boolean = false,
    ) {
        mark(hdrMark); space(hdrSpace)
        for (i in from until from + count) {
            bits(oneMark, oneSpace, zeroMark, zeroSpace, bytes[i].toLong() and 0xFF, 8, msbFirst)
        }
        mark(footerMark); space(gap)
    }

    /** Same format as IRremoteESP8266's IRsendTest::outputStr(), for golden tests. */
    fun outputStr(): String = buildString {
        append("f").append(carrierHz).append("d").append(dutyCycle)
        out.forEachIndexed { i, v -> append(if (i % 2 == 0) "m" else "s").append(v) }
    }

    /** Pattern for transmission; the trailing gap is dropped (it is silence). */
    fun build(): IrSignal {
        val p = if (out.size % 2 == 0) out.subList(0, out.size - 1) else out
        return IrSignal(carrierHz, p.toIntArray())
    }

    /** Full pattern including the trailing gap. */
    fun rawWithTrailingGap(): IntArray = out.toIntArray()
}
