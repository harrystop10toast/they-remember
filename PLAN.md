

**What it is:** a living miniature town on your table in PICO OS 6. Six residents run their own lives. You are the god: you never control them, only their world. They remember what your hand did.

**Contest:** Build with AI: PICO Space Program, Native Spatial SDK track. Deadline February 1, 2027. **Our submission date: January 28.**

**How to start:** put this file in an empty folder, open Claude Code there, and paste:

> Read PLAN.md completely. Follow section 0 at all times. Do Milestone 0 only, then stop and show me its gate results.

---

## 0. Working rules (always apply)

1. **Work one milestone at a time, in order.** Do not start the next until every gate item passes and the user says "next".
2. **Do not guess PICO APIs.** Section 3 lists API shapes seen in working code. For anything else, look it up in this order: PICO skills installed in the project, the `pico-dev-knowledge` MCP, the reference repos in section 11, then a compile test. If all fail, stop and report.
3. **Do not guess CLI flags.** Run `pico-cli <command> --help` first. The installed CLI wins over this file.
4. **Do not change game rules or numbers** in sections 5 to 7. If one seems wrong, say so and wait. Values marked *tunable* may be adjusted; log the change in `docs/DECISIONS.md`.
5. **Evidence, not claims.** "Works" means a passing test, a screenshot or a log line. A completed emulator input command does not prove the app reacted, so capture a screenshot after it.
6. **Out of scope:** items in section 9. Do not add them, even if easy.
7. **Three-strike rule:** if the same problem survives 3 different fixes, stop. Write the error, what was tried and 2 options, then ask.
8. Commit locally after each passing gate: `M<number>: <summary>`. Never push, publish or create an account without the user's yes.
9. No API keys, passwords or tokens in the code, the APK or the repo.
10. All text in the app, repo and submission is in English.

**Only the user can do these:** create the PICO developer, Devpost and Discord accounts; choose the PICO region; approve installs; create and publish the GitHub repo; upload the video; submit.

---

## 1. Fixed decisions

| Topic | Decision | Reason |
|---|---|---|
| Track | Native Spatial SDK, Kotlin | All text files, so an agent can edit everything |
| Container | One **Volumetric WindowContainer** | A bounded tabletop town. No Stage and no Full Space |
| Target | Official PICO Emulator | No headset needed |
| Modules | `:core` (pure Kotlin, no Android) and `:app` | Game rules can be tested without the emulator |
| Art | Primitives from code: box, sphere, cylinder | No asset licences or import problems |
| Resident "AI" | Rules + memory at runtime. Dialogue written by Claude during development and shipped as JSON | Works offline, never lags, no key inside the APK |
| Permissions | None | No network, microphone or hand-tracking permission |
| Sound | Synthesised in code with `AudioTrack` | No music licences |
| App name | They Remember | |
| Application ID | `dev.pocketcity.theyremember` | |
| Licence | Apache-2.0 | |

---

## 2. Machine requirements

Check these before installing anything. **If they are not met, stop and tell the user.**

- **Windows:** 10 or 11 (64-bit), 16 GB RAM, 32 GB free disk, Intel Core i5, NVIDIA GTX 1060 or better **with 8 GB VRAM**
- **Mac:** macOS 14+, 16 GB RAM, 32 GB free disk, M1 Pro or better. **Intel Macs are not supported**
- Keep about 12 GB of memory free while the emulator runs
- Node.js 20+, npm, Git
- JDK 17+ and Android SDK Platform 35

---

## 3. Known-good technical facts

These come from PICO's published plugin and sample code, plus one contest project whose README reports running on Emulator 6.3.0. They have **not** been compiled as part of writing this plan. Milestone 1 is where we prove them.

### Versions
Keep whatever `pico-cli project create` generates. Only if that build fails, compare with this reported working set: Spatial SDK BOM `6.3.4`, Kotlin `2.0.0`, AGP `8.8.0`, compileSdk `35`, ABI `arm64-v8a`. PICO Maven repo: `https://artifact.bytedance.com/repository/Volcengine`.

