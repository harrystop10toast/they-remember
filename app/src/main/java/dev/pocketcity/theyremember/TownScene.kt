package dev.pocketcity.theyremember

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
class TownScene(private val sfx: Sfx) {
    val root = Entity()
    private val palette = Palette()
    private val random = Random(1)
    private val residents = ResidentId.entries.associateWith { ResidentView(it, palette) }

    private val roofs = HashMap<Building, Entity>()
    private val lamps = HashMap<Building, Pair<Entity, Entity>>() // lit and dark windows
    private val roofLift = HashMap<Building, Float>()
    private val sunLight = Entity()
    private val light = DirectionalLightComponent(Color4(1f, 0.97f, 0.92f, 1f), 2000f)
    private val sun = root.group()
    private val moon = root.group(0.30f, 0.55f, -0.30f)
    private val cloud = root.group(0.35f, 0.50f, 0.05f)
    private val standCake: Entity
    private val cake: Entity
    private val statue = root.group(Rules.STATUE_X, 0f, 0.20f)
    private val particles = Particles(root, palette)
    private val doors = HashMap<Building, Entity>()
    private val doorAngle = HashMap<Building, Float>()
    private val ghost = cakeModel(root.group())
    private var peeker: ResidentId? = null
    private val indoors = mutableSetOf<ResidentId>()
    private var rainSounding = false

    init {
        ground()
        Building.entries.forEach(::building)
        awnings()
        fountain()
        val stand = cakeStand()
        standCake = stand.second
        cake = cakeModel(root.group())
        cake.enabled = false
        newspaperAndMusicSpot()
        sky()
        statueModel()
        ghost.enabled = false
        touchable(stand.first, "stand", 0.10f, 0.11f, 0.10f, 0.05f)
        touchable(sun, "sun", 0.11f, 0.11f, 0.08f)
        touchable(cloud, "cloud", 0.19f, 0.11f, 0.11f)

        residents.values.forEach { root.addChild(it.root) }
        sunLight.components.set(light)
        root.addChild(sunLight)
    }

    private fun ground() {
        root.part(palette.box(1.20f, 0.03f, 0.80f), palette.lit(0x6FA352), y = -0.015f)
        root.part(palette.box(1.14f, 0.002f, 0.06f), palette.lit(0xCFC6B4), 0f, 0.001f, -0.095f) // sidewalk
        root.part(palette.box(1.10f, 0.002f, 0.14f), palette.lit(0xD9BE93), 0f, 0.001f, 0.12f) // plaza
        root.part(palette.rod(0.002f, 0.14f), palette.lit(0xD9BE93), 0f, 0.0015f, 0.12f)
    }

    private fun building(which: Building) {
        val (height, wallHex, roofHex, propHex) = when (which) {
            Building.BAKERY -> Look(0.16f, 0xF0D9A8, 0xB5562F, 0xC98A3C)
            Building.FLOWER_SHOP -> Look(0.14f, 0xCFE3C0, 0x4E8C62, 0xE86A9E)
            Building.CAFE -> Look(0.16f, 0xF2C4B4, 0x9C3B35, 0x7B4A2E)
            Building.LIBRARY -> Look(0.20f, 0xC9CFE8, 0x4A4F86, 0x3F77B5)
            Building.ROW_HOUSE -> Look(0.22f, 0xE9D27C, 0x6B5137, 0x8E5BB0)
        }
        val house = root.group(which.x, 0f, -0.24f)
        val wall = palette.lit(wallHex)
        val h = height - 0.025f
        house.part(palette.box(0.18f, 0.004f, 0.16f), palette.lit(0x9C7A55), y = 0.002f) // floor
        house.part(palette.box(0.18f, h, 0.008f), wall, 0f, h / 2, -0.076f)
        for (side in listOf(-0.086f, 0.086f)) house.part(palette.box(0.008f, h, 0.16f), wall, side, h / 2, 0f)
        for (side in listOf(-0.055f, 0.055f)) house.part(palette.box(0.070f, h, 0.008f), wall, side, h / 2, 0.076f)
        house.part(palette.box(0.040f, h - 0.075f, 0.008f), wall, 0f, (h + 0.075f) / 2, 0.076f) // lintel
        val door = house.group(-0.019f, 0f, 0.074f) // hinge on the left
        door.part(palette.box(0.038f, 0.073f, 0.006f), palette.lit(0x7A4F32), 0.019f, 0.037f, 0f)
        door.part(palette.ball(0.003f), palette.lit(0xF0C850), 0.030f, 0.036f, 0.005f)
        doors[which] = door

        // A counter or bed and one coloured prop, seen when the roof lifts.
        house.part(palette.box(0.09f, 0.028f, 0.035f), palette.lit(0xB98F62), -0.03f, 0.018f, -0.045f)
        house.part(palette.box(0.028f, 0.028f, 0.028f), palette.lit(propHex), 0.05f, 0.018f, -0.04f)

        val lit = house.group()
        val unlit = house.group()
        for (side in listOf(-0.055f, 0.055f)) {
            lit.part(palette.box(0.034f, 0.034f, 0.002f), palette.glow(0xFFD978), side, 0.06f, 0.081f)
            unlit.part(palette.box(0.034f, 0.034f, 0.002f), palette.lit(0x35475E), side, 0.06f, 0.081f)
        }
        if (height >= 0.2f) {
            for (side in listOf(-0.045f, 0.045f)) {
                lit.part(palette.box(0.03f, 0.03f, 0.002f), palette.glow(0xFFD978), side, 0.135f, 0.081f)
                unlit.part(palette.box(0.03f, 0.03f, 0.002f), palette.lit(0x35475E), side, 0.135f, 0.081f)
            }
        }
        lit.enabled = false
        lamps[which] = lit to unlit

        val roof = house.group(0f, h, 0f)
        roof.part(palette.box(0.20f, 0.015f, 0.175f), palette.lit(roofHex), y = 0.0075f)
        roof.part(palette.box(0.13f, 0.010f, 0.11f), palette.lit(roofHex), y = 0.020f)
        touchable(roof, "roof:${which.name}", 0.20f, 0.04f, 0.175f, 0.012f)
        roofs[which] = roof
        roofLift[which] = h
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
        on.part(palette.rod(0.018f, 0.026f), palette.lit(0xF6D7A0), y = 0.009f)
        on.part(palette.rod(0.006f, 0.027f), palette.lit(0xF28BB0), y = 0.021f)
        on.part(palette.ball(0.006f), palette.lit(0xC8202F), y = 0.028f)
        return on
    }

