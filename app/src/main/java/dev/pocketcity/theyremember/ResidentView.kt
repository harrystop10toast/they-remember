package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import dev.pocketcity.core.Act
import dev.pocketcity.core.Building
import dev.pocketcity.core.FountainRules
import dev.pocketcity.core.Outcome
import dev.pocketcity.core.Resident
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val SKIN = 0xFFCFA3
private const val DARK = 0x1A1620
/** Residents are drawn half as big again as the plan's first size, so that faces can be seen. */
const val PEOPLE = 1.5f

/** Where a performance puts someone, instead of where the simulation has them. */
class Mark(val x: Float, val y: Float, val z: Float, val away: Boolean = false)

/** One resident: feet, body, a big head with a face, hands and one hat or prop. */
class ResidentView(private val id: ResidentId, palette: Palette) {
    val root = Entity()
    private val figure: Entity
    private val arms: List<Entity>
    private val hands: List<Entity>
    private val eyes: List<Entity>
    private val mouth: Entity
    private val gasp: Entity
    private val slice: Entity
    private val goggles: Entity
    private var lastX = Float.NaN
    private var lastZ = Float.NaN
    private var yaw = 0f
    private var spin = 0f
    private var phase = id.ordinal * 1.3f
    private var glanceLeft = 0f
    private var glanceYaw = 0f
    private var nextGlance = 2f + id.ordinal
    private var blinkIn = 1f + id.ordinal * 0.7f
    var waveLeft = 0f
    var cheerLeft = 0f
    var jumpLeft = 0f
    /** Set while this resident peeks round their own door. */
    var peeking = false

