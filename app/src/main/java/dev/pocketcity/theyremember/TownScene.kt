package dev.pocketcity.theyremember

import android.content.Context
import android.util.Log
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import dev.pocketcity.core.Act
import dev.pocketcity.core.Building
import dev.pocketcity.core.CakeState
import dev.pocketcity.core.Clock
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Rules
import dev.pocketcity.core.World
import dev.pocketcity.core.WorldEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Draws the world of section 5. It reads the simulation's state and never changes it. */
class TownScene(context: Context, private val sfx: Sfx) {
    val root = Entity()
    private val palette = Palette()
    private val random = Random(1)
    private val residents = ResidentId.entries.associateWith { ResidentView(it, palette) }

    private val art = Art(root, palette)
    val comedy = Comedy(root, palette, sfx)
    private val rays: Entity
    private var sparkle = 0f
    private val sunLight = Entity()
    private val light = DirectionalLightComponent(Color4(1f, 0.97f, 0.92f, 1f), 2000f, true)
    private val fillLight = Entity()
    private val fill = DirectionalLightComponent(Color4(0.70f, 0.80f, 1f, 1f), 500f)
    private val sun = root.group()
    private val moon = root.group(0.30f, 0.55f, -0.30f)
    private val cloud = root.group(0.35f, 0.50f, 0.05f)
    private val standCake: Entity
    private val cake: Entity
    private val statue = root.group(Rules.STATUE_X, 0f, 0.20f)
    private val particles = Particles(root, palette)
    private val traffic = Traffic(root, palette, particles, sfx)
    val citizens = Citizens(root, palette, sfx).also { traffic.onCrash = it::crash }
    private val doorAngle = HashMap<Building, Float>()
    private val ghost: Entity by lazy { cakeModel(root.group()) }
    private var peeker: ResidentId? = null
    private val indoors = mutableSetOf<ResidentId>()
    private var rainSounding = false
    private var cricketing = false
    private var hopIn = 0f

    /** Called when a door slams, so that the jokes can wait a moment. */
    var onSlam: () -> Unit = {}

    private val god = God(root, palette, particles, sfx, citizens, traffic)

    /** The post office has been clicked. */
    var onPost: () -> Unit = {}

    private fun postOffice() {
        val office = root.group(POST_X, 0f, POST_Z)
        val brick = palette.lit(0xA8362C)
        val cream = palette.lit(0xE8DFC8)
        val dark = palette.lit(0x2E3338)
        office.part(palette.box(0.17f, 0.12f, 0.11f), brick, y = 0.06f)
        office.part(palette.box(0.182f, 0.012f, 0.122f), cream, y = 0.126f)
        office.part(palette.box(0.036f, 0.056f, 0.003f), dark, 0f, 0.028f, 0.056f)
        for (x in listOf(-0.055f, 0.055f)) office.part(palette.box(0.034f, 0.038f, 0.003f), palette.glass(0x5B7488), x, 0.038f, 0.056f)
        // An envelope for a sign.
        office.part(palette.box(0.070f, 0.040f, 0.003f), cream, 0f, 0.092f, 0.056f)
        office.part(palette.box(0.042f, 0.0035f, 0.002f), dark, -0.017f, 0.099f, 0.0585f).rolled(-0.50f)
        office.part(palette.box(0.042f, 0.0035f, 0.002f), dark, 0.017f, 0.099f, 0.0585f).rolled(0.50f)
        // The pillar box out front, and a flag on the roof.
        office.part(palette.rod(0.038f, 0.011f), palette.lit(0xC4211A), -0.065f, 0.019f, 0.078f)
        office.part(palette.box(0.012f, 0.0025f, 0.003f), dark, -0.065f, 0.030f, 0.089f)
        office.part(palette.rod(0.070f, 0.0018f), dark, 0.060f, 0.167f, 0f)
        office.part(palette.box(0.034f, 0.022f, 0.002f), palette.lit(0xC4211A), 0.078f, 0.190f, 0f)
        office.handle("post:0", 0.18f, 0.14f, 0.13f, 0.065f)
    }

    /** How much of each story house's roof is where it should be. */
    private val roofsUp = HashMap<Building, Float>()
    val builders = Builders(root, palette, particles, sfx, citizens)
    val emergencies = Emergencies(root, palette, particles, sfx, citizens, builders)
    val summons = Summons(root, palette, particles, sfx, citizens, traffic, god, builders, emergencies)
    val chain get() = god.chain
    val monument = Monument(context, root, palette, particles, sfx, citizens)

