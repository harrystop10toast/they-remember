package dev.pocketcity.core

/** Section 7: feelings, memories, warning, hiding, the apology and wishes. */
internal class Reactions(private val world: World, private val events: MutableList<WorldEvent>) {
    /** The cake story while people are hiding (7.1, step 5). */
    private class Apology(val peeker: Resident, val victims: List<Resident>) {
        var time = 0f
        var peeked = false
        var walking = false
        var safe = false
    }

    private var apology: Apology? = null
    private var warnIn = -1f

    val warnPending get() = warnIn >= 0f
    val apologising get() = apology != null

    fun memory(who: Resident, kind: MemoryKind, about: ResidentId? = null, firstHand: Boolean = true) =
        who.remember(Memory(kind, world.day, world.hour, about, firstHand))

    fun log(kind: NewsKind, who: ResidentId? = null) = world.log.add(LogEntry(world.t, kind, who))

    fun say(who: ResidentId, trigger: Trigger) = events.add(WorldEvent.Say(who, trigger))

    fun grant(id: ResidentId) {
        val who = world[id]
        if (who.wishGranted) return
        who.wishGranted = true
        who.feel(trustBy = if (id == ResidentId.OLA) Rules.OLA_WISH_TRUST else Rules.WISH_TRUST)
        memory(who, MemoryKind.WISH)
        log(NewsKind.WISH, id)
        events.add(WorldEvent.WishGranted(id))
        say(id, Trigger.WISH_GRANTED)
    }

    /** Any tap or grab in the town, except the cake, its stand and the newspaper. */
    fun handSeen() {
        world.guide.handSeen(world.t)
        val screamer = world.grudges.firstOrNull { grudge ->
            !grudge.warned && world.t >= Clock.at(grudge.day + 1, Rules.PAPER_HOUR) &&
                world[grudge.victim].fear >= Rules.SCARED_FEAR
        }
        if (screamer != null) {
            screamer.warned = true
            warnIn = Rules.WARN_DELAY
            val victim = world[screamer.victim]
            victim.act = Act.SCREAM
            victim.actLeft = Rules.WARN_DELAY
            events.add(WorldEvent.Screamed(victim.id))
            return
        }
        world.residents.values.forEach(::hide)
    }

    private fun hide(who: Resident) {
        if (who.fear < Rules.SCARED_FEAR || who.act != Act.ROUTINE && who.act != Act.LOOK_UP) return
        who.act = Act.HIDING
        who.hideLeft = Rules.HIDE_BASE * (Rules.HIDE_BRAVERY - who.id.bravery)
        events.add(WorldEvent.Hid(who.id))
        say(who.id, Trigger.HIDE)
    }

    private fun warn() {
        events.add(WorldEvent.Warned)
        for (who in world.residents.values) {
            val screamed = who.act == Act.SCREAM
            if (screamed) who.act = Act.ROUTINE else who.fear = maxOf(who.fear, Rules.WARN_FEAR)
            if (!screamed) say(who.id, Trigger.WARN)
            hide(who)
        }
    }

    fun update(dt: Float) {
        if (warnIn >= 0f) {
            warnIn -= dt
            if (warnIn < 0f) warn()
        }
        // Hide timers wait while a cake is on the ground.
        if (world.cake == null) {
            for (who in world.residents.values) {
                if (who.act != Act.HIDING) continue
                who.hideLeft -= dt
                if (who.hideLeft <= 0f) comeOut(who)
            }
        }
        updateCake(dt)
    }

    private fun comeOut(who: Resident) {
        who.act = Act.ROUTINE
        who.goal = null
        events.add(WorldEvent.CameOut(who.id))
    }

    fun dropCake(x: Float) {
        if (!world.cakeOnStand || world.cake != null) return
        val away = if (kotlin.math.abs(x) < Rules.CAKE_MIN_X) {
            if (x < 0f) -Rules.CAKE_MIN_X else Rules.CAKE_MIN_X
        } else x.coerceIn(Rules.HOLD_MIN_X, Rules.HOLD_MAX_X)
        world.cake = Cake(away)
        world.cakeOnStand = false
    }

    private fun updateCake(dt: Float) {
        // The stand refills at once if someone is hiding and no cake is out.
        if (world.cake == null && world.residents.values.any { it.act == Act.HIDING }) world.cakeOnStand = true
        val cake = world.cake ?: return
        if (cake.state == CakeState.FALLING) {
            cake.fallLeft -= dt
            if (cake.fallLeft > 0f) return
            cake.state = CakeState.WAITING
            events.add(WorldEvent.CakeLanded(cake.x))
            world.guide.cakeLanded()
        }
        apology?.let { return updateApology(it, cake, dt) }
        if (cake.state != CakeState.WAITING) return
        if (!startApology()) giveToNearest(cake)
    }

    private fun startApology(): Boolean {
        val hiding = world.residents.values.filter { it.act == Act.HIDING }
        if (hiding.isEmpty()) return false
        val victims = world.grudges.map { world[it.victim] }.distinct()
        // The bravest hider goes first; a victim only if nobody else is hiding.
        val peeker = hiding.filter { it !in victims }.ifEmpty { hiding }.maxBy { it.id.bravery }
        apology = Apology(peeker, victims.filter { it !== peeker })
        world.cake?.state = CakeState.CLAIMED
        return true
    }