    private fun cakeStand(): Pair<Entity, Entity> {
        val stand = root.group(-0.50f, 0f, 0.32f)
        stand.part(palette.box(0.08f, 0.05f, 0.08f), palette.lit(0x9C7A55), y = 0.025f)
        return stand to cakeModel(stand.group(0f, 0.05f, 0f))
    }

    private fun newspaperAndMusicSpot() {
        root.part(palette.box(0.06f, 0.01f, 0.08f), palette.lit(0xF5F2E8), 0.50f, 0.006f, 0.32f)
        root.part(palette.box(0.045f, 0.002f, 0.010f), palette.lit(0x2A2A2A), 0.50f, 0.012f, 0.295f)
        root.part(palette.rod(0.003f, 0.03f), palette.lit(0x7A4F9A), Rules.MUSIC_X, 0.003f, Rules.MUSIC_Z)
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

    fun onEvent(event: WorldEvent, world: World) {
        val water = 0x6CC6F0
        when (event) {
            is WorldEvent.Splash -> {
                sfx.play(Sound.SPLASH)
                particles.burst(water, Rules.FOUNTAIN_X, 0.05f, Rules.FOUNTAIN_Z, 45, 0.16f, 0.36f)
            }
            is WorldEvent.Screamed -> sfx.play(Sound.SCREAM)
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
                particles.burst(0xCFC6B4, at.x, 0.01f, -0.155f, 8, 0.07f, 0.08f)
            }
        }
        if (peeker?.let { world[it].act != Act.HIDING } == true) peeker = null
        residents.forEach { (id, view) -> view.peeking = id == peeker }
        for ((which, door) in doors) {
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
        drawDoors(world, dt)
        drawWeather(world)
        particles.update(dt)
        residents.forEach { (id, view) -> view.draw(world[id], world, dt, random) }
        ghost.enabled = cakeGhost != null
        cakeGhost?.let { (x, y) -> ghost.at(x, y, Rules.HOLD_Z) }
        drawSky(world)

        val night = Clock.isNight(world.t)
        // Lights go off when anyone is hiding, and at night.
        val on = !night && world.residents.values.none { it.act == Act.HIDING }
        for ((_, pair) in lamps) {
            pair.first.enabled = on
            pair.second.enabled = !on
        }
        for ((which, roof) in roofs) {
            val base = roofLift.getValue(which)
            roof.at(0f, if (world.roof == which) base + 0.15f else base, 0f)
        }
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
        light.intensity = if (night) 250f else 2200f - 900f * warm
        // Light shines along -Z: tip it down, swinging with the sun.
        val swing = if (night) 0.6f else -x * 1.2f
        sunLight.components[TransformComponent::class.java]?.setQuaternion(
            Quat(Vector3(0f, 1f, 0f), swing) * Quat(Vector3(1f, 0f, 0f), -0.85f))
    }
}