    fun touch(touch: Touch) {
        when (touch) {
            is Touch.Tap -> {
                val index = touch.name.substringAfter(':').toInt()
                when {
                    touch.name.startsWith("npc:") -> citizens.tap(index)
                    touch.name.startsWith("car:") -> sfx.play(Sound.HONK, 0.6f)
                    touch.name.startsWith("post:") -> onPost()
                    touch.name.startsWith("monument:") -> monument.tap()
                    touch.name.startsWith("ufo:") -> summons.shootDown()
                    touch.name.startsWith("rager:") -> citizens.calmRager()
                    touch.name.startsWith("truck:") || touch.name.startsWith("bus:") -> sfx.play(Sound.HONK, 0.6f)
                    else -> citizens.gossip(index, Building.entries[index].x)
                }
                Log.i(TAG, "touch ${touch.name}")
            }
            is Touch.Pick -> god.pick(touch.name)
            is Touch.Carry -> god.carry(touch.dx, touch.dy)
            is Touch.LetGo -> god.letGo(touch.cancelled)
            is Touch.Stir -> god.stir(touch.dx, touch.dy)
            Touch.StirEnd -> god.stirEnd()
        }
    }

    private val ring = root.group(Rules.FOUNTAIN_X, 0f, Rules.FOUNTAIN_Z)
    private val heart = root.group(0f, 0f, Rules.DATE_Z)
    private val blooms: Entity

    fun addTouchables(paper: Entity) = touchable(paper, "paper", 0.09f, 0.05f, 0.11f, 0.02f)

    /** Makes someone wave at the player. */
    fun beckon(who: ResidentId) {
        val view = residents.getValue(who)
        if (view.waveLeft <= -1f) view.waveLeft = 1.2f
    }

    fun showGuide(fountainRing: Boolean) {
        ring.enabled = fountainRing
    }

    init {
        for (i in 0 until 24) {
            val a = i * PI.toFloat() / 12f
            ring.part(palette.ball(0.006f), palette.glow(0xFFE24A), cos(a) * 0.092f, 0.008f, sin(a) * 0.092f)
        }
        ring.enabled = false
        val pink = palette.glow(0xFF5C8A)
        heart.part(palette.ball(0.009f), pink, -0.007f, 0.006f, 0f)
        heart.part(palette.ball(0.009f), pink, 0.007f, 0.006f, 0f)
        heart.part(palette.box(0.0135f, 0.0135f, 0.010f), pink, 0f, 0f, 0f).rolled(0.785f)
        heart.enabled = false
        // Theo's wish: the flower shop's boxes burst into bloom.
        blooms = root.group(Building.FLOWER_SHOP.x, 0f, -0.24f)
        val colours = listOf(0xFF4F8B, 0xFFD400, 0xB060F0, 0xFF7A30)
        for (x in listOf(-0.060f, 0.060f)) for (i in 0..5) {
            blooms.part(
                palette.ball(0.0085f), palette.lit(colours[(i + if (x > 0) 1 else 0) % 4]),
                x - 0.020f + i * 0.008f, 0.046f + (i % 2) * 0.008f, 0.090f)
        }
        blooms.enabled = false
        rays = sun.group()
        for (i in 0 until 10) {
            val a = i * 0.628f
            rays.part(palette.rod(0.022f, 0.004f), palette.glow(0xFFD44A), cos(a) * 0.052f, sin(a) * 0.052f, 0f)
                .rolled(a - 1.5708f)
        }
        sky()
        statueModel()
        val stand = cakeStand()
        standCake = stand.second
        cake = cakeModel(root.group())
        cake.enabled = false
        ghost.enabled = false
        touchable(stand.first, "stand", 0.10f, 0.11f, 0.10f, 0.05f)
        touchable(sun, "sun", 0.12f, 0.12f, 0.08f)
        touchable(cloud, "cloud", 0.19f, 0.11f, 0.11f)
        for ((which, house) in art.houses) touchable(house.roof, "roof:${which.name}", 0.20f, 0.06f, 0.175f, 0.025f)

        residents.values.forEach { root.addChild(it.root) }
        postOffice()
        traffic.onImpact = citizens::impact
        god.onStorm = builders::storm
        god.others = emergencies::loose
        citizens.onHydrant = { x, z -> god.blast(x, z, 0.14f, 0.8f, 1) }
        builders.add(art.city.blocks.map { block ->
            Builders.Site(block.x, block.z, block.height) { whole ->
                block.parts.forEach { it.cut(if (whole >= 1f) 10f else block.height * whole) }
            }
        })
        builders.add(art.houses.map { (which, house) ->
            Builders.Site(which.x, -0.24f, house.roofHeight) { whole -> roofsUp[which] = whole }
        })
        traffic.roofs = art.houses.map { (which, house) -> which.x to house.roofHeight + 0.022f }
        Building.entries.forEachIndexed { i, which ->
            val window = root.group(which.x, 0.098f, -0.156f)
            window.handle("gossip:$i", 0.15f, 0.036f, 0.012f)
        }
        sunLight.components.set(light)
        root.addChild(sunLight)
        fillLight.components.set(fill)
        fillLight.components[TransformComponent::class.java]?.setQuaternion(
            Quat(Vector3(0f, 1f, 0f), 2.3f) * Quat(Vector3(1f, 0f, 0f), -0.55f))
        root.addChild(fillLight)
    }

