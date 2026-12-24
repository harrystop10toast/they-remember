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

## M3 (2026-12-24)

Gate evidence in `docs/evidence/`: `m3-morning.png`, `m3-evening.png`, `m3-night.png` (nothing clipped), `m3-five-minute-run.log` (same process, no crash), `m3-reopen.log` (one town after reopening five times).

- **The clock slows in an idle emulator.** After about 200 s without input the emulator drops its display to 1 Hz. The app then gets one frame a second and, because a step is capped at 0.1 s, game time runs ten times slower until the emulator is used again. It is not the app; the cap was left as it is.
- A tap beeps as a placeholder until the M4 sounds and bubbles.
- Drag checked in the new scene: Gus was picked up, let go over the fountain and splashed. Emulator input uses the square `pico-cli capture screenshot` view, not the `--spatial` one.
- Not yet seen on screen: lifted roofs, the dropped cake, the statue. The player has no control for sun, cloud, roof or cake until M4.

## M4 (2026-12-24)

- **Lines moved earlier than planned.** `lines.json` belongs to M6, but the story needs words to be judged. It holds 162 lines for the nine triggers M4 uses, in the final format; M6 adds the other six. "AAAH! THE HAND!" is in code.
- Windows are lit all day and go dark when anyone is hiding, so "lights go off" can be seen. At night they are dark.
- A bubble that has just appeared is not replaced by a lesser one for 2 s; before this, the HIDE line wiped each WARN line at once.
- Dev commands live in `app/src/devTools`; a normal build compiles an empty stand-in (`app/src/noDevTools`). Checked: the normal APK has no dev action and ignores the broadcast.
- **Emulator input quirk:** an injected tap or drag lands on whatever the gaze was on before it. Aim with a throwaway tap first.

Gate evidence: `docs/evidence/m4-story.mp4` (no sound) and `m4-story.log`, played with injected pointer input. Still open: the user watches it and says whether it is funny.

## M5: fountain comedy and art pass

- **Resident size changed (plan section 5).** Residents are drawn 1.5 times the first size (`PEOPLE` in `ResidentView.kt`), with a matching larger touch box, because faces could not be seen. Rules and positions are unchanged.
- Art is still built from code (boxes, balls, rods, cones). Nothing was downloaded, so there are no asset licences to record.
- Comic timing (plan 7.7): a 0.4 s hold before big reactions, 0.6 s of quiet after doors slam, and bubbles queued so one joke starts at a time.
- Bubbles are dark text on cream, and move above the score cards while cards are up.
- Core now exposes `gusOnGuard` and `heldFlips` for drawing. No rule changed.
- Dev commands `gus_guard`, `bonk`, `boat`, `dive_10` set up each result. They exist only in `-PdevTools=true` builds.

**Gate still open:** boat, dive and bonk were run through the dev commands, not by hand. The plain dunk was done with pointer input in the story run. Gus's miss and the retired umbrella have not been looked at. The user has not yet judged whether it is funny.

## M6 to M8

- The town is saved to `town.json` at 06:00, every 15 seconds, and when the app is paused or closed. Pressing Home did not pause the app in the emulator, hence the timer. A cake, a fall or a hiding spell is not saved.
- The guide and the clock share one front panel. While the guide is up it covers part of the front of the plaza.
- Restart asks first, with "No" where "Restart" was, so a double press is harmless.
- Icon drawn in code, layers made with `pico-cli project icon create`.
- `pico-cli perf live run`, emulator, 20 s: system renderer (SPR) 26 to 63 fps at first. After thinning the cobbles and lawn flowers it ran 45 to 64 fps, mostly about 60. These are emulator results, not headset results; app FPS was not reported.
- **Gates still open:** M6 (six wishes by hand), M7 (a new player finishes the guide), and M8 items in `SUBMISSION.md`.
