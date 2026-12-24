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