### API shapes
```kotlin
// App entry
class TownApplication : Application() {
    override fun onCreate() { super.onCreate(); launch(::mainApp) }  // com.pico.spatial.ui.foundation.dsl.launch
}
class LaunchActivity : SpatialLaunchActivity()                       // com.pico.spatial.ui.platform.stub
fun mainApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer { PicoTheme { TownVolume() } }
}

// Entities: com.pico.spatial.core.ecs / .ecs.resource / .math
MeshResource.createBox(Vector3(w, h, d), cornerRadius)   // full size in metres
MeshResource.createSphere(radius)
MeshResource.createCylinder(1f, 1f)                      // argument order: check before using other values
UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setBaseColor(Color4(r, g, b, a)); setOpacity(1f) }
ModelEntity(mesh, material)
parent.addChild(entity);  entity.enabled = false;  entity.setName("res:gus")
entity.components[TransformComponent::class.java]?.setPosition(Vector3(x, y, z))   // also setQuaternion, setScaleVector
DirectionalLightComponent(color4, lux)                   // shines along the entity's -Z axis

// Touchable = all of these on the same entity
entity.components.set(CollisionComponent(
    collisionShape = listOf(ShapeResource.createBox(Vector3(w, h, d))),
    physicsMaterial = PhysicsMaterialResource()))
entity.components.set(InteractableComponent())
entity.components.set(HoverEffectComponent())

// 3D view with Compose panels
SpatialView(
    modifier = Modifier.pointerInput(Unit) {
        detectSpatialPointerEvent(context, TargetEntity.any()) { pointers -> /* targetedEntity, x, y, pressed */ true }
    },
    initial = { content, attachments -> content.addEntity(root); attachments.entity("hud") },
    update = { _, _ -> },
    attachments = { AttachmentPanel(id = "hud") { /* SpatialUI */ } })
```

### Traps
- **Units:** entity positions are metres with +Y up and +Z towards the viewer. Pointer values are pixels with +Y **down**. Convert px to dp with `LocalDensity`, then dp to metres with `LocalPhysicalLengthConverter`, and flip Y. Never hardcode dp-to-metres.
- **One gesture detector per `pointerInput` block.** We use a single raw detector and tell taps from drags ourselves.
- **Component changes must run on the main thread.**
- **Clipping:** anything outside the volume is cut off.
- **Reuse:** build each mesh and material once, in `initial`. Never build in `update` or during recomposition.
- **Frame loop:** use `withFrameNanos` in a `LaunchedEffect`. If it throws "MonotonicFrameClock", fall back to a `delay(16)` loop.
- **Lost release:** a pointer can leave the volume with no release event. If nothing arrives for 3 s while holding, cancel the grab and put the resident down gently.
- **UI:** use `com.pico.spatial.ui.design` components and `PicoTheme`. Material and Material3 are forbidden. Copy the `resolutionStrategy` exclude block from the WelcomeSpace sample if the template lacks it.
- **Lights:** at most 3 dynamic lights.
- **Do not use** `adb shell input tap` on the volume. Use `pico-cli emulator input` (Emulator 6.3.0+).

---

## 4. File layout

Adapt folder names to the generated template, but keep these responsibilities.

```
core/src/main/kotlin/dev/pocketcity/core/
  Rules.kt        every number from sections 5 to 7, nothing hardcoded elsewhere
  Model.kt        Resident, Memory, World, GodAction, WorldEvent
  Clock.kt        time of day and day count
  PathGraph.kt    walking nodes and shortest path
  Schedule.kt     where each resident wants to be, by hour
  Reactions.kt    feelings, memories, warn, hide, apology, wishes, statue
  Simulation.kt   step(dtSeconds, actions): List<WorldEvent>
  FountainRules.kt  decides boat, dive, bonk or fountain (7.5)
  News.kt         daily event log and headline choice (7.6)
  Dialogue.kt     picks a line, avoids repeats
  Guide.kt        the 5 onboarding steps
  TapOrDrag.kt    raw pointer samples -> Tap / Drag / Release
core/src/test/kotlin/...
app/src/main/java/dev/pocketcity/theyremember/
  Main.kt  TownVolume.kt  TownScene.kt  ResidentView.kt  GodHand.kt
  Bubbles.kt  Hud.kt  Sfx.kt  Palette.kt  SaveStore.kt  DevReceiver.kt
app/src/main/assets/lines.json
app/src/main/assets/news.json
docs/DECISIONS.md  docs/evidence/  README.md  LICENSE
```

**One-way flow:** touch -> `GodAction` -> `Simulation.step` -> `WorldEvent` + new state -> scene draws. The scene never changes game state. `:core` never imports Android, Compose or PICO. The simulation takes a seeded `Random`, so tests are repeatable.

---

## 5. The town