    private fun touchable(entity: Entity, name: String, w: Float, h: Float, d: Float, up: Float = 0f) {
        entity.setName(name)
        entity.components.set(
            CollisionComponent(
                collisionShape = listOf(
                    ShapeResource.createBox(Vector3(w, h, d)).offsetByTranslation(Vector3(0f, up, 0f))),
                physicsMaterial = PhysicsMaterialResource()))
        entity.components.set(InteractableComponent())
        entity.components.set(HoverEffectComponent())
    }

    private data class Look(val height: Float, val wall: Int, val roof: Int, val prop: Int)

    private fun awnings() {
        for ((x, width) in listOf(Rules.SHARED_AWNING_X to 0.30f, Rules.CAFE_AWNING_X to 0.16f)) {
            val stripes = (width / 0.03f).toInt()
            val each = width / stripes
            for (i in 0 until stripes) {
                root.part(
                    palette.box(each, 0.01f, 0.08f), palette.lit(if (i % 2 == 0) 0xE05A4F else 0xFBF3E3),
                    x - width / 2 + each * (i + 0.5f), 0.11f, -0.12f)
            }
        }
    }

    private fun fountain() {
        val stone = palette.lit(0xB9B4AA)
        val f = root.group(Rules.FOUNTAIN_X, 0f, Rules.FOUNTAIN_Z)
        f.part(palette.rod(0.040f, Rules.FOUNTAIN_RADIUS), stone, y = 0.020f)
        f.part(palette.rod(0.004f, 0.060f), palette.lit(0x55B4E6), y = 0.041f)
        f.part(palette.rod(0.035f, 0.008f), stone, y = 0.058f)
        f.part(palette.ball(0.012f), palette.lit(0x9FD8F5), y = 0.078f)
    }

    private fun cakeModel(on: Entity): Entity {
        on.part(palette.rod(0.004f, 0.036f), palette.lit(0xF4F0E6), y = 0.002f)
        on.part(palette.rod(0.020f, 0.029f), palette.lit(0xF6D7A0), y = 0.014f)
        on.part(palette.rod(0.004f, 0.0295f), palette.lit(0xC8506A), y = 0.015f)
        on.part(palette.rod(0.007f, 0.030f), palette.lit(0xFF9FC0), y = 0.027f)
        for (i in 0 until 7) {
            val a = i * 0.898f
            on.part(palette.ball(0.0045f), palette.lit(0xFFFFFF), cos(a) * 0.022f, 0.032f, sin(a) * 0.022f)
        }
        on.part(palette.ball(0.008f), palette.lit(0xD6202F), y = 0.037f)
        return on
    }

    private fun cakeStand(): Pair<Entity, Entity> {
        val stand = root.group(-0.50f, 0f, 0.32f)
        stand.part(palette.box(0.082f, 0.006f, 0.082f), palette.lit(0xFFF6E6), y = 0.052f)
        stand.part(palette.box(0.070f, 0.048f, 0.070f), palette.lit(0xB4773F), y = 0.024f)
        stand.part(palette.box(0.072f, 0.010f, 0.072f), palette.lit(0xE8554D), y = 0.040f)
        return stand to cakeModel(stand.group(0f, 0.055f, 0f))
    }

