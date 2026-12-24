package dev.pocketcity.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/** step(dt, actions) is the only way the town changes. */
class Simulation(private val random: Random) {
    val world = World()
    private var events = mutableListOf<WorldEvent>()
    private val pending = mutableListOf<WorldEvent>()
    internal val reactions = Reactions(world, pending)

    private var flips = FlipCounter(0f)
    private var grabX = 0f
    private var grabY = 0f
    private var highSeconds = 0f
    private var landing: Outcome? = null
    private var landingY = 0f
    private var landingFlips = 0
    private var cancelled = false
    private var takenFromGuard = false

    private var sunFrom: Float? = null
    private var flowerRain = 0f
    private var talked = false
    private var rainPair = false
    private val peeked = mutableSetOf<ResidentId>()
    private val dived = mutableSetOf<ResidentId>()
    private var boated = false
    private val putByCafe = mutableSetOf<ResidentId>()
    private var guarding = false
    private var dateToday = false
    private var rainLogged = false
    private var gatherLeft = 0f
    private var idleIn = Rules.IDLE_SECONDS

    fun step(dt: Float, actions: List<GodAction> = emptyList()): List<WorldEvent> {
        actions.forEach(::apply)
        advance(dt)
        reactions.update(dt)
        world.residents.values.forEach { update(it, dt) }
        updateRain(dt)
        updateRoof(dt)
        updateGuard()
        updateGather(dt)
        updateDate()
        updateIdle(dt)
        world.guide.update(dt)
        events = pending.toMutableList()
        pending.clear()
        return events
    }

    // ---- keeping ----

    fun snapshot() = Snapshot(
        t = world.t,
        residents = world.residents.values.map {
            SavedResident(
                it.id, it.trust, it.fear, it.memories.toList(), it.wishGranted, it.sentHomeUntil,
                it.body.x, it.body.z, it.inside)
        },
        affinity = world.affinity,
        statue = world.statue,
        gusGuardFrom = world.gusGuardFrom,
        gusRetired = world.gusRetired,
        gusBlocks = world.gusBlocks,
        umbrellaDropped = world.umbrellaDropped,
        grudges = world.grudges.map { it.copy(warned = it.warned && !reactions.warnPending) },
        // Only the last few days can still reach a newspaper.
        log = world.log.filter { it.t >= world.t - 72f },
        paper = world.paper,
        guide = world.guide.step,
        cakeOnStand = world.cakeOnStand || world.cake != null,
        peeked = peeked.toSet(),
        dived = dived.toSet(),
        boated = boated,
        putByCafe = putByCafe.toSet(),
        dateToday = dateToday,
        rainLogged = rainLogged,
    )

    /** Brings a new simulation back to a saved town. */
    fun restore(saved: Snapshot) {
        world.t = saved.t
        for (kept in saved.residents) {
            val who = world[kept.id]
            who.trust = kept.trust
            who.fear = kept.fear
            who.remembered.clear()
            who.remembered.addAll(kept.memories)
            who.wishGranted = kept.wishGranted
            who.sentHomeUntil = kept.sentHomeUntil
            // Nobody comes back standing in the fountain.
            val wet = Point(kept.x, kept.z).to(Point(Rules.FOUNTAIN_X, Rules.FOUNTAIN_Z)) < Rules.FOUNTAIN_RADIUS
            who.body.place(if (wet) Rules.BOUNCE_X else kept.x, kept.z)
            who.inside = kept.inside
        }
        world.affinity = saved.affinity
        world.statue = saved.statue
        world.gusGuardFrom = saved.gusGuardFrom
        world.gusRetired = saved.gusRetired
        world.gusBlocks = saved.gusBlocks
        world.umbrellaDropped = saved.umbrellaDropped
        world.grudges.clear()
        world.grudges.addAll(saved.grudges.map { it.copy() })
        world.log.clear()
        world.log.addAll(saved.log)
        world.paper = saved.paper
        world.guide.restore(saved.guide)
        world.cakeOnStand = saved.cakeOnStand
        peeked.addAll(saved.peeked)
        dived.addAll(saved.dived)
        boated = saved.boated
        putByCafe.addAll(saved.putByCafe)
        dateToday = saved.dateToday
        rainLogged = saved.rainLogged
    }

