# Submission draft

Draft text for the Devpost form. Read it, make it yours, and check every claim on the day.

## Inspiration
Tabletop towns are lovely to look at. We wanted one that looks back, and holds a grudge.

## What it does
They Remember is a miniature town on your table. Six residents go about their day while you are the giant hand above them. Pick someone up, drop them in the fountain, make it rain, move the sun. The next morning they remember: the paper reports it, the victim screams at the sky and doors slam all down the street. A cake can win them back, and once they trust you, the same fountain becomes a diving contest.

## How we built it
Kotlin and the PICO Spatial SDK, in two modules. The rules live in a pure Kotlin module with no Android code, so they can be tested quickly and repeatably. The app module draws the town from primitives, synthesises its sounds and turns spatial pointer input into "god actions". State flows one way: touch, action, simulation, events, scene.

## AI tools and models
Claude Code with PICO CLI wrote the code, the dialogue and headlines, ran the tests and drove the emulator. No model runs inside the app.

## Track and categories
Native Spatial SDK. Best Use of Frontier Models; Best Use of Agentic Workflow.

## Future plans
Testing and tuning on a headset, hand-height play, more residents and more wishes.

## Video, under 3 minutes (from PLAN.md section 10)

| Time | Shot |
|---|---|
| 0:00 | Gus goes into the fountain. No introduction |
| 0:12 | Title. "They're tiny. They're busy. They remember." |
| 0:20 | A normal day: working, roof peek, Wren playing |
| 0:38 | Morning paper, then the scream, doors slam, silence |
| 1:00 | The cake. One door opens |
| 1:20 | Bex dives, score cards |
| 1:35 | Gus guards the fountain. Bonk |
| 1:48 | How Claude Code and PICO CLI built it |
| 2:15 | A perfect 10. Gus gives 5 and looks away |

## Only you can do these
- [ ] Play it yourself, and ideally watch someone new play it
- [ ] Make the GitHub repository public and attach the APK to a release
- [ ] Record, upload and link the video
- [ ] Join the Discord, create the PICO developer account, check eligibility and the rules
- [ ] Submit on Devpost
