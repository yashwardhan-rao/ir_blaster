package dev.irblaster.ac

enum class AcMode { AUTO, COOL, DRY, HEAT, FAN }

/** LOW..HIGH map onto Daikin's 5 fan steps. */
enum class FanSpeed { AUTO, QUIET, LOW, MED_LOW, MED, MED_HIGH, HIGH }

enum class Feature { SWING_V, SWING_H, POWERFUL, ECONO }

/** What the user wants the AC to be doing. The app is the source of truth. */
data class AcState(
    val power: Boolean = true,
    val mode: AcMode = AcMode.COOL,
    val tempC: Int = 24,
    val fan: FanSpeed = FanSpeed.AUTO,
    val swingV: Boolean = false,
    val swingH: Boolean = false,
    val powerful: Boolean = false,
    val econo: Boolean = false,
)