Layout units are metres before fitting. Origin is the centre of the ground, y = 0 is the ground surface, +z faces the player.

**Volume:** 1600 x 1100 x 1200 dp (*tunable*), fixed world scale, no material background, base panel hidden. At start convert the volume to metres (W, H, D) and set
`rootScale = min(W / 1.30, H / 0.80, D / 0.90)`, with the ground at `y = -H/2 + 0.05 * H`.

| Thing | Centre (x, z) | Size (w x h x d) |
|---|---|---|
| Ground slab, top at y = 0 | (0, 0) | 1.20 x 0.03 x 0.80 |
| Bakery | (-0.48, -0.24) | 0.18 x 0.16 x 0.16 |
| Flower shop | (-0.24, -0.24) | 0.18 x 0.14 x 0.16 |
| Cafe | (0.00, -0.24) | 0.18 x 0.16 x 0.16 |
| Library | (0.24, -0.24) | 0.18 x 0.20 x 0.16 |
| Row house | (0.48, -0.24) | 0.18 x 0.22 x 0.16 |
| Fountain | (0.00, 0.12) | radius 0.07, height 0.04 |
| Shared awning (Bakery and Flower shop) | (-0.36, -0.12) | 0.30 x 0.01 x 0.08, at y = 0.11 |
| Cafe awning | (0.00, -0.12) | 0.16 x 0.01 x 0.08, at y = 0.11 |
| Wren's music spot | (0.30, 0.12) | marker radius 0.03 |
| Cake stand | (-0.50, 0.32) | 0.08 x 0.05 x 0.08 |
| Newspaper | (0.50, 0.32) | 0.06 x 0.01 x 0.08 folded |
| Cloud | (0.35, 0.05), y = 0.50 | about 0.18 wide, 4 spheres |
| Sun | on an arc, see 6.3 | radius 0.035 |
| Statue (hidden at first) | (-0.24, 0.12) | 0.06 x 0.12 x 0.06 |

Roofs are separate entities, so they can lift. Buildings have simple interiors: floor, bed or counter, one coloured prop. Residents are 0.055 tall: a body made from a cylinder and a sphere, sphere head, two eyes and one unique hat or prop. They have no legs; walking is a small hop.

**Walking graph:** a door node at (building x, -0.15); a sidewalk node at (building x, -0.08), each joined to its neighbours and its door; plaza nodes at (-0.48, 0.12), (-0.24, 0.12), (-0.12, 0.12), (0, 0.24), (0.12, 0.12), (0.30, 0.12), (0.48, 0.12) and (0, 0.00). Join (-0.12, 0.12), (0, 0.24), (0.12, 0.12) and (0, 0.00) in a ring around the fountain. Join the others left to right, but never straight through the fountain. Join (-0.48, 0.12), (-0.24, 0.12), (0, 0.00), (0.30, 0.12) and (0.48, 0.12) to the nearest sidewalk node. Use shortest path. Speed: 0.08 per second walking, 0.20 running.

**Time:** a new game starts on day 1 at 10:00. From 06:00 to 22:00, 1 game hour = 7.5 real seconds. From 22:00 to 06:00, 4 times faster. A full day is 135 seconds.

---

## 6. Residents and god powers

### 6.1 Residents

All six are adults. Every trait is from 0 to 1.

| ID | Role | Home | Bravery | Look | Secret wish |
|---|---|---|---|---|---|
| mina | Shy baker | Bakery | 0.4 | Cream, baker's hat | Talk to Theo |
| theo | Gentle florist | Flower shop | 0.5 | Green, leaf on head | Rain for his flowers |
| gus | Grumpy postman | Row house | 0.2 | Blue, flat cap | For the day to end early |
| ola | Gossiping librarian | Library | 0.6 | Purple, round glasses | See the town from above |
| bex | Fearless cafe owner | Cafe | 0.9 | Red, apron | More customers |
| wren | Dreamy musician | Row house | 0.7 | Yellow, tiny guitar | An audience |

**Schedule:** 06:00 to 08:00 home. 08:00 to 17:00 at work: Mina, Theo, Ola and Bex swap between indoors and just outside their door every game hour; Gus walks door to door across the plaza; Wren plays at the music spot. 17:00 to 20:00 everyone is in the plaza or cafe. 20:00 to 22:00 walking home. 22:00 to 06:00 asleep at home.