    // ---- the god ----

    private fun apply(action: GodAction) {
        when (action) {
            is GodAction.Tap -> {
                reactions.handSeen()
                world.guide.tapped()
                reactions.say(action.who, Dialogue.tapTrigger(world[action.who]))
            }
            is GodAction.Grab -> grab(world[action.who])
            is GodAction.Carry -> world.held?.let { id ->
                val body = world[id].body
                body.carry(action.dx, action.dy)
                flips.move(body.handX)
                world.heldFlips = flips.flips.coerceAtMost(Rules.MAX_FLIPS)
            }
            is GodAction.Release -> release(action.cancelled)
            GodAction.TapCloud -> {
                reactions.handSeen()
                if (world.raining) stopRain() else startRain()
            }
            GodAction.SunGrab -> {
                reactions.handSeen()
                sunFrom = world.hour
            }
            is GodAction.SunDrag -> dragSun(action.x)
            is GodAction.DropCake -> reactions.dropCake(action.x)
            is GodAction.TapRoof -> liftRoof(action.building)
            GodAction.TapPaper -> Unit // reading is not being seen
            GodAction.SkipGuide -> world.guide.skip()
        }
    }

    private fun grab(who: Resident) {
        if (world.held != null) return
        // Seeing the hand comes first: someone who screams or hides gets away.
        reactions.handSeen()
        val free = who.act == Act.ROUTINE || who.act == Act.LOOK_UP
        if (!free || who.inside || who.sentHomeUntil > world.t || reactions.warnPending) return
        takenFromGuard = who.id == ResidentId.GUS && guarding
        who.act = Act.HELD
        who.route.clear()
        who.body.grab()
        world.held = who.id
        flips = FlipCounter(who.body.x)
        world.heldFlips = 0
        grabX = who.body.x
        grabY = who.body.y
        highSeconds = 0f
        reactions.say(who.id, Trigger.PICKED_UP)
    }

    private fun release(wasCancelled: Boolean) {
        val id = world.held ?: return
        val who = world[id]
        world.held = null
        who.act = Act.FALLING
        cancelled = wasCancelled
        landing = null
        landingY = who.body.handY
        landingFlips = flips.flips.coerceAtMost(Rules.MAX_FLIPS)
        val x = who.body.handX
        var landX = x
        if (FountainRules.isOver(x)) {
            val side = if (x < 0f) -Rules.BOUNCE_X else Rules.BOUNCE_X
            if (wasCancelled) landX = side // put down gently, never dunked
            else {
                val outcome = FountainRules.decide(
                    id, who.trust, who.fear, guarding || takenFromGuard, world.gusBlocks)
                landing = outcome
                if (outcome == Outcome.BONK) {
                    landX = side
                    world.gusBlocks++
                    pending.add(WorldEvent.Bonk(id, world.gusBlocks))
                    reactions.log(NewsKind.BLOCKED, id)
                    reactions.say(id, Trigger.BLOCKED)
                } else {
                    if (outcome == Outcome.FOUNTAIN && guarding && world.gusBlocks >= Rules.MAX_BLOCKS) {
                        world.umbrellaDropped = true
                        pending.add(WorldEvent.GusMissed)
                    }
                    landX = Rules.FOUNTAIN_X
                }
            }
        }
        who.body.release(landX)
    }

    private fun landed(who: Resident) {
        who.act = Act.ROUTINE
        who.goal = null
        when (landing) {
            Outcome.FOUNTAIN -> reactions.dunk(who)
            Outcome.DIVE -> dive(who)
            Outcome.BOAT -> boat(who)
            Outcome.BONK -> Unit // no change in feelings
            null -> if (!cancelled) putDown(who)
        }
        landing = null
    }

