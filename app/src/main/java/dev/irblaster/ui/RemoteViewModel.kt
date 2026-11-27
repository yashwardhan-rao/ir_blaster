package dev.irblaster.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.irblaster.ac.AcMode
import dev.irblaster.ac.AcProtocol
import dev.irblaster.ac.AcState
import dev.irblaster.ac.Daikin216
import dev.irblaster.ac.FanSpeed
import dev.irblaster.ac.protocolById
import dev.irblaster.data.AcProfile
import dev.irblaster.data.ProfileStore
import dev.irblaster.ir.ConsumerIrTransmitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    val ir = ConsumerIrTransmitter(app)
    private val store = ProfileStore(app)

    var profiles by mutableStateOf(store.load())
        private set
    var currentId by mutableStateOf(store.lastUsedId ?: profiles.firstOrNull()?.id)
        private set
    var status by mutableStateOf("")
        private set
    var sendCount by mutableStateOf(0)
        private set

    val current: AcProfile? get() = profiles.firstOrNull { it.id == currentId } ?: profiles.firstOrNull()
    val protocol: AcProtocol get() = current?.let { protocolById(it.protocolId) } ?: Daikin216

    /** Default format for new ACs: what test-fire confirmed, else Daikin216 (matched this house). */
    val defaultProtocolId: String get() = store.detectedProtocolId ?: Daikin216.id

    private val sendLock = Mutex()
    private var pendingSend: Job? = null

    init {
        if (profiles.isEmpty()) addAc("Bedroom AC", defaultProtocolId)
    }

    // ---- profiles ----

    fun addAc(name: String, protocolId: String) {
        val p = AcProfile(name = name.ifBlank { "AC ${profiles.size + 1}" }, protocolId = protocolId)
        persist(profiles + p)
        select(p.id)
    }

    fun select(id: String) { currentId = id; store.lastUsedId = id; status = "" }

    fun rename(name: String) = updateProfile { it.copy(name = name.ifBlank { it.name }) }

    fun setProtocol(id: String) {
        store.setDetectedProtocol(id)
        updateProfile { it.copy(protocolId = id, state = clampToProtocol(it.state, protocolById(id) ?: Daikin216)) }
    }

    fun deleteCurrent() {
        val c = current ?: return
        val rest = profiles.filterNot { it.id == c.id }
        persist(rest)
        if (rest.isEmpty()) addAc("Bedroom AC", defaultProtocolId) else select(rest.first().id)
    }

    private fun persist(list: List<AcProfile>) { profiles = list; store.save(list) }

    private fun updateProfile(f: (AcProfile) -> AcProfile) {
        val c = current ?: return
        persist(profiles.map { if (it.id == c.id) f(it) else it })
    }

    // ---- remote controls ----

    val state: AcState get() = current?.state ?: AcState()

    val tempRange: IntRange get() = protocol.minTemp.coerceAtLeast(16)..protocol.maxTemp.coerceAtMost(30)

    fun togglePower() = change(send = true) { it.copy(power = !it.power) }
    fun tempUp() = change { it.copy(tempC = (it.tempC + 1).coerceIn(tempRange)) }
    fun tempDown() = change { it.copy(tempC = (it.tempC - 1).coerceIn(tempRange)) }
    fun setMode(m: AcMode) = change { it.copy(mode = m) }
    fun setFan(f: FanSpeed) = change { it.copy(fan = f, powerful = if (f == FanSpeed.QUIET) false else it.powerful) }
    fun toggleSwingV() = change { it.copy(swingV = !it.swingV) }
    fun toggleSwingH() = change { it.copy(swingH = !it.swingH) }
    fun togglePowerful() = change {
        val on = !it.powerful
        it.copy(powerful = on, fan = if (on && it.fan == FanSpeed.QUIET) FanSpeed.AUTO else it.fan)
    }
    fun toggleEcono() = change { it.copy(econo = !it.econo) }

    /** Re-send exactly what's on screen, to force the AC back in line with the app. */
    fun sync() = transmit(state, debounceMs = 0)

    /**
     * Update state and save it. While the AC is off, setting changes are only stored
     * (sending them would switch nothing on, but would make the AC beep for no reason).
     */
    private fun change(send: Boolean = false, f: (AcState) -> AcState) {
        val next = clampToProtocol(f(state), protocol)
        updateProfile { it.copy(state = next) }
        if (send || next.power) transmit(next, debounceMs = if (send) 0 else 250)
        else status = "AC is off. Settings saved, sent when you power on."
    }

    private fun clampToProtocol(s: AcState, p: AcProtocol): AcState = s.copy(
        tempC = s.tempC.coerceIn(p.minTemp.coerceAtLeast(16), p.maxTemp.coerceAtMost(30)),
        mode = if (s.mode in p.modes) s.mode else p.modes.first(),
        fan = if (s.fan in p.fanSpeeds) s.fan else p.fanSpeeds.first(),
    )

    /** Debounced so rapid +/+/+ taps send one signal with the final temperature. */
    private fun transmit(s: AcState, debounceMs: Long) {
        pendingSend?.cancel()
        val p = protocol
        pendingSend = viewModelScope.launch(Dispatchers.Default) {
            if (debounceMs > 0) delay(debounceMs)
            sendLock.withLock {
                status = try {
                    ir.transmit(p.encode(s))
                    sendCount++
                    "Sent"
                } catch (e: Exception) {
                    "Couldn't send: ${e.message}"
                }
            }
        }
    }
}
