# IR Blaster — v1 Spec

Personal, ad-free Android remote for Daikin ACs using the phone's built-in IR blaster.

## Target
- Phone: vivo X200 FE (has IR blaster, transmit-only — no IR receive/learning).
- Native Kotlin + Jetpack Compose. Uses `ConsumerIrManager`.
- Sideloaded APK via `adb`. No Play Store, **no INTERNET permission**, no ads, no accounts.

## Protocols
- Port all Daikin AC protocols from IRremoteESP8266 (LGPL-2.1) to Kotlin.
- Primary: user's remote **ARC470A25** (expected: `DAIKIN` 280-bit family — verify against library source).
- Each protocol = one file; encoders verified bit-exact against IRremoteESP8266 unit-test vectors.
- Each protocol declares which features it supports; UI shows only those.

## Setup flow (Add AC)
1. Name the AC.
2. Brand: Daikin.
3. Optional: indoor model or remote ARC code → lookup table → protocol.
4. Known → send one test signal, user confirms. Unknown → test-fire each Daikin protocol; buttons "It responded" / "Try next". (No mic.)
5. Save profile.

## Profiles & state
- Multiple named AC profiles (all Daikin in the house). App opens to last-used.
- AC is one-way IR: app is source of truth. Every tap sends full state; state persisted per profile.
- "Sync" button re-sends current on-screen state.

## Remote screen controls (shown only if protocol supports)
Power, temp, mode (cool/heat/dry/fan/auto), fan speed, vertical/horizontal swing, turbo/powerful, eco, sleep, display light, on/off timer.

## Testing
- Automated: encoder output vs IRremoteESP8266 test vectors.
- Manual: user tests on real AC and reports.

## Later (not v1)
- Widget / Quick Settings tile.
- Other AC brands; TVs (smart TVs over Wi-Fi, dumb TVs via IR code DBs + test-fire). To be discussed after v1.

## Repo
Local git now; user will create the GitHub repo later, then push.
