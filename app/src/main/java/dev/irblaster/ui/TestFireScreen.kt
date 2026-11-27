package dev.irblaster.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.irblaster.ac.AcMode
import dev.irblaster.ac.AcState
import dev.irblaster.ac.DAIKIN_PROTOCOLS
import dev.irblaster.ac.Daikin128
import dev.irblaster.ac.Daikin64
import dev.irblaster.ac.FanSpeed
import dev.irblaster.ir.IrTransmitter

private enum class Result(val label: String) {
    UNTESTED("—"), NO("no reaction"), BEEPED("beeped"), CONFIRMED("CONFIRMED ✓"), FAILED("send failed")
}

private val VERIFY_STATE = AcState(power = true, mode = AcMode.COOL, tempC = 18, fan = FanSpeed.HIGH)

/**
 * Diagnostic screen: fire "On, Cool, 24C" in each Daikin format, record every
 * one that beeps, then confirm with a second distinct state (18C) that the AC's
 * display actually follows. The real setup flow replaces this later.
 */
@Composable
fun TestFireScreen(ir: IrTransmitter, onConfirmed: (String) -> Unit, saved: String?) {
    var index by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf(*Array(DAIKIN_PROTOCOLS.size) { Result.UNTESTED }) }
    val protocol = DAIKIN_PROTOCOLS[index]
    val isToggle = protocol == Daikin128 || protocol == Daikin64

    fun send(state: AcState): Boolean = try {
        val sig = protocol.encode(state)
        ir.transmit(sig)
        status = "Sent ${protocol.displayName}: ${sig.pattern.size} pulses, " +
            "${sig.totalMicros / 1000} ms @ ${sig.carrierHz} Hz"
        true
    } catch (e: Exception) {
        status = "SEND FAILED (${protocol.displayName} @ carrier): ${e.message}"
        results[index] = Result.FAILED
        false
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Find your Daikin's format", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(if (ir.available) "IR emitter: yes" else "IR emitter: NOT FOUND", fontWeight = FontWeight.Bold)
                Text("Carrier ranges: " + ir.carrierRanges().joinToString { "${it.first}–${it.last} Hz" })
                if (saved != null) Text("Saved format: $saved", fontWeight = FontWeight.Bold)
            }
        }
        Text("Stand 1–3 m away, point the top edge of the phone at the AC, wait ~2 s between sends.")

        Text("${index + 1}/${DAIKIN_PROTOCOLS.size}: ${protocol.displayName}", style = MaterialTheme.typography.titleMedium)
        if (isToggle) Text("This format uses a power TOGGLE: \"ON\" flips power, so a running AC may switch off. A beep still counts.")

        Button(onClick = { send(AcState(power = true)) }, Modifier.fillMaxWidth().height(60.dp)) {
            Text("1. Send: ON · Cool · 24°C · Fan auto")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { results[index] = Result.BEEPED; status = "Now do step 2." }, Modifier.weight(1f)) {
                Text("It beeped")
            }
            OutlinedButton(onClick = {
                if (results[index] == Result.UNTESTED) results[index] = Result.NO
                index = (index + 1) % DAIKIN_PROTOCOLS.size; status = ""
            }, Modifier.weight(1f)) { Text("No reaction → next") }
        }

        if (results[index] == Result.BEEPED || results[index] == Result.CONFIRMED) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. Verify it really understood", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { send(VERIFY_STATE) }, Modifier.fillMaxWidth()) {
                        Text("Send: Cool · 18°C · Fan high")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = {
                            results[index] = Result.CONFIRMED; onConfirmed(protocol.id)
                            status = "Saved ${protocol.displayName}. Keep testing the rest if you like."
                        }, Modifier.weight(1f)) { Text("Shows 18°C ✓") }
                        OutlinedButton(onClick = {
                            results[index] = Result.NO; status = "Not a match. Try the next one."
                        }, Modifier.weight(1f)) { Text("Didn't change") }
                    }
                    if (!isToggle) OutlinedButton(onClick = { send(AcState(power = false)) }, Modifier.fillMaxWidth()) {
                        Text("Send: OFF")
                    }
                }
            }
        }

        Text(status)

        Text("Results (tap one to jump to it)", style = MaterialTheme.typography.titleSmall)
        DAIKIN_PROTOCOLS.forEachIndexed { i, p ->
            Text(
                "${if (i == index) "▶ " else "   "}${p.displayName}: ${results[i].label}",
                Modifier.fillMaxWidth().clickable { index = i; status = "" }.padding(vertical = 4.dp),
                fontWeight = if (results[i] == Result.CONFIRMED) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}