    private fun sky() {
        sun.part(palette.ball(0.035f), palette.glow(0xFFC83D))
        moon.part(palette.ball(0.028f), palette.glow(0xE8EEF8))
        val white = palette.lit(0xF7F9FC)
        cloud.part(palette.ball(0.045f), white, -0.045f, 0f, 0f)
        cloud.part(palette.ball(0.058f), white, 0f, 0.015f, 0f)
        cloud.part(palette.ball(0.042f), white, 0.050f, 0f, 0f)
        cloud.part(palette.ball(0.035f), white, 0.015f, -0.010f, 0.025f)
    }

    private fun statueModel() {
        val stone = palette.lit(0xD8D2C4)
        statue.part(palette.box(0.06f, 0.03f, 0.06f), stone, y = 0.015f)
        statue.part(palette.box(0.034f, 0.038f, 0.014f), stone, y = 0.050f) // palm
        for (i in 0..3) statue.part(palette.box(0.006f, 0.030f, 0.010f), stone, -0.0125f + i * 0.0083f, 0.083f, 0f)
        statue.part(palette.box(0.008f, 0.024f, 0.010f), stone, -0.023f, 0.055f, 0f) // thumb
        statue.enabled = false
    }

    fun sunX(world: World) = Rules.SUN_MIN_X + (world.hour - Rules.MORNING_HOUR) /
        (Rules.NIGHT_HOUR - Rules.MORNING_HOUR) * (Rules.SUN_MAX_X - Rules.SUN_MIN_X)

    private val later = mutableListOf<Pair<Float, () -> Unit>>()
    private var time = 0f

    fun onEvent(event: WorldEvent, world: World) {
        val water = 0x6CC6F0
        comedy.onEvent(event, residents)
        when (event) {
            is WorldEvent.Splash -> {
                sfx.play(Sound.SPLASH)
                particles.burst(water, Rules.FOUNTAIN_X, 0.05f, Rules.FOUNTAIN_Z, 45, 0.16f, 0.36f)
            }
            // Hold still for a beat before the big reaction.
            is WorldEvent.Screamed -> later.add(time + 0.4f to { sfx.play(Sound.SCREAM) })
            is WorldEvent.Bonk -> {
                val gus = world[ResidentId.GUS].body
                particles.burst(0xFFE27A, gus.x, 0.14f, gus.z, 18, 0.14f, 0.16f)
            }
            is WorldEvent.Dive -> {
                residents.getValue(event.who).cheerLeft = Rules.UNDERWATER_SECONDS + 1.6f
                if (event.score == 10) particles.burst(0xFFE27A, 0f, 0.16f, Rules.FOUNTAIN_Z, 40, 0.2f, 0.3f)
            }
            is WorldEvent.Peeked -> peeker = event.who
            is WorldEvent.CakeLanded -> {
                sfx.play(Sound.CHIME)
                particles.burst(0xF28BB0, event.x, 0.02f, Rules.HOLD_Z, 14, 0.1f, 0.18f)
            }
            is WorldEvent.CakeEaten -> {
                val who = world[event.who].body
                particles.burst(0xF6D7A0, who.x, 0.04f, who.z, 12, 0.08f, 0.15f)
                sfx.play(Sound.SPARKLE)
            }
            is WorldEvent.Slice -> sfx.play(Sound.CHOMP)
            is WorldEvent.Waved -> residents.getValue(event.who).waveLeft = 1.5f
            is WorldEvent.WishGranted -> {
                val who = world[event.who].body
                sfx.play(Sound.SPARKLE)
                particles.burst(0xFFE27A, who.x, who.y + 0.07f, who.z, 24, 0.08f, 0.2f)
            }
            else -> Unit
        }
    }