    private fun putDown(who: Resident) {
        if (who.id == ResidentId.OLA && !who.wishGranted && highSeconds >= Rules.OLA_HIGH_SECONDS) {
            reactions.grant(who.id)
        } else if (who.trust >= Rules.GENTLE_TRUST_LINE) {
            who.feel(trustBy = Rules.GENTLE_TRUST)
            pending.add(WorldEvent.Waved(who.id))
        } else {
            who.feel(fearBy = Rules.GENTLE_FEAR)
        }
        reactions.memory(who, MemoryKind.PUT_DOWN)
        reactions.say(who.id, Trigger.PUT_DOWN)

        val x = abs(who.body.x)
        if (x >= Rules.BEX_MIN_X - 1e-4f && x <= Rules.BEX_MAX_X + 1e-4f) {
            putByCafe.add(who.id)
            if (putByCafe.size >= 2) reactions.grant(ResidentId.BEX)
        }
        val wren = world[ResidentId.WREN]
        val playing = wren !== who && wren.act == Act.ROUTINE && !wren.inside && !wren.sheltering &&
            world.hour >= 8f && world.hour < 17f &&
            Point(wren.body.x, wren.body.z).to(Point(Rules.MUSIC_X, Rules.MUSIC_Z)) < 0.02f
        if (playing && abs(who.body.x - Rules.MUSIC_X) <= Rules.WREN_RADIUS) reactions.grant(ResidentId.WREN)
    }

    private fun dive(who: Resident) {
        val score = FountainRules.score(landingY, landingFlips)
        val cards = FountainRules.judges(who.id, score) { id ->
            val judge = world[id]
            judge.act == Act.ROUTINE && !(judge.inside && Clock.isNight(world.t))
        }
        who.act = Act.DIVED
        who.actLeft = Rules.UNDERWATER_SECONDS
        if (dived.add(who.id)) who.feel(trustBy = Rules.DIVE_TRUST)
        reactions.memory(who, MemoryKind.DIVE)
        reactions.log(if (score == 10) NewsKind.PERFECT_DIVE else NewsKind.DIVE, who.id)
        pending.add(WorldEvent.Splash(who.id))
        pending.add(WorldEvent.Dive(who.id, score, landingFlips, cards))
        reactions.say(who.id, Trigger.DIVE)
        cards.forEach { reactions.say(it.judge, Trigger.SCORE) }
        world.guide.dived()
    }

    private fun boat(who: Resident) {
        who.act = Act.BOAT
        who.actLeft = Rules.BOAT_SECONDS
        if (!boated) who.feel(trustBy = Rules.BOAT_TRUST)
        boated = true
        reactions.log(NewsKind.BOAT, who.id)
        pending.add(WorldEvent.Boat)
    }

    private fun dragSun(x: Float) {
        val from = sunFrom ?: return
        if (Clock.isNight(world.t)) return
        val share = (x.coerceIn(Rules.SUN_MIN_X, Rules.SUN_MAX_X) - Rules.SUN_MIN_X) /
            (Rules.SUN_MAX_X - Rules.SUN_MIN_X)
        val wanted = Rules.MORNING_HOUR + share * (Rules.NIGHT_HOUR - Rules.MORNING_HOUR)
        if (wanted <= world.hour) return // forward only
        moveTo(Clock.at(world.day, Rules.MORNING_HOUR) + (wanted - Rules.MORNING_HOUR))
        if (from < Rules.SUNSET_BEFORE && wanted >= Rules.SUNSET_TARGET - 1e-3f &&
            world[ResidentId.GUS].fear < Rules.SCARED_FEAR
        ) reactions.grant(ResidentId.GUS)
    }

