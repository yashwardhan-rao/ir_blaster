package dev.irblaster.ac

/** Read/write little-endian bit fields inside a byte array stored as 0..255 ints. */
internal fun IntArray.setBits(byte: Int, offset: Int, nbits: Int, value: Int) {
    val mask = ((1 shl nbits) - 1) shl offset
    this[byte] = (this[byte] and mask.inv() or ((value shl offset) and mask)) and 0xFF
}

internal fun IntArray.getBits(byte: Int, offset: Int, nbits: Int): Int =
    (this[byte] ushr offset) and ((1 shl nbits) - 1)

internal fun IntArray.setBit(byte: Int, bit: Int, on: Boolean) = setBits(byte, bit, 1, if (on) 1 else 0)

/** IRutils::sumBytes. */
internal fun IntArray.sumBytes(from: Int, count: Int, init: Int = 0): Int {
    var s = init
    for (i in from until from + count) s += this[i]
    return s and 0xFF
}

/** IRutils::sumNibbles. */
internal fun IntArray.sumNibbles(from: Int, count: Int, init: Int = 0): Int {
    var s = init
    for (i in from until from + count) s += (this[i] ushr 4) + (this[i] and 0xF)
    return s and 0xFF
}

internal fun toBcd(v: Int): Int = ((v / 10) shl 4) or (v % 10)