**On day 1 at 10:00, Gus starts at plaza node (0.12, 0.12)** and stays within 0.15 of the fountain until guide step 2 is done.

**Feelings towards the god, per resident:** `trust` from -100 to 100 and `fear` from 0 to 100, both starting at 0 and always clamped. Each morning at 06:00, `fear = fear * 0.85`.

**Memories:** `Memory(kind, day, hour, aboutId, firstHand)`. Keep the newest 12 per resident, but never drop a FOUNTAIN, CAKE or WISH memory.

### 6.2 Reading the hand
- **Tap:** press and release with less than 12 dp of movement. **Drag:** anything more.
- "**The hand is seen**" means any tap or grab in the town, except touching the cake, its stand or the newspaper.

### 6.3 Powers

| Power | Input | Exact behaviour |
|---|---|---|
| **Pick up** | Drag a resident | They rise to y = 0.18 and glide to the line z = 0.12 over 0.3 s. Sideways drag moves x (-0.55 to 0.55). Vertical drag moves y (0.10 to 0.40). On release they fall in 0.35 s to the ground at that x, z = 0.12. **If \|x\| < 0.07 they are over the fountain, and 7.5 decides what happens** |
| **Rain** | Tap the cloud | Rain for 20 real seconds. Tap again to stop. Outdoor residents run to the nearest awning |
| **Sun** | Drag the sun sideways | x from -0.6 to 0.6 maps to 06:00 to 22:00; height y = 0.45 + 0.15 * cos(pi * x / 1.2). **Forward only**. At 22:00 night begins |
| **Cake** | Drag from the cake stand | Falls at the release x, z = 0.12. If \|x\| < 0.11, move it to x = 0.11 with the same sign (positive if x is 0). One cake at a time. The stand refills at 06:00, or immediately if someone is hiding |

**Peeking (not a power):** tap a roof to lift it 0.15 for 8 seconds. If an awake resident is inside, they look up; fear +5, at most once per resident per day.

The line z = 0.12 exists because the emulator's mouse has no reliable depth. This makes the fountain reachable with left and right movement only.

---

## 7. Reactions

### 7.1 The signature story (most important feature)

1. **FOUNTAIN.** A resident dropped in the fountain against their will (see the order in 7.5): fear +55, trust -30. Splash, 1.5 s underwater, they pop up dripping and shake a fist, then run home and stay until 08:00 the next day. Each awake resident outdoors within 0.35: fear +20, trust -8, and a second-hand memory. **Bex is the exception:** she just laughs, with no change.
2. **REMEMBER.** The next day from 08:00, the first time the hand is seen while a FOUNTAIN victim has fear >= 40, the victim points at the sky and screams.
3. **WARN.** One second later, everyone else gets `fear = max(fear, 45)`. **Everybody runs indoors, doors slam, lights go off.** This happens once per FOUNTAIN memory.
4. **HIDE.** Anyone with fear >= 40 hides when the hand is seen, for `20 * (1.5 - bravery)` real seconds. The timer pauses while a cake is on the ground.
5. **APOLOGY.** If a cake lands while anyone is hiding:
   - +3 s: the bravest hiding resident opens the door slightly and peeks
   - +7 s: they walk slowly (0.05 per second) to the cake
   - on arrival: they eat for 3 s; fear -35, trust +25
   - then they shout that it is safe; everyone else gets fear -25, trust +10, and hiding ends
   - the victim comes out **last**, 4 s after the others, takes a slice (trust +20) and looks up at the player for 2 s
   - everyone stores a CAKE memory

**Check of the numbers:** Gus 55 -> 46.75 overnight, so he still warns. After the cake he is at 21.75. The others go from 45 to 20. Everyone ends below 40, so hiding stops.

If a cake lands and nobody is hiding, the nearest outdoor resident eats it: trust +10, once per day.

### 7.2 Other reactions

- **Gentle put-down:** if trust >= 20, trust +2 and they wave. Otherwise fear +5.
- **Shelter talk:** Mina and Theo start with affinity 30. If both are under the same awning during rain, they talk and affinity rises by 12, once per rain. During rain, if both are awake, the outdoor one runs to the shared awning and the other steps outside to it. **At affinity >= 50 they have a date** at (0, 0.24) from 18:00 to 20:00 with a small heart above them.
- **Wishes** (once each; stores a WISH memory and plays a sparkle):

