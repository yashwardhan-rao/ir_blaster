package dev.irblaster.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.irblaster.ac.AcMode
import dev.irblaster.ac.DAIKIN_PROTOCOLS
import dev.irblaster.ac.Feature
import dev.irblaster.ac.FanSpeed

private fun AcMode.label() = when (this) {
    AcMode.AUTO -> "Auto"; AcMode.COOL -> "Cool"; AcMode.DRY -> "Dry"; AcMode.HEAT -> "Heat"; AcMode.FAN -> "Fan"
}

private fun FanSpeed.label() = when (this) {
    FanSpeed.AUTO -> "Auto"; FanSpeed.QUIET -> "Quiet"; FanSpeed.LOW -> "1"; FanSpeed.MED_LOW -> "2"
    FanSpeed.MED -> "3"; FanSpeed.MED_HIGH -> "4"; FanSpeed.HIGH -> "5"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteScreen(vm: RemoteViewModel, onFindFormat: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val s = vm.state
    val p = vm.protocol
    fun tap(action: () -> Unit) = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); action() }

    var dialog by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TopBar(vm, onAction = { dialog = it })

        // ---- Hero: power + temperature ----
        val accent by animateColorAsState(
            if (s.power) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "accent",
        )
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (s.power) "${s.mode.label()} · Fan ${s.fan.label()}" else "Off",
                    color = accent, style = MaterialTheme.typography.titleMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    RoundButton("−", enabled = s.mode != AcMode.FAN, onClick = tap(vm::tempDown))
                    Text(
                        if (s.mode == AcMode.FAN) "--" else "${s.tempC}°",
                        fontSize = 84.sp, fontWeight = FontWeight.Light, color = accent,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    RoundButton("+", enabled = s.mode != AcMode.FAN, onClick = tap(vm::tempUp))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = tap(vm::togglePower),
                    modifier = Modifier.size(84.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (s.power) Color(0xFFE5484D) else MaterialTheme.colorScheme.primary,
                    ),
                ) { PowerIcon(MaterialTheme.colorScheme.onPrimary.takeIf { !s.power } ?: Color.White) }
                Text(if (s.power) "Turn off" else "Turn on", style = MaterialTheme.typography.labelMedium)
            }
        }

        // ---- Mode ----
        Section("Mode") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AcMode.entries.filter { it in p.modes }.forEach { m ->
                    FilterChip(selected = s.mode == m, onClick = tap { vm.setMode(m) }, label = { Text(m.label()) })
                }
            }
        }

        // ---- Fan ----
        Section("Fan speed") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                p.fanSpeeds.forEach { f ->
                    FilterChip(selected = s.fan == f, onClick = tap { vm.setFan(f) }, label = { Text(f.label()) })
                }
            }
        }

        // ---- Extras: only what this AC's format supports ----
        Section("Airflow & boost") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Feature.SWING_V in p.features) Toggle("Swing ↕", s.swingV, tap(vm::toggleSwingV))
                if (Feature.SWING_H in p.features) Toggle("Swing ↔", s.swingH, tap(vm::toggleSwingH))
                if (Feature.POWERFUL in p.features) Toggle("Powerful", s.powerful, tap(vm::togglePowerful))
                if (Feature.ECONO in p.features) Toggle("Econo", s.econo, tap(vm::toggleEcono))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = tap(vm::sync)) { Text("⟳ Sync") }
            Text(
                vm.status.ifEmpty { "Sync re-sends everything on screen if the AC got out of step." },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            "Format: ${p.displayName}",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
        )
    }

    when (dialog) {
        "add" -> NameDialog("Add an AC", "", onDone = { vm.addAc(it, vm.defaultProtocolId); dialog = null }, onDismiss = { dialog = null })
        "rename" -> NameDialog("Rename", vm.current?.name ?: "", onDone = { vm.rename(it); dialog = null }, onDismiss = { dialog = null })
        "format" -> FormatDialog(vm, onFind = { dialog = null; onFindFormat() }, onDismiss = { dialog = null })
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete ${vm.current?.name}?") },
            confirmButton = { TextButton(onClick = { vm.deleteCurrent(); dialog = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TopBar(vm: RemoteViewModel, onAction: (String) -> Unit) {
    var acMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            TextButton(onClick = { acMenu = true }) {
                Text("${vm.current?.name ?: "AC"}  ▾", style = MaterialTheme.typography.headlineSmall)
            }
            DropdownMenu(expanded = acMenu, onDismissRequest = { acMenu = false }) {
                vm.profiles.forEach { prof ->
                    DropdownMenuItem(
                        text = { Text(prof.name + if (prof.id == vm.current?.id) "  ✓" else "") },
                        onClick = { vm.select(prof.id); acMenu = false },
                    )
                }
                DropdownMenuItem(text = { Text("+ Add AC") }, onClick = { acMenu = false; onAction("add") })
            }
        }
        Box {
            TextButton(onClick = { moreMenu = true }) { Text("⋮", fontSize = 22.sp) }
            DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                listOf("add" to "Add AC", "rename" to "Rename this AC", "format" to "IR format…", "delete" to "Delete this AC")
                    .forEach { (key, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { moreMenu = false; onAction(key) })
                    }
            }
        }
    }
}

/** Drawn, because the ⏻ glyph is missing from many phone fonts. */
@Composable
private fun PowerIcon(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(30.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = size.width * 0.11f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        val inset = size.width * 0.12f
        drawArc(
            color, startAngle = -60f, sweepAngle = 300f, useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(inset, inset + size.height * 0.05f),
            size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
            style = stroke,
        )
        drawLine(
            color, start = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.04f),
            end = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.45f),
            strokeWidth = stroke.width, cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun RoundButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, shape = CircleShape, modifier = Modifier.size(64.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Text(label, fontSize = 28.sp) }
}

@Composable
private fun Toggle(label: String, on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(if (on) "On" else "Off", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text("e.g. Hall AC") }) },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FormatDialog(vm: RemoteViewModel, onFind: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("IR format") },
        text = {
            Column {
                Text("Your Daikins answered to Daikin216. Only change this if an AC doesn't respond.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Start)
                Spacer(Modifier.height(8.dp))
                DAIKIN_PROTOCOLS.forEach { proto ->
                    TextButton(onClick = { vm.setProtocol(proto.id); onDismiss() }) {
                        Text(proto.displayName + if (proto.id == vm.protocol.id) "  ✓" else "")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFind) { Text("Find by test-firing") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
