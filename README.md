# They Remember

A living miniature town on your table, for PICO OS 6. Six residents run their own lives. You are the giant hand: you never control them, only their world, and they remember what your hand did.

Built for the PICO Space Program (Native Spatial SDK track).

## Install

Needs a PICO OS 6 device or the PICO emulator (Spatial SDK 6.3), and JDK 21.

```bash
./gradlew :app:assembleDebug
pico-cli app install app/build/outputs/apk/debug/app-debug.apk --device "<ID>"
pico-cli app launch dev.pocketcity.theyremember --device "<ID>"
```

## Controls

| Do this | What happens |
|---|---|
| Tap a resident | They tell you what they are thinking |
| Drag a resident | Pick them up and move them. Let go to drop |
| Tap the cloud | Rain, for 20 seconds. Tap again to stop |
| Drag the sun sideways | Time moves on. It only goes forward |
| Drag the cake off its stand | Leave a cake in the street |
| Tap a roof | Peek inside |
| Tap the newspaper | Read The Daily Crumb. Tap again to fold it |

## Two-minute test path for judges

1. Tap someone.
2. Pick up Gus (blue cap) and drop him in the fountain.
3. Drag the sun to the right until night falls, and wait for morning.
4. Tap the folded paper by the fence.
5. Touch anyone. Watch what Gus does, and what everyone else does next.
6. Say sorry with a cake.
7. Pick up Bex, lift her high, shake her from side to side and drop her in the fountain.

Restart (front edge) starts a new town. The town is saved automatically.

## What is in it

- One action, four outcomes: the fountain gives a dunk, a welcome dive with score cards, an umbrella bonk or a dignified boat ride, depending on how you have treated people.
- Fear, trust and memories for each resident, warnings, hiding, apologies, six secret wishes and a statue.
- 270 lines of dialogue and a daily newspaper that only reports what happened.
- All art is built from boxes, balls, rods and cones in code. All sound is synthesised in code. No network, no permissions, nothing downloaded.

## AI use

No AI model runs inside the app: residents follow rules and memory. The code, dialogue, headlines and icon were written with Claude Code during development, using PICO CLI to build, install and test in the emulator.

## Tested and not tested

Tested: the rules, the saved-town round trip and the word counts by unit tests (`./gradlew :core:test`). In the emulator, with injected pointer input: the fountain story, the newspaper, saving and reopening, and Restart.

Set up with developer commands, not played by hand: the dive, bonk and boat, the statue, flowers and date.

Not tested: a real headset, sound by ear, all six wishes by hand, Gus missing or retiring, and a first-time player following the guide. On the emulator the system renderer ran at 45 to 64 fps, mostly about 60.

## Developer commands

Only in builds made with `-PdevTools=true`:

```bash
adb shell am broadcast -a dev.pocketcity.theyremember.DEV --es cmd state
```

Commands: `gus_fountain`, `next_morning`, `see_hand`, `drop_cake`, `gus_guard`, `bonk`, `boat`, `dive_10`, `festival`, `state`.

## Licence

Apache-2.0. See [LICENSE](LICENSE).
