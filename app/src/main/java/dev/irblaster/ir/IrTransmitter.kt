package dev.irblaster.ir

import android.content.Context
import android.hardware.ConsumerIrManager

interface IrTransmitter {
    val available: Boolean
    /** Human-readable carrier ranges, for diagnostics. */
    fun carrierRanges(): List<IntRange>
    fun transmit(signal: IrSignal)
}

class ConsumerIrTransmitter(context: Context) : IrTransmitter {
    private val ir = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    override val available: Boolean get() = ir?.hasIrEmitter() == true

    override fun carrierRanges(): List<IntRange> =
        ir?.carrierFrequencies?.map { it.minFrequency..it.maxFrequency } ?: emptyList()

    override fun transmit(signal: IrSignal) {
        val mgr = ir ?: error("No IR emitter on this device")
        require(signal.pattern.isNotEmpty() && signal.pattern.size % 2 == 1) {
            "Pattern must start and end with a mark"
        }
        require(signal.totalMicros < 2_000_000) { "Signal too long: ${signal.totalMicros}us" }
        mgr.transmit(signal.carrierHz, signal.pattern)
    }
}