    init {
        root.setName("res:${id.name}")
        figure = root.group()
        val coat = palette.lit(
            when (id) {
                ResidentId.MINA -> 0xFFF0CF
                ResidentId.THEO -> 0x35A853
                ResidentId.GUS -> 0x2F6BE0
                ResidentId.OLA -> 0x9257D6
                ResidentId.BEX -> 0xE8423A
                ResidentId.WREN -> 0xFFC61A
            })
        val hair = palette.lit(
            when (id) {
                ResidentId.MINA -> 0x9A5B33
                ResidentId.THEO -> 0x5A3A22
                ResidentId.GUS -> 0x9A9AA5
                ResidentId.OLA -> 0x2B2130
                ResidentId.BEX -> 0x7A2618
                ResidentId.WREN -> 0x5B3A8C
            })
        val dark = palette.lit(DARK)
        val skin = palette.lit(SKIN)
        val white = palette.lit(0xFFFFFF)

        for (x in listOf(-0.0055f, 0.0055f)) figure.part(palette.ball(0.0048f), dark, x, 0.0030f, 0.0030f).scaled(1f, 0.65f, 1.35f)
        figure.part(palette.cone(0.026f, 0.0145f), coat, y = 0.017f)
        figure.part(palette.rod(0.018f, 0.0105f), coat, y = 0.019f)
        figure.part(palette.ball(0.0105f), coat, y = 0.028f)
        figure.part(palette.rod(0.003f, 0.0085f), white, y = 0.0355f)
        figure.part(palette.ball(0.0150f), skin, y = 0.049f)
        figure.part(palette.ball(0.0148f), hair, 0f, 0.054f, -0.0045f)

        eyes = listOf(-0.0056f, 0.0056f).map { x ->
            val eye = figure.group(x, 0.0505f, 0.0128f)
            eye.part(palette.ball(0.0038f), white).scaled(1f, 1.15f, 0.7f)
            eye.part(palette.ball(0.0024f), dark, 0f, -0.0002f, 0.0024f)
            eye.part(palette.ball(0.0008f), white, 0.0008f, 0.0010f, 0.0044f)
            eye
        }
        figure.part(palette.ball(0.0024f), skin, 0f, 0.0455f, 0.0150f)
        for (x in listOf(-0.0098f, 0.0098f)) figure.part(palette.ball(0.0030f), palette.lit(0xFF9A92), x, 0.0445f, 0.0110f).scaled(1f, 0.7f, 0.5f)
        mouth = figure.part(palette.box(0.0048f, 0.0013f, 0.0012f), palette.lit(0xD0605A), 0f, 0.0388f, 0.0134f)
        gasp = figure.part(palette.ball(0.0033f), dark, 0f, 0.0402f, 0.0135f)

        hands = listOf(-0.0150f, 0.0150f).map { x -> figure.part(palette.ball(0.0042f), skin, x, 0.018f, 0.002f) }
        arms = listOf(-0.0125f, 0.0125f).map { x ->
            val arm = figure.group(x, 0.029f, 0f)
            arm.part(palette.rod(0.022f, 0.0036f), coat, y = 0.011f)
            arm.part(palette.ball(0.0046f), skin, y = 0.025f)
            arm.enabled = false
            arm
        }

        when (id) {
            ResidentId.MINA -> { // baker's hat
                figure.part(palette.rod(0.009f, 0.0095f), white, y = 0.066f)
                figure.part(palette.ball(0.0125f), white, y = 0.073f).scaled(1.15f, 0.8f, 1.15f)
                figure.part(palette.box(0.016f, 0.016f, 0.003f), white, 0f, 0.019f, 0.0118f)
            }
            ResidentId.THEO -> { // leaves on his head
                for ((x, roll) in listOf(-0.006f to 0.5f, 0.006f to -0.5f)) {
                    figure.part(palette.ball(0.007f), palette.lit(0x7BE05A), x, 0.068f, 0f).scaled(1.5f, 0.45f, 0.9f).rolled(roll)
                }
                figure.part(palette.rod(0.008f, 0.0012f), palette.lit(0x3F8A2E), y = 0.065f)
                figure.part(palette.ball(0.0032f), palette.lit(0xFF7FA8), 0.0055f, 0.029f, 0.0100f)
            }
            ResidentId.GUS -> { // flat cap, moustache and satchel
                figure.part(palette.rod(0.007f, 0.0140f), coat, y = 0.0625f)
                figure.part(palette.box(0.015f, 0.003f, 0.009f), dark, 0f, 0.060f, 0.0145f)
                for (x in listOf(-0.0038f, 0.0038f)) figure.part(palette.ball(0.0034f), hair, x, 0.0425f, 0.0142f).scaled(1.3f, 0.6f, 0.6f)
                figure.part(palette.box(0.012f, 0.011f, 0.007f), palette.lit(0x9A5B2E), 0.0135f, 0.018f, 0.004f)
            }
            ResidentId.OLA -> { // round glasses and a bun
                for (x in listOf(-0.0056f, 0.0056f)) figure.part(
                    palette.rod(0.001f, 0.0052f), palette.glow(0xCFEFFF), x, 0.0505f, 0.0118f).turned(0f, (PI / 2).toFloat())
                figure.part(palette.box(0.0235f, 0.0012f, 0.0010f), dark, 0f, 0.0548f, 0.0150f)
                figure.part(palette.ball(0.0075f), hair, 0f, 0.066f, -0.006f)
            }
            ResidentId.BEX -> { // apron and a ponytail
                figure.part(palette.box(0.019f, 0.021f, 0.003f), palette.lit(0xFFF4E4), 0f, 0.018f, 0.0122f)
                figure.part(palette.ball(0.0070f), hair, 0.013f, 0.058f, -0.006f)
                figure.part(palette.ball(0.0050f), hair, 0.017f, 0.050f, -0.007f)
                figure.part(palette.rod(0.004f, 0.0050f), palette.lit(0xFFD24A), 0.011f, 0.062f, -0.004f)
            }
            ResidentId.WREN -> { // tiny guitar and a beret
                figure.part(palette.ball(0.0090f), palette.lit(0xB4702F), 0.005f, 0.018f, 0.0150f).scaled(1f, 1f, 0.45f)
                figure.part(palette.ball(0.0030f), dark, 0.005f, 0.018f, 0.0190f)
                figure.part(palette.box(0.0032f, 0.022f, 0.0030f), palette.lit(0x5A3A1B), -0.007f, 0.030f, 0.0165f).rolled(0.75f)
                figure.part(palette.ball(0.0140f), palette.lit(0x8E4FC0), 0.002f, 0.063f, -0.001f).scaled(1.1f, 0.42f, 1.1f)
                figure.part(palette.ball(0.0028f), palette.lit(0x8E4FC0), 0.002f, 0.070f, -0.001f)
            }
        }
        goggles = figure.group(0f, 0.0505f, 0.0150f)
        for (x in listOf(-0.0058f, 0.0058f)) {
            goggles.part(palette.rod(0.003f, 0.0054f), palette.lit(0xFFB020), x, 0f, 0f).turned(0f, (PI / 2).toFloat())
            goggles.part(palette.rod(0.004f, 0.0038f), palette.glow(0x66E0FF), x, 0f, 0.0004f).turned(0f, (PI / 2).toFloat())
        }
        goggles.part(palette.box(0.030f, 0.0022f, 0.0010f), dark, 0f, 0f, -0.001f)
        goggles.enabled = false
        slice = figure.part(palette.box(0.012f, 0.009f, 0.010f), palette.lit(0xF28BB0), 0f, 0.022f, 0.019f)
        slice.enabled = false
        gasp.enabled = false

        root.components.set(
            CollisionComponent(
                collisionShape = listOf(
                    ShapeResource.createBox(Vector3(0.062f, 0.115f, 0.062f))
                        .offsetByTranslation(Vector3(0f, 0.052f, 0f))),
                physicsMaterial = PhysicsMaterialResource()))
        root.components.set(InteractableComponent())
        root.components.set(HoverEffectComponent())
    }