    private fun startRain() {
        world.rainLeft = Rules.RAIN_SECONDS
        flowerRain = 0f
        talked = false
        rainPair = false
        pending.add(WorldEvent.Rain(true))
        if (!rainLogged) reactions.log(NewsKind.RAIN)
        rainLogged = true
        world.residents.values.firstOrNull { it.act == Act.ROUTINE && !it.inside }
            ?.let { reactions.say(it.id, Trigger.RAIN) }
    }

    private fun stopRain() {
        world.rainLeft = 0f
        world.residents.values.forEach { it.sheltering = false }
        rainPair = false
        pending.add(WorldEvent.Rain(false))
    }

    private fun liftRoof(building: Building) {
        reactions.handSeen()
        world.roof = building
        world.roofLeft = Rules.ROOF_SECONDS
        for (who in world.residents.values) {
            val there = who.inside && abs(who.body.x - building.x) < 0.02f
            if (!there || Clock.isNight(world.t)) continue
            pending.add(WorldEvent.LookedUp(who.id))
            if (peeked.add(who.id)) {
                who.feel(fearBy = Rules.PEEK_FEAR)
                reactions.memory(who, MemoryKind.PEEK)
            }
        }
    }

    // ---- time ----

    private fun advance(dt: Float) {
        var left = dt
        while (left > 0f) {
            val perHour = Clock.secondsPerHour(world.t)
            val nextHour = floor(world.t) + 1f
            val needed = (nextHour - world.t) * perHour
            if (needed > left) {
                world.t += left / perHour
                return
            }
            left -= needed
            world.t = nextHour
            onHour()
        }
    }

    /** Jumps forward (the sun), still ringing every hour on the way. */
    private fun moveTo(target: Float) {
        while (floor(world.t) + 1f <= target) {
            world.t = floor(world.t) + 1f
            onHour()
        }
        world.t = maxOf(world.t, target)
    }

    private fun onHour() {
        when (world.hour) {
            Rules.MORNING_HOUR -> morning()
            Rules.PAPER_HOUR -> eight()
            Rules.NIGHT_HOUR -> {
                sunFrom = null
                world.guide.nightFell()
            }
        }
    }

    private fun morning() {
        world.residents.values.forEach { it.fear *= Rules.MORNING_FEAR_FACTOR }
        if (world.cake == null) world.cakeOnStand = true
        peeked.clear()
        dived.clear()
        putByCafe.clear()
        boated = false
        dateToday = false
        rainLogged = false
        world.gusBlocks = 0
        world.umbrellaDropped = false
    }

    private fun eight() {
        if (world.day >= 2) {
            val paper = News.compose(world.day, world.log, random)
            world.paper = paper
            pending.add(WorldEvent.PaperDelivered(paper))
        }
        world.grudges.filter { it.day == world.day - 1 }
            .forEach { reactions.say(it.victim, Trigger.MORNING_AFTER) }
        if (!world.statue && world.averageTrust() >= Rules.STATUE_TRUST) {
            world.statue = true
            gatherLeft = Rules.GATHER_SECONDS
            reactions.log(NewsKind.STATUE)
            pending.add(WorldEvent.StatueAppeared)
        }
    }

    // ---- residents ----

    private fun update(who: Resident, dt: Float) {
        when (who.act) {
            Act.HELD -> {
                who.body.step(dt)
                if (who.body.y >= Rules.OLA_HIGH_Y - 1e-4f) highSeconds += dt
                who.inside = false
                return
            }
            Act.FALLING -> {
                who.body.step(dt)
                if (!who.body.falling) landed(who)
                return
            }
            Act.DUNKED, Act.FIST, Act.BOAT, Act.DIVED, Act.SCREAM, Act.EATING, Act.LOOK_UP -> {
                who.actLeft -= dt
                if (who.actLeft <= 0f) finished(who)
                return
            }
            Act.ROUTINE, Act.HIDING, Act.PEEK, Act.TO_CAKE, Act.TO_SLICE -> Unit
        }
        walk(who, dt)
    }