| Resident | Granted when | Effect |
|---|---|---|
| mina | First shelter talk with Theo | trust +20 |
| theo | Rain runs for 5 s during the day; his flower boxes bloom | trust +20 |
| gus | The sun is dragged to 20:00 or later, starting before 18:00, **while his fear is below 40** (so it cannot interrupt the fountain story) | trust +20 |
| ola | Held at y >= 0.30 for 3 s, then put down outside the fountain | trust +30, no fear |
| bex | 2 different residents are put down on the same day with 0.07 <= \|x\| <= 0.15 (the ground in front of the cafe) | trust +20 |
| wren | A resident is put down within 0.12 of the music spot while Wren plays | trust +20 |

- **Statue:** when the average trust of all six is >= 25, at the next 08:00 they gather for 5 s and a small statue of an open hand appears. It stays for good.

### 7.3 Dialogue: `lines.json`

Claude Code writes this in Milestone 6. Structure: `{ "gus": { "FOUNTAIN": ["...", "...", "..."] } }`

- 15 triggers: `IDLE, WISH_HINT, PICKED_UP, PUT_DOWN, FOUNTAIN, WITNESS, WARN, HIDE, CAKE, RAIN, WISH_GRANTED, MORNING_AFTER, BLOCKED, DIVE, SCORE`
- 6 residents x 15 triggers x 3 lines = **exactly 270 lines**
- At most 60 characters each. Family-friendly. No brands, real people or quotes from other works
- Each voice is distinct: Gus complains, Mina trails off, Theo talks to plants, Ola exaggerates, Bex dares you, Wren is poetic
- BLOCKED is said by whoever Gus just saved (Gus's own lines are for him as the guard). DIVE is said by the diver, SCORE by a judge
- Never repeat the same line twice in a row for one resident
- Tapping a resident shows WISH_HINT until the wish is granted, then a line about their latest memory
- At most 2 bubbles at once, 3.5 s each. WARN and CAKE take priority

### 7.4 Onboarding guide

One small panel at the front edge. It shows one step at a time, moves on when the step is done, and has a Skip button.

1. "Tap someone to hear what they think."
2. "Pick up Gus. Drop him in the fountain." (glowing ring on the fountain)
3. "Drag the sun across the sky to end the day."
4. "Good morning. Touch anyone." (appears at 08:00)
5. "They remember. Leave a cake to say sorry."

Then: "Bex wants a turn. Try the fountain, from high up!" This sets up the first dive (7.5), and Bex waves at the fountain. After that dive, or after 30 s: "The town is yours. Everyone has a secret wish." The panel fades after 6 s. The HUD shows only the day, the time and a small restart button that asks for confirmation.

**Order safety:** at step 3, dragging the sun cannot pass 22:00. Night then runs by itself. If the player ignores the guide, the simulation continues normally.

### 7.5 Fountain comedy

The fountain is the running joke of the game. **The same action gets a different result depending on how you have treated people.** When someone is released with |x| < 0.07, use the first rule that matches:

| Order | Result | Condition |
|---|---|---|
| 1 | **BOAT** | The person is Gus and he is on guard |
| 2 | **DIVE** | Their trust >= 25 and fear < 30 |
| 3 | **BONK** | Gus is on guard and has blocked fewer than 2 drops today |
| 4 | **FOUNTAIN** | Everything else (7.1) |

**Gus on guard.** Starts at the first 08:00 after an apology for a FOUNTAIN memory of his own. From 08:00 to 17:00 he stands at (0.12, 0.12) with an umbrella and glares upward, instead of doing his rounds. He is not on guard while hiding, held or indoors. He retires for good when his trust reaches 40, and hangs the umbrella on the fountain.

**BONK.** As the person falls, Gus jumps and swings the umbrella. *Boing.* They bounce to x = 0.12 (or -0.12 if released left of centre) and land safely with no change in feelings. The first block is proud, the second is tired. On the third try that day he misses, sighs and drops the umbrella, and rule 4 applies.

**BOAT.** Gus opens the umbrella upside down, lands in it and floats around the fountain once in 4 s, looking dignified. Trust +5, once per day. No fear.

**DIVE.** They *want* this. While held over the fountain they put on goggles and wave their arms, so the player can see it is welcome.
- `flips` = sideways direction changes while held, each after at least 0.05 of travel; count 2 at most
- `score = clamp(round(3 + 5 * (releaseY - 0.10) / 0.30 + flips), 3, 10)`
- They spin once per flip as they fall, splash, then pop up with arms raised. Trust +5, once per person per day
- Three judges hop to the fountain and lift score cards one at a time, 0.5 s apart: **Bex** gives score + 1 (10 at most), **Ola** gives the score, **Gus always gives 4**
- If the score is 10, Gus gives 5, looks away and says it was "fine". This is the best result in the game
- If a judge is the diver, asleep or hiding, use Mina, then Theo, then Wren, who give the score. With fewer than 3 people available, use whoever is there
- Cards stay up for 3 s, face the player, and use digits at least as tall as a resident's head

**Why it belongs:** higher and wilder throws score better, so the player uses real height and movement. Bex always has trust 25 or more and fear 10 after the apology, so every player can reach a dive in the first session.

### 7.6 The newspaper: *The Daily Crumb*

- Every day at 08:00 from day 2, a folded paper flies out of the row house door in an arc and lands at (0.50, 0.32). Yesterday's paper disappears
- **Tap it:** it floats up to (0, 0.30, 0.38), unfolds and shows a readable panel. Tap again, or wait 10 s, and it folds back. Reading does not count as the hand being seen, so on day 2 the player can read the headline **before** the scream
- It shows the name, the day number, one lead story, one smaller second story if there is one, and a footer joke
- Stories cover 06:00 yesterday to 06:00 today. Pick the lead by this priority, and the second story from the next different event:
  `STATUE, FOUNTAIN, APOLOGY, DATE, BOAT, PERFECT_DIVE, DIVE, BLOCKED, WISH, RAIN, CAKE, QUIET`
- `news.json`: 12 events x 3 headlines = **36 headlines**, 48 characters at most after filling in `{name}`, plus **12 footers**, 60 characters at most
- Tone: a very serious paper about very small events. Never mean. Examples to match, not to copy into every slot: "GIANT HAND ATTACKS POSTMAN", "HAND BRINGS CAKE. MOTIVE UNCLEAR.", "NOTHING HAPPENED. EXPERTS WORRIED."
- Headlines must be true: only report events that are in the log

### 7.7 How this earns points

Each criterion counts for 25%. Check every new idea against this table; if it does not help at least one row, leave it out.

| Criterion | What we show |
|---|---|
| Innovation & Creativity | One action, four outcomes, based on what residents remember. The town writes about the player |
| Spatial Experience Design | Holding people at real heights, throw height affects the score, lifting roofs, a paper that floats to you |
| Technical Implementation | Tested rules, no network, no lag, saves safely, correct SDK use |
| Polish & Presentation | Clear guide, comic timing, sound on every action, readable cards and paper |

**Comic timing** (*tunable*): hold still for 0.4 s before each big reaction, and leave 0.6 s of silence after the doors slam. Only one joke plays at a time; queue the others.

---

## 8. Milestones

### M0. Environment (target: December 28)
1. Check section 2. Report each item as pass or fail.
2. Show the user each command below and get approval before running it.
```bash
node --version && npm --version && git --version
npm install -g @picoxr/pico-cli --registry=https://registry.npmjs.org/
pico-cli --version
pico-cli setup --help
pico-cli setup --agent-tool claude-code --region <ASK_USER> --yes --format json
pico-cli doctor --format json
```
Region: `row` = rest of world, `us` = United States, `cn` = Chinese mainland. For Canada suggest `row`, and let the user confirm.

3. Create the project. `<ABS>` is the absolute path of a new subfolder named `they-remember`.
```bash
pico-cli project create --help
pico-cli project create --sdk-type spatial --name TheyRemember --package dev.pocketcity.theyremember --template volumetric --dir "<ABS>"
pico-cli project detect --help
pico-cli project configure --platform spatial --project "<ABS>" --agent-tool claude-code --yes --format json
```
4. Copy PLAN.md into the project. Tell the user to restart Claude Code **inside that folder** so the PICO skills load.
5. Read the SDK `major.minor` in the generated Gradle files, then:
```bash
pico-cli emulator doctor --format json
pico-cli emulator install --version <major.minor> -y
pico-cli emulator create --version <major.minor> -y
pico-cli emulator start --version <major.minor> --format json -y
pico-cli device list --format json
```
6. Build and run the untouched template.
```bash
./gradlew :app:assembleDebug          # Windows: gradlew.bat
pico-cli app install app/build/outputs/apk/debug/app-debug.apk --device "<ID>"
pico-cli app launch dev.pocketcity.theyremember --device "<ID>"
pico-cli capture screenshot --device "<ID>" --out docs/evidence/m0.png
```
If launch fails, retry with `--activity` and the activity name from the manifest.

**Gate:** `doctor` has no blocking error; the template is visible in `m0.png`; first commit made.
**User task:** create the GitHub repo and connect it at app.picospaceprogram.com, since starting a project earns points towards perks.

### M1. Prove the risky parts (December 31)
Build a throwaway test scene: the ground, a cylinder fountain, one resident, one `AttachmentPanel` reading "hello", one light.
1. Add `:core` and `TapOrDrag` with tests.
2. Tap changes the resident's colour. Drag moves them following 6.3.
3. Try `PhysicallyBasedMaterial` for lit surfaces. Look its constructor up; do not guess. If it is not working within one session, use `UnlitMaterial` and three hand-picked shades per object. Record the choice.
4. Play one synthesised beep.
5. Send input from the CLI, with coordinates read from a fresh screenshot:
```bash
pico-cli emulator input status --format json
pico-cli emulator input tap --source eye_hand --x 0.5 --y 0.5 --format json
pico-cli emulator input drag @./drag-path.json --source eye_hand --format json
```
`drag-path.json` holds 2 to 64 points: `[{"x":0.5,"y":0.7,"atMs":0},{"x":0.5,"y":0.3,"atMs":600}]`

**Gate:** screenshots before and after a tap and a drag; the resident stays under the pointer to within its own width (adjust one *tunable* `GRAB_GAIN`); 10 drags in a row with no stuck grab; the user confirms picking someone up **feels good**.
**If drag cannot work:** use tap to pick up, tap a spot to drop. Ask the user first.

### M2. The brain, no graphics (January 5)
Write all of `:core` from sections 5 to 7. Required tests:
- `fountainStory`: drop Gus on day 1; next morning at 08:00 the hand is seen; all six hide; a cake lands; all six have fear < 40, all have a CAKE memory, and Gus comes out last
- `gusFearSurvivesNight`: 55 becomes 46.75
- `warnHappensOncePerFountain`
- `rainTwiceLeadsToDate`: affinity 30 -> 42 -> 54
- `eachWishCanBeGrantedOnce`: all six
- `statueAppears`: all wishes plus one apology cake gives an average trust >= 25, even if all five others saw the fountain drop
- `sunNeverGoesBackwards`
- `fountainOrder`: all four results of 7.5, in the right priority
- `bexCanDiveAfterApology`: true whether or not she stood near the first drop
- `gusBlocksTwiceThenMisses`, and the count resets the next day
- `gusGuardsOnlyAfterApology`, and retires at trust 40
- `diveScores`: y 0.10 with 0 flips gives 3; y 0.40 with 2 flips gives 10; Gus gives 4, or 5 for a 10
- `newsIsTrue`: every headline matches a logged event, in priority order; a day with no events gives QUIET
- `readingPaperIsNotSeen`: opening the paper does not trigger the scream
- `pathsNeverCrossFountain`
- `noOneGetsStuck`: 20 simulated days with random actions over 50 seeds; every resident reaches home every night and all values stay in range
- `sameSeedSameResult`

**Gate:** `./gradlew :core:test` all green; a printed text log of the fountain story reads well to the user.

### M3. The town you can see (January 10)
Buildings, roofs, awnings, fountain, residents, walking, day and night light, all driven by `:core`. Residents bob while idle, turn to face their direction and glance at one another.
**Gate:** 3 screenshots (morning, evening, night); nothing clipped at the volume's edges; a 5-minute run with no crash; repeated opening does not duplicate the town.

### M4. The signature story (January 15)
All four powers, roof peeking, and the full 7.1 sequence with animation and sound. Add `DevReceiver` with commands `gus_fountain`, `next_morning`, `see_hand`, `drop_cake` and `state` (logs all feelings). It exists only when built with `-PdevTools=true`; the default is false.
**Gate:** the whole story is played **by hand** in the emulator and recorded; the user watches it and says whether it is funny. **Do not continue until it is.** This scene decides the project.

### M5. Fountain comedy (January 18)
Build 7.5: umbrella guard, bonk, boat, dive and score cards. Add dev commands `gus_guard`, `bonk`, `boat` and `dive_10`.
**Gate:** all four results done by hand in the emulator and recorded; score cards readable in a screenshot at the default distance; the signature story from M4 still works unchanged; the user laughs at least once.

### M6. Voices, newspaper, wishes and saving (January 22)
`lines.json`, `news.json`, bubbles, newspaper, wishes, date, statue. Save to a JSON file in `filesDir` with `org.json` at 06:00 and when the app stops; a damaged save starts a new game instead of crashing. The save includes the event log. Add tests: 270 lines, 36 headlines, 12 footers, length limits respected, no duplicates.
**Gate:** all six wishes granted by hand; closing and reopening keeps the day, feelings, statue and today's paper; the day 2 paper reports the fountain; the paper is readable in a screenshot.

### M7. Polish (January 25)
Onboarding, sound pass (hop, pop, splash, scream, door slam, umbrella boing, score ding, paper rustle, rain, sparkle, night crickets, all synthesised), sun colours, app icon, empty states.
**Gate:** someone who has never seen it finishes the 5 guide steps without help. Text is readable in a screenshot at the default distance. Frame pacing checked with `pico-cli perf --help` tools, with emulator results labelled as emulator results.

### M8. Submission (January 28)
See section 10.

**If we fall behind, cut in this order:** boat, statue, date, second news story, roof peeking, umbrella guard. If the guard is cut, skip rules 1 and 3 in 7.5. **Never cut** the fountain story, the dive, dialogue or onboarding.

---

## 9. Not in this version
Live AI calls, voice input, microphone, multiplayer, Stage or Full Space, room scanning, more residents or buildings, rival clubs, extra gifts, building tools, money, purchases, downloaded 3D models, languages other than English, Unity.

---

## 10. Submission checklist

- [ ] Clean build with dev tools off: `./gradlew clean :core:test :app:assembleDebug`
- [ ] Install that exact APK on a freshly created emulator and finish the guide
- [ ] APK attached to a GitHub release. **Do not change it until winners are announced**
- [ ] README: what it is, install steps, 2-minute test path for judges, controls, AI tools and models used, what was tested and what was not, licence
- [ ] Video **under 3 minutes**, public on YouTube, real emulator footage only, no copyrighted music
- [ ] Devpost form: inspiration, how it was built, AI tools and models, track, categories, future plans
- [ ] Categories: Best Use of Frontier Models and Best Use of Agentic Workflow. Both require PICO CLI with an AI agent **and an explanation of the AI use in the video**. Keep the Claude Code history, since organisers may ask for it
- [ ] Discord joined, PICO developer account created
- [ ] Eligibility checked by the user: 18 or older and living in an eligible place. Canada is eligible **except Quebec**
- [ ] Re-read the official rules on the day of submission

**Be accurate about AI:** residents run on rules and memory, and Claude wrote their dialogue during development. Do not say a language model runs inside the app.

**Video outline (2:30)**

| Time | Shot |
|---|---|
| 0:00 | Gus goes into the fountain. No introduction |
| 0:12 | Title. "They're tiny. They're busy. They remember." |
| 0:20 | A normal day: working, roof peek, Wren playing |
| 0:38 | Morning paper: the headline. Then the scream, doors slam, silence |
| 1:00 | The cake. One door opens |
| 1:20 | Bex dives. 9... 8... Gus: 4 |
| 1:35 | Next day: Gus guards the fountain. Bonk |
| 1:48 | How Claude Code and PICO CLI built it: plan, tests, emulator |
| 2:15 | A perfect 10. Gus gives 5 and looks away |

Emulator recording: check `pico-cli capture record start --help`, then use `--aspect 16:9 --no-cursor`, and finish with `pico-cli capture record stop`.

---

## 11. References

- Rules: https://pico-space-program.devpost.com/rules
- Resources: https://pico-space-program.devpost.com/resources
- PICO CLI guide for agents: https://github.com/Pico-Developer/PICO-Intelligent-Plugins/blob/main/docs/pico-cli-installation-guide.md
- PICO skills and API notes: https://github.com/Pico-Developer/PICO-Intelligent-Plugins (see `pico-spatial-agentic-tools/skills/spatial-sdk-guideline/reference`)
- Official sample: https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-WelcomeSpace
- Volumetric manifest example: https://github.com/theelectricfactory/ext-pico-vibelab-simon-says
- Another entry using the same split of `core` and `app`: https://github.com/demonjd2026-afk/headroom (Apache-2.0). **Learn the API usage; do not copy its code or design**
- Emulator requirements: https://developer.picoxr.com/document/spatial-toolkit/install-pico-emulator/