    /** Doors open to let someone in, slam behind a hider, and open a crack to peek. */
    private fun drawDoors(world: World, dt: Float) {
        for (who in world.residents.values) {
            val wasInside = who.id in indoors
            if (who.inside) indoors.add(who.id) else indoors.remove(who.id)
            if (who.inside && !wasInside && who.act == Act.HIDING) {
                val at = Building.entries.minBy { abs(it.x - who.body.x) }
                doorAngle[at] = 1.3f
                sfx.play(Sound.SLAM)
                onSlam()
                particles.burst(0xCFC6B4, at.x, 0.01f, -0.155f, 8, 0.07f, 0.08f)
            }
        }
        if (peeker?.let { world[it].act != Act.HIDING } == true) peeker = null
        residents.forEach { (id, view) -> view.peeking = id == peeker }
        for ((which, house) in art.houses) {
            val door = house.door
            val peeked = peeker?.let { abs(world[it].body.x - which.x) < 0.02f } == true
            val coming = world.residents.values.any {
                !it.inside && !it.body.held && it.goal?.inside == true &&
                    abs(it.body.x - which.x) < 0.02f && it.body.z < -0.09f
            }
            var angle = doorAngle[which] ?: 0f
            val want = if (peeked) 0.75f else if (coming) 1.3f else 0f
            val speed = if (want < angle) 9f else 4f // shutting is faster
            angle += (want - angle).coerceIn(-speed * dt, speed * dt)
            doorAngle[which] = angle
            door.turned(-angle)
        }
    }

    private fun drawWeather(world: World) {
        if (world.raining != rainSounding) {
            rainSounding = world.raining
            if (rainSounding) sfx.play(Sound.RAIN) else sfx.stop(Sound.RAIN)
        }
        if (world.raining) repeat(5) {
            particles.emit(0x8FC4EC, random.nextFloat() * 1.1f - 0.55f, 0.46f, random.nextFloat() * 0.42f - 0.14f,
                0f, -0.75f, 0f, 0f, 0.62f, 0.45f, 6f)
        }
        // Whoever was dunked drips all the way home.
        for (who in world.residents.values) {
            val dripping = who.act == Act.FIST ||
                who.sentHome(world.t) && !who.inside && !who.body.held && who.act != Act.DUNKED
            if (dripping && random.nextInt(4) == 0) particles.emit(0x6CC6F0,
                who.body.x + particles.spread(0.012f), who.body.y + 0.05f, who.body.z + 0.01f,
                0f, 0f, 0f, 0.5f, 0.5f, 0.8f)
        }
    }

    fun draw(world: World, dt: Float, cakeGhost: Pair<Float, Float>?) {
        time += dt
        later.filter { it.first <= time }.also { later.removeAll(it) }.forEach { it.second() }
        comedy.draw(world, dt)
        // The fountain never stops.
        sparkle += dt
        while (sparkle > 0.07f) {
            sparkle -= 0.07f
            particles.emit(0xA8E6FF, particles.spread(0.006f), 0.10f, Rules.FOUNTAIN_Z + particles.spread(0.006f),
                particles.spread(0.045f), 0.09f, particles.spread(0.045f), 0.5f, 0.45f, 0.7f)
        }
        rays.rolled(time * 0.25f)
        drawDoors(world, dt)
        drawWeather(world)
        traffic.update(dt)
        citizens.update(dt, particles)
        god.update(dt)
        builders.update(dt)
        emergencies.update(dt, world.raining)
        summons.update(dt)
        monument.update(dt)
        particles.update(dt)
        residents.forEach { (id, view) -> view.draw(world[id], world, dt, random, comedy.mark(id)) }
        drawShadows(world)
        ghost.enabled = cakeGhost != null
        cakeGhost?.let { (x, y) -> ghost.at(x, y, Rules.HOLD_Z) }
        drawSky(world)

        val night = Clock.isNight(world.t)
        // Lights go off when anyone is hiding, and at night.
        val on = !night && world.residents.values.none { it.act == Act.HIDING }
        for ((which, house) in art.houses) {
            house.lit.enabled = on
            house.dark.enabled = !on
            // A storm knocks the roof off to one side; the builders ease it back.
            val up = roofsUp[which] ?: 1f
            val off = 1f - up
            house.roof.at(off * 0.10f, house.roofHeight * up + if (world.roof == which) 0.15f else 0f, off * 0.05f)
                .rolled(off * -0.9f)
        }
        val dusk = night || world.hour >= 18f
        art.lampsOn.enabled = dusk
        art.lampsOff.enabled = !dusk
        art.laterLights.forEachIndexed { i, wave -> wave.enabled = night || world.hour >= 19f + i }
        standCake.enabled = world.cakeOnStand && cakeGhost == null
        val lying = world.cake
        cake.enabled = lying != null
        if (lying != null) {
            // It falls, then shrinks as it is eaten.
            val y = if (lying.state == CakeState.FALLING) 0.45f * lying.fallLeft else 0f
            val eater = world.residents.values.firstOrNull { it.act == Act.EATING }
            val size = if (eater == null) 1f else (0.45f + eater.actLeft / Rules.EAT_SECONDS * 0.55f)
            cake.at(lying.x, y, Rules.HOLD_Z).scaled(size, size, size)
        }
        statue.enabled = world.statue
        blooms.enabled = world[ResidentId.THEO].wishGranted
        ring.at(Rules.FOUNTAIN_X, 0.002f * sin(time * 6f), Rules.FOUNTAIN_Z)
        val mina = world[ResidentId.MINA].body
        val theo = world[ResidentId.THEO].body
        heart.enabled = world.affinity >= Rules.DATE_AFFINITY && world.hour >= Rules.DATE_FROM &&
            world.hour < Rules.DATE_TO && abs(mina.z - Rules.DATE_Z) < 0.01f && abs(theo.z - Rules.DATE_Z) < 0.01f
        heart.at(0f, 0.150f + 0.008f * sin(time * 3f), Rules.DATE_Z + 0.02f).scaled(2f, 2f, 2f)
        // A hop for every few steps, and crickets once it is dark.
        hopIn -= dt
        if (hopIn <= 0f && world.residents.values.any { !it.inside && it.goal?.point?.let { to -> abs(to.x - it.body.x) + abs(to.z - it.body.z) > 0.01f } == true }) {
            hopIn = 0.45f
            sfx.play(Sound.HOP, 0.25f)
        }
        if (night != cricketing) {
            cricketing = night
            if (night) sfx.play(Sound.CRICKETS, 0.5f) else sfx.stop(Sound.CRICKETS)
        }
    }