    private fun finished(who: Resident) {
        when (who.act) {
            Act.DUNKED -> if (who.id == ResidentId.BEX) climbOut(who) else {
                who.act = Act.FIST
                who.actLeft = Rules.FIST_SECONDS
            }
            Act.EATING -> reactions.finishedEating(who)
            Act.SCREAM -> Unit // the warning ends it
            else -> if (who.act == Act.LOOK_UP) {
                who.act = Act.ROUTINE
                who.goal = null
            } else climbOut(who)
        }
    }

    private fun climbOut(who: Resident) {
        who.act = Act.ROUTINE
        who.goal = null
        who.body.place(Rules.BOUNCE_X, Rules.FOUNTAIN_Z)
    }

    private fun wanted(who: Resident): Spot {
        val id = who.id
        val cake = world.cake
        if (who.act == Act.TO_CAKE && cake != null) return Spot(cake.spot)
        if (who.act == Act.TO_SLICE) who.slice?.let { return Spot(it) }
        if (who.act == Act.HIDING || who.sentHomeUntil > world.t) return Schedule.home(id)
        val hour = world.hour
        val day = hour >= 6f && hour < 20f
        if (id == ResidentId.GUS && world.day == 1 && world.guide.wantsGus && day) {
            return Spot(Point(Rules.GUARD_X, 0.12f))
        }
        if (who.sheltering && !Clock.isNight(world.t)) {
            val shared = id == ResidentId.MINA || id == ResidentId.THEO
            return if (shared && rainPair) {
                val x = Rules.SHARED_AWNING_X + if (id == ResidentId.MINA) -0.03f else 0.03f
                Spot(Point(x, Rules.AWNING_Z))
            } else {
                val here = who.body.x
                val awning = listOf(Rules.SHARED_AWNING_X, Rules.CAFE_AWNING_X).minBy { abs(it - here) }
                Spot(Point(awning + (id.ordinal - 2) * 0.02f, Rules.AWNING_Z))
            }
        }
        if (gatherLeft > 0f) {
            return Spot(Point(Rules.STATUE_X + (id.ordinal - 2.5f) * 0.05f, 0.19f))
        }
        if (dateTime() && (id == ResidentId.MINA || id == ResidentId.THEO)) {
            return Spot(Point(if (id == ResidentId.MINA) -0.02f else 0.02f, Rules.DATE_Z))
        }
        if (id == ResidentId.GUS && guardHours()) return Spot(Point(Rules.GUARD_X, 0.12f))
        return Schedule.at(id, hour)
    }

    private fun walk(who: Resident, dt: Float) {
        val target = wanted(who)
        val here = Point(who.body.x, who.body.z)
        if (target != who.goal) {
            who.goal = target
            who.route.clear()
            if (here.to(target.point) > 1e-4f) {
                who.route.addAll(PathGraph.route(here, target.point))
                who.inside = false
            } else who.inside = target.inside
        }
        val hurry = who.act == Act.HIDING || who.sheltering || who.sentHomeUntil > world.t ||
            Clock.isNight(world.t)
        val speed = when {
            who.act == Act.TO_CAKE && reactions.apologising -> Rules.PEEKER_SPEED
            hurry -> Rules.RUN_SPEED
            else -> Rules.WALK_SPEED
        }
        var budget = speed * dt
        var x = here.x
        var z = here.z
        while (budget > 0f && who.route.isNotEmpty()) {
            val next = who.route.first()
            val d = Point(x, z).to(next)
            if (d <= budget) {
                x = next.x
                z = next.z
                budget -= d
                who.route.removeFirst()
            } else {
                x += (next.x - x) / d * budget
                z += (next.z - z) / d * budget
                budget = 0f
            }
        }
        who.body.place(x, z)
        if (who.route.isEmpty()) {
            who.inside = target.inside
            if (who.act == Act.TO_CAKE || who.act == Act.TO_SLICE) reactions.arrived(who)
        }
    }

    // ---- the town ----