    private fun giveToNearest(cake: Cake) {
        val eater = world.residents.values
            .filter { it.act == Act.ROUTINE && !it.inside }
            .minByOrNull { Point(it.body.x, it.body.z).to(cake.spot) } ?: return
        cake.state = CakeState.CLAIMED
        eater.act = Act.TO_CAKE
        eater.goal = null
    }

    /** Called by the simulation when someone walking to the cake gets there. */
    fun arrived(who: Resident) {
        if (who.act == Act.TO_CAKE) {
            who.act = Act.EATING
            who.actLeft = Rules.EAT_SECONDS
        } else if (who.act == Act.TO_SLICE) {
            who.feel(trustBy = Rules.SLICE_TRUST)
            who.act = Act.LOOK_UP
            who.actLeft = Rules.LOOK_UP_SECONDS
            events.add(WorldEvent.Slice(who.id))
        }
    }

    /** Called when the three seconds of eating are over. */
    fun finishedEating(who: Resident) {
        who.act = Act.ROUTINE
        who.goal = null
        events.add(WorldEvent.CakeEaten(who.id))
        val story = apology
        if (story == null || story.peeker !== who) {
            // A cake nobody needed as an apology: once a day each.
            val today = who.memories.any { it.kind == MemoryKind.CAKE && it.day == world.day }
            if (!today) {
                who.feel(trustBy = Rules.LONE_CAKE_TRUST)
                memory(who, MemoryKind.CAKE)
            }
            log(NewsKind.CAKE, who.id)
            world.cake = null
            return
        }
        who.feel(Rules.EATER_FEAR, Rules.EATER_TRUST)
        say(who.id, Trigger.CAKE)
        for (other in world.residents.values) {
            if (other !== who) other.feel(Rules.SAFE_FEAR, Rules.SAFE_TRUST)
            memory(other, MemoryKind.CAKE, who.id)
            if (other.act == Act.HIDING && other !in story.victims) comeOut(other)
        }
        story.safe = true
        story.time = 0f
    }

    private fun updateApology(story: Apology, cake: Cake, dt: Float) {
        story.time += dt
        if (!story.safe) {
            if (!story.peeked && story.time >= Rules.PEEK_AT_SECONDS) {
                story.peeked = true
                events.add(WorldEvent.Peeked(story.peeker.id))
            }
            if (!story.walking && story.time >= Rules.WALK_AT_SECONDS) {
                story.walking = true
                story.peeker.act = Act.TO_CAKE
                story.peeker.goal = null
            }
        } else if (story.time >= Rules.VICTIM_DELAY) {
            for (victim in story.victims) {
                if (victim.act != Act.HIDING && victim.act != Act.ROUTINE) continue
                events.add(WorldEvent.CameOut(victim.id))
                victim.act = Act.TO_SLICE
                victim.slice = cake.spot
                victim.goal = null
                victim.sentHomeUntil = 0f
            }
            finishApology(story, cake)
        }
    }

    private fun finishApology(story: Apology, cake: Cake) {
        log(NewsKind.APOLOGY, story.peeker.id)
        if (world.grudges.any { it.victim == ResidentId.GUS } && !world.gusRetired) {
            val today = Clock.at(world.day, Rules.GUARD_FROM)
            world.gusGuardFrom = if (world.t < today) today else Clock.at(world.day + 1, Rules.GUARD_FROM)
        }
        world.grudges.clear()
        warnIn = -1f
        if (world.cake === cake) world.cake = null
        apology = null
    }

    /** 7.1 step 1: someone lands in the fountain against their will. */
    fun dunk(who: Resident) {
        events.add(WorldEvent.Splash(who.id))
        log(NewsKind.FOUNTAIN, who.id)
        who.act = Act.DUNKED
        who.actLeft = Rules.UNDERWATER_SECONDS
        // Bex just laughs: her own feelings never change.
        if (who.id == ResidentId.BEX) events.add(WorldEvent.Laughed(who.id))
        else {
            who.feel(Rules.DUNK_FEAR, Rules.DUNK_TRUST)
            memory(who, MemoryKind.FOUNTAIN, who.id)
            world.grudges.removeAll { it.victim == who.id }
            world.grudges.add(Grudge(who.id, world.day))
            who.sentHomeUntil = Clock.at(world.day + 1, Rules.PAPER_HOUR)
            say(who.id, Trigger.FOUNTAIN)
        }
        if (who.id == ResidentId.GUS) world.guide.gusDunked()

        val fountain = Point(Rules.FOUNTAIN_X, Rules.FOUNTAIN_Z)
        for (other in world.residents.values) {
            if (other === who || other.id == ResidentId.BEX) continue
            val asleep = other.inside && Clock.isNight(world.t)
            val near = Point(other.body.x, other.body.z).to(fountain) <= Rules.WITNESS_RADIUS
            if (asleep || other.inside || other.body.held || !near) continue
            other.feel(Rules.WITNESS_FEAR, Rules.WITNESS_TRUST)
            memory(other, MemoryKind.FOUNTAIN, who.id, firstHand = false)
            say(other.id, Trigger.WITNESS)
        }
    }
}
