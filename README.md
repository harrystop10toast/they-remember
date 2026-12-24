# They Remember

A tabletop town for PICO OS 6. You are a giant hand over six tiny residents, and they remember what you do to them.

Built for the PICO Spatial program with the Spatial SDK (Kotlin). It runs in the official PICO Emulator and has not been tried on a headset.

## Where it is now (about halfway)

| Milestone | State |
|---|---|
| M0 to M3: setup, risky parts, game rules, visible town | Done |
| M4: the fountain story (controls, animation, sound, bubbles) | Playable, still being tuned |
| M5: fountain comedy (umbrella guard, bonk, boat, dive, score cards) | Rules written and tested, not on screen |
| M6: full dialogue, newspaper, wishes, saving | Rules partly written, not on screen |
| M7 and M8: polish and submission | Not started |

## What the finished game should be

This is the plan, not what exists today.

You drop the grumpy postman in the fountain. The next morning the town newspaper reports it, he sees your hand, screams, and everyone runs indoors. You leave a cake to say sorry. One door opens.

After that the fountain becomes a running joke: the postman guards it with an umbrella, the fearless cafe owner dives from as high as you will lift her, and neighbours hold up score cards. Each of the six has a secret wish, two of them may end up on a date, and if the town comes to trust you it raises a statue of an open hand. The town is saved between sessions, so it still remembers you tomorrow.

## Build

JDK 21 and the Android SDK are needed.

```bash
./gradlew :core:test :app:assembleDebug
```

Developer commands are included only with `-PdevTools=true`.

## AI use

The residents run on rules and memory; no language model runs inside the app. The code and dialogue were written with Claude Code.