    private fun awake(who: Resident) = !(who.inside && Clock.isNight(world.t))

    private fun updateRain(dt: Float) {
        if (!world.raining) return
        val mina = world[ResidentId.MINA]
        val theo = world[ResidentId.THEO]
        val pair = listOf(mina, theo)
        if (pair.all { it.act == Act.ROUTINE && awake(it) } && pair.any { !it.inside }) rainPair = true
        for (who in world.residents.values) {
            val joins = rainPair && who in pair
            if (who.act == Act.ROUTINE && (!who.inside || joins)) who.sheltering = true
        }
        val there = pair.all {
            it.act == Act.ROUTINE && it.sheltering && it.route.isEmpty() &&
                abs(it.body.x - Rules.SHARED_AWNING_X) < 0.05f && abs(it.body.z - Rules.AWNING_Z) < 1e-3f
        }
        if (there && rainPair && !talked) {
            talked = true
            world.affinity += Rules.SHELTER_AFFINITY
            pair.forEach { reactions.memory(it, MemoryKind.RAIN) }
            reactions.say(ResidentId.MINA, Trigger.RAIN)
            reactions.say(ResidentId.THEO, Trigger.RAIN)
            reactions.grant(ResidentId.MINA)
        }
        if (!Clock.isNight(world.t)) {
            flowerRain += dt
            if (flowerRain >= Rules.FLOWER_RAIN_SECONDS) reactions.grant(ResidentId.THEO)
        }
        world.rainLeft -= dt
        if (world.rainLeft <= 0f) stopRain()
    }

    private fun updateRoof(dt: Float) {
        if (world.roof == null) return
        world.roofLeft -= dt
        if (world.roofLeft <= 0f) world.roof = null
    }

    private fun guardHours(): Boolean {
        val from = world.gusGuardFrom ?: return false
        return !world.gusRetired && !world.umbrellaDropped && world.t >= from &&
            world.hour >= Rules.GUARD_FROM && world.hour < Rules.GUARD_TO
    }

    private fun updateGuard() {
        val gus = world[ResidentId.GUS]
        if (world.gusGuardFrom != null && !world.gusRetired && gus.trust >= Rules.GUARD_RETIRE_TRUST) {
            world.gusRetired = true
            pending.add(WorldEvent.GusRetired)
        }
        val now = guardHours() && gus.act == Act.ROUTINE && !gus.inside && !gus.sheltering &&
            gus.sentHomeUntil <= world.t
        if (now && !guarding) pending.add(WorldEvent.GusOnGuard)
        guarding = now
        world.gusOnGuard = now
    }

    private fun dateTime() =
        world.affinity >= Rules.DATE_AFFINITY && world.hour >= Rules.DATE_FROM && world.hour < Rules.DATE_TO

    /** The five seconds count once everyone able to come has arrived. */
    private fun updateGather(dt: Float) {
        if (gatherLeft <= 0f) return
        val coming = world.residents.values.filter { it.act == Act.ROUTINE && it.sentHomeUntil <= world.t }
        if (coming.all { it.route.isEmpty() }) gatherLeft -= dt
    }

    private fun updateDate() {
        if (dateToday || !dateTime()) return
        val pair = listOf(world[ResidentId.MINA], world[ResidentId.THEO])
        if (pair.all { it.act == Act.ROUTINE && it.route.isEmpty() && abs(it.body.z - Rules.DATE_Z) < 1e-3f }) {
            dateToday = true
            reactions.log(NewsKind.DATE, ResidentId.MINA)
            pending.add(WorldEvent.DateStarted)
        }
    }

    private fun updateIdle(dt: Float) {
        idleIn -= dt
        if (idleIn > 0f) return
        idleIn = Rules.IDLE_SECONDS
        val awake = world.residents.values.filter { it.act == Act.ROUTINE && !it.inside }
        if (awake.isNotEmpty()) reactions.say(awake[random.nextInt(awake.size)].id, Trigger.IDLE)
    }
}