    private val shade = palette.veil(0x000000, 0.30f)
    private val shadows = mutableListOf<Entity>()

    /** A soft patch under everyone and everything that moves; it shrinks as they leave the ground. */
    private fun drawShadows(world: World) {
        var used = 0
        fun under(x: Float, y: Float, z: Float, w: Float, d: Float) {
            if (used == shadows.size) shadows.add(root.part(palette.rod(0.0006f, 0.5f), shade))
            val shadow = shadows[used++]
            val size = (1f - y * 2.5f).coerceIn(0.35f, 1f)
            shadow.enabled = true
            shadow.at(x, 0.0048f, z).scaled(w * size, 1f, d * size)
        }
        for (person in citizens.all()) under(person.x, person.y, person.z, 0.034f, 0.028f)
        for (car in traffic.all()) under(car.x, car.y, car.z, 0.110f, 0.052f)
        for (who in world.residents.values) if (!who.inside) under(who.body.x, who.body.y, who.body.z, 0.046f, 0.038f)
        for (i in used until shadows.size) shadows[i].enabled = false
    }

    private fun drawSky(world: World) {
        val night = Clock.isNight(world.t)
        val hour = world.hour
        val x = sunX(world)
        sun.enabled = !night
        if (!night) sun.at(x, 0.45f + 0.15f * cos(PI.toFloat() * x / 1.2f), -0.05f)
        moon.enabled = night
        cloud.at(0.35f, 0.50f + 0.006f * sin(world.t * 1.7f), 0.05f)

        // Warm at both ends of the day, white at noon, dim blue at night.
        val evening = ((hour - 16f) / 5f).coerceIn(0f, 1f)
        val morning = ((9f - hour) / 3f).coerceIn(0f, 1f)
        val warm = maxOf(evening, morning)
        light.color = if (night) Color4(0.45f, 0.55f, 1f, 1f) else Color4(1f, 0.97f - 0.35f * warm, 0.92f - 0.6f * warm, 1f)
        light.intensity = if (night) 110f else 1800f - 650f * warm
        fill.intensity = if (night) 60f else 320f - 160f * warm
        // Light shines along -Z: tip it down, swinging with the sun.
        val swing = if (night) 0.6f else -x * 1.2f
        sunLight.components[TransformComponent::class.java]?.setQuaternion(
            Quat(Vector3(0f, 1f, 0f), swing) * Quat(Vector3(1f, 0f, 0f), -0.85f))
    }
}

/** Where the post office stands, and where the newspaper flies from. */
const val POST_X = 0.88f
const val POST_Z = 0.14f