    fun draw(who: Resident, world: World, dt: Float, random: Random, mark: Mark?) {
        val body = who.body
        var x = body.x
        var z = body.z
        var y = body.y
        val atHome = who.inside
        // Indoors: hidden, unless the roof is off, in which case stand on the floor inside.
        val building = Building.entries.firstOrNull { atHome && abs(x - it.x) < 0.02f }
        val peekedAt = building != null && building == world.roof
        root.enabled = mark != null || !atHome || peekedAt || peeking
        if (peeking && atHome) {
            x += 0.012f
            z = -0.152f
        }
        if (peekedAt) {
            z = -0.22f
            x += if (id == ResidentId.WREN) 0.04f else 0f
        }
        val moved = if (lastX.isNaN()) 0f else hypot(body.x - lastX, body.z - lastZ)
        val walking = mark == null && moved > 1e-5f && !body.held && !body.falling
        phase += dt * if (walking) 16f else 3f

        // Would this be a welcome dive?
        val keen = id != ResidentId.GUS || !world.gusOnGuard
        val dive = (body.held || body.falling) && keen && FountainRules.isOver(body.x) &&
            FountainRules.decide(id, who.trust, who.fear, world.gusOnGuard, world.gusBlocks) == Outcome.DIVE

        var targetYaw = 0f // face the player
        var pitch = 0f
        var squash = 1f
        if (walking) {
            targetYaw = atan2(body.x - lastX, body.z - lastZ)
            y += abs(sin(phase)) * 0.011f
            squash = 1f + abs(cos(phase)) * 0.06f
        } else if (!body.held) {
            squash = 1f + sin(phase) * 0.03f
            nextGlance -= dt
            if (nextGlance <= 0f) {
                nextGlance = 3f + random.nextFloat() * 4f
                val near = world.residents.values.filter {
                    it !== who && !it.inside && hypot(it.body.x - body.x, it.body.z - body.z) < 0.25f
                }
                if (near.isNotEmpty()) {
                    val other = near[random.nextInt(near.size)]
                    glanceYaw = atan2(other.body.x - body.x, other.body.z - body.z)
                    glanceLeft = 1.2f
                }
            }
            if (glanceLeft > 0f) {
                glanceLeft -= dt
                targetYaw = glanceYaw
            }
        }
        when (who.act) {
            Act.HELD -> targetYaw = if (dive) 0f else sin(phase * 3f) * 0.4f // wriggle
            Act.SCREAM, Act.LOOK_UP -> {
                targetYaw = 0f
                pitch = -0.45f
                if (who.act == Act.SCREAM) x += sin(phase * 25f) * 0.003f
            }
            Act.DUNKED, Act.DIVED -> y = -0.040f
            Act.FIST -> x += sin(phase * 20f) * 0.004f
            else -> Unit
        }
        if (who.act == Act.EATING) pitch = 0.22f + sin(phase * 9f) * 0.22f
        if (jumpLeft > 0f) {
            jumpLeft -= dt
            y += sin((jumpLeft / 0.7f).coerceIn(0f, 1f) * PI.toFloat()) * 0.07f
        }
        if (mark != null) {
            x = mark.x
            y = mark.y
            z = mark.z
            targetYaw = if (mark.away) 2.4f else 0f
        }
        val turn = atan2(sin(targetYaw - yaw), cos(targetYaw - yaw))
        yaw += turn * (dt * 10f).coerceAtMost(1f)
        // One spin for every shake, on the way down.
        spin = if (body.falling && dive) spin + dt / 0.35f * world.heldFlips * 2f * PI.toFloat() else 0f

        waveLeft -= dt
        cheerLeft -= dt
        val flap = sin(phase * 10f) * 0.4f
        // Each arm's lean from straight up, or null to hang by the side.
        val right = when {
            who.act == Act.SCREAM -> -0.30f
            who.act == Act.FIST -> -0.6f + sin(phase * 14f) * 0.35f
            dive || cheerLeft > 0f -> -0.55f + flap
            waveLeft > 0f -> -0.9f + flap
            else -> null
        }
        val left = when {
            who.act == Act.SCREAM -> 0.30f
            dive || cheerLeft > 0f -> 0.55f - flap
            else -> null
        }
        listOf(left, right).forEachIndexed { i, roll ->
            arms[i].enabled = roll != null
            hands[i].enabled = roll == null
            if (roll != null) arms[i].rolled(roll)
        }
        val shocked = who.act == Act.SCREAM || who.act == Act.HELD && !dive || who.act == Act.FALLING && !dive
        mouth.enabled = !shocked
        gasp.enabled = shocked
        goggles.enabled = dive
        slice.enabled = who.act == Act.LOOK_UP
        blinkIn -= dt
        if (blinkIn < -0.12f) blinkIn = 2f + random.nextFloat() * 3f
        val open = if (blinkIn < 0f) 0.12f else if (shocked) 1.35f else 1f
        eyes.forEach { it.scaled(1f, open, 1f) }

        root.at(x, y, z)
        figure.turned(yaw + spin, pitch).scaled(PEOPLE, PEOPLE * squash, PEOPLE)
        lastX = body.x
        lastZ = body.z
    }
}
