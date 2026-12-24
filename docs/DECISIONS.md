# Decisions

## M1 (2026-12-24)

- **Lit surfaces:** `PhysicallyBasedMaterial.create(BlendingMode.OPAQUE)` works (Spatial SDK 6.3.4) with one directional light at 2000 lux. No `UnlitMaterial` fallback needed.
- **Cylinder arguments:** `MeshResource.createCylinder(height, radius)`, confirmed by screenshot.
- **GRAB_GAIN (tunable):** 1.0 -> 0.9. The hold line (z = 0.12) is nearer the player than the plane pointer positions are measured on, so at 1.0 the resident moved about 11% farther on screen than the pointer.
- **Resident rises on grab:** per 6.3 they lift to y = 0.18, so they sit above the pointer while held. Horizontally they follow it.
- **Emulator testing:** a screenshot taken during an injected drag seemed to cut that drag short (seen once, cause not proven). Capture after release when measuring.
- **Build:** JDK 21 (`JAVA_HOME=$(/usr/libexec/java_home -v 21)`).

## M1 gate status

- Screenshots before and after a tap and a drag: `docs/evidence/m1-*.png`
- 10 drags in a row, no stuck grab: `docs/evidence/m1-ten-drags.log`
- 2026-12-24: the user accepted the feel; minor adjustments are deferred to the final polish.

## M2 (2026-12-24)

No number from sections 5 to 7 was changed. Where the plan could be read two ways or contradicts itself:

1. **BOAT:** "not on guard while held" would make the boat impossible, so it counts if Gus was on guard when picked up.
2. **Bex and the fountain:** her own feelings never change from a drop, as victim or witness. Others who see her dropped still react.
3. **Rain at night:** nobody shelters after 22:00; they go home. A 20 s rain outlasts the 15 s night.
4. **Grabbing:** the hand is seen first, so someone who then screams or hides escapes the grab. A victim sent home cannot be picked up until 08:00.
5. **A day** runs from 06:00 to 06:00, so the night belongs to the day before it.
6. **Lone cake "once per day"** is per resident.
7. **Lost release over the fountain:** the resident is set down beside it, never dunked.
8. **Choices the plan leaves open:** evening positions, the order of Gus's rounds, and which neighbour is outdoors on odd hours (`Schedule.kt`).

Test note: `noOneGetsStuck` excuses someone who, during that night, was in the god's hand or busy with a cake.

M2 gate: `./gradlew :core:test` passes, and the user accepted the fountain story (2026-12-24).
