package dev.irblaster.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.irblaster.ac.AcState
import dev.irblaster.ac.DAIKIN_PROTOCOLS
import dev.irblaster.ir.IrTransmitter

/**
 * Throwaway diagnostic screen: fire "On, Cool, 24C" in each Daikin format until
 * the AC beeps. The real setup flow replaces this once we know what works.
 */
@Composable
fun TestFireScreen(ir: IrTransmitter, onFound: (String) -> Unit, found: String?) {
    var index by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val protocol = DAIKIN_PROTOCOLS[index]

    fun send(state: AcState) {
        status = try {
            val sig = protocol.encode(state)
            ir.transmit(sig)
            "Sent ${protocol.displayName} (${sig.pattern.size} pulses, ${sig.totalMicros / 1000} ms)"
        } catch (e: Exception) {
            "Failed: ${e.message}"
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Find your Daikin's format", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(if (ir.available) "IR emitter: yes" else "IR emitter: NOT FOUND", fontWeight = FontWeight.Bold)
                Text("Carrier ranges: " + ir.carrierRanges().joinToString { "${it.first}-${it.last} Hz" })
                if (found != null) Text("Saved match: $found", fontWeight = FontWeight.Bold)
            }
        }
        Text("Point the top of the phone at the AC from 1-3 m away.")
        Text(
            "Format ${index + 1} of ${DAIKIN_PROTOCOLS.size}: ${protocol.displayName}",
            style = MaterialTheme.typography.titleMedium,
        )
        Button(onClick = { send(AcState(power = true)) }, Modifier.fillMaxWidth().height(64.dp)) {
            Text("Send: ON · Cool · 24°C · Fan auto")
        }
        OutlinedButton(onClick = { send(AcState(power = false)) }, Modifier.fillMaxWidth()) {
            Text("Send: OFF (same format)")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onFound(protocol.id); status = "Saved ${protocol.displayName}" }, Modifier.weight(1f)) {
                Text("It beeped ✓")
            }
            OutlinedButton(
                onClick = { index = (index + 1) % DAIKIN_PROTOCOLS.size; status = "" },
                Modifier.weight(1f),
            ) { Text("Try next →") }
        }
        Spacer(Modifier.height(4.dp))
        Text(status)
    }
}
