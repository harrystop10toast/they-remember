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
import dev.pocketcity.core.Resident
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Rules
import dev.pocketcity.core.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val SKIN = 0xF2C09A
private const val DARK = 0x16161C

/** One resident: a body, a head with two eyes and one hat or prop. They have no legs. */
class ResidentView(private val id: ResidentId, palette: Palette) {
    val root = Entity()
    private val figure: Entity
    private var lastX = Float.NaN
    private var lastZ = Float.NaN
    private var yaw = 0f
    private var phase = id.ordinal * 1.3f
    private var glanceLeft = 0f
    private var glanceYaw = 0f
    private var nextGlance = 2f + id.ordinal
    private val arm: Entity
    private val slice: Entity
    var waveLeft = 0f
    /** Set while this resident peeks round their own door. */
    var peeking = false

    init {
        root.setName("res:${id.name}")
        figure = root.group()
        val coat = palette.lit(
            when (id) {
                ResidentId.MINA -> 0xF3E3BE
                ResidentId.THEO -> 0x3E9B57
                ResidentId.GUS -> 0x2D63C8
                ResidentId.OLA -> 0x8458B8
                ResidentId.BEX -> 0xD0443C
                ResidentId.WREN -> 0xEFC02E
            })
        val dark = palette.lit(DARK)
        figure.part(palette.rod(0.024f, 0.012f), coat, y = 0.012f)
        figure.part(palette.ball(0.012f), coat, y = 0.024f)
        figure.part(palette.ball(0.012f), palette.lit(SKIN), y = 0.041f)
        figure.part(palette.ball(0.0022f), dark, -0.0045f, 0.043f, 0.0112f)
        figure.part(palette.ball(0.0022f), dark, 0.0045f, 0.043f, 0.0112f)
        when (id) {
            ResidentId.MINA -> { // baker's hat
                figure.part(palette.rod(0.008f, 0.008f), palette.lit(0xFFFFFF), y = 0.055f)
                figure.part(palette.ball(0.010f), palette.lit(0xFFFFFF), y = 0.061f)
            }
            ResidentId.THEO -> figure.part(palette.ball(0.008f), palette.lit(0x6FD06A), 0.003f, 0.055f, 0f)
                .scaled(1.6f, 0.4f, 0.8f) // leaf
            ResidentId.GUS -> { // flat cap
                figure.part(palette.rod(0.005f, 0.011f), coat, y = 0.053f)
                figure.part(palette.box(0.012f, 0.002f, 0.007f), dark, 0f, 0.051f, 0.011f)
            }
            ResidentId.OLA -> { // round glasses and a bun
                for (x in listOf(-0.0045f, 0.0045f)) {
                    figure.part(palette.rod(0.001f, 0.0042f), palette.lit(0xF4F4F4), x, 0.043f, 0.0108f)
                        .turned(0f, (PI / 2).toFloat())
                }
                figure.part(palette.box(0.018f, 0.0012f, 0.001f), dark, 0f, 0.043f, 0.0122f)
                figure.part(palette.ball(0.006f), dark, 0f, 0.054f, -0.004f)
            }
            ResidentId.BEX -> figure.part(palette.box(0.017f, 0.019f, 0.003f), palette.lit(0xFFF4E4), 0f, 0.016f, 0.012f)
            ResidentId.WREN -> { // tiny guitar
                figure.part(palette.ball(0.008f), palette.lit(0x8A5A2B), 0.004f, 0.018f, 0.014f).scaled(1f, 1f, 0.45f)
                figure.part(palette.box(0.003f, 0.018f, 0.003f), palette.lit(0x5A3A1B), -0.006f, 0.028f, 0.015f)
                figure.part(palette.rod(0.003f, 0.013f), palette.lit(0x7A4F9A), y = 0.053f)
            }
        }
        arm = figure.group(0.012f, 0.028f, 0f)
        arm.part(palette.rod(0.022f, 0.0032f), coat, y = 0.011f)
        arm.part(palette.ball(0.0045f), palette.lit(SKIN), y = 0.024f)
        arm.enabled = false
        slice = figure.part(palette.box(0.012f, 0.009f, 0.010f), palette.lit(0xF28BB0), 0f, 0.022f, 0.018f)
        slice.enabled = false
        root.components.set(
            CollisionComponent(
                collisionShape = listOf(
                    ShapeResource.createBox(Vector3(0.05f, 0.072f, 0.05f))
                        .offsetByTranslation(Vector3(0f, 0.033f, 0f))),
                physicsMaterial = PhysicsMaterialResource()))
        root.components.set(InteractableComponent())
        root.components.set(HoverEffectComponent())
    }

    fun draw(who: Resident, world: World, dt: Float, random: Random) {
        val body = who.body
        var x = body.x
        var z = body.z
        var y = body.y
        val atHome = who.inside
        // Indoors: hidden, unless the roof is off, in which case stand on the floor inside.
        val building = Building.entries.firstOrNull { atHome && abs(x - it.x) < 0.02f }
        val peekedAt = building != null && building == world.roof
        root.enabled = !atHome || peekedAt || peeking
        if (peeking && atHome) {
            x += 0.009f
            z = -0.158f
        }
        if (peekedAt) {
            z = -0.23f
            x += if (id == ResidentId.WREN) 0.03f else 0f
        }
        val moved = if (lastX.isNaN()) 0f else hypot(body.x - lastX, body.z - lastZ)
        val walking = moved > 1e-5f && !body.held && !body.falling
        phase += dt * if (walking) 16f else 3f

        var targetYaw = 0f // face the player
        var pitch = 0f
        var squash = 1f
        if (walking) {
            targetYaw = atan2(body.x - lastX, body.z - lastZ)
            y += abs(sin(phase)) * 0.008f // a small hop
        } else if (!body.held) {
            squash = 1f + sin(phase) * 0.025f // idle bob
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
            Act.HELD -> targetYaw = sin(phase * 3f) * 0.4f // wriggle
            Act.SCREAM, Act.LOOK_UP -> {
                targetYaw = 0f
                pitch = -0.5f // look up at the sky
                if (who.act == Act.SCREAM) x += sin(phase * 25f) * 0.002f
            }
            Act.DUNKED -> y = -0.02f
            Act.FIST -> x += sin(phase * 20f) * 0.003f
            else -> Unit
        }
        val turn = atan2(sin(targetYaw - yaw), kotlin.math.cos(targetYaw - yaw))
        yaw += turn * (dt * 10f).coerceAtMost(1f)

        waveLeft -= dt
        // The arm points at the sky, shakes a fist, or waves.
        val roll = when {
            who.act == Act.SCREAM -> -0.35f
            who.act == Act.FIST -> -0.6f + sin(phase * 14f) * 0.35f
            waveLeft > 0f -> -0.9f + sin(phase * 10f) * 0.4f
            else -> null
        }
        arm.enabled = roll != null
        if (roll != null) arm.rolled(roll)
        slice.enabled = who.act == Act.LOOK_UP
        if (who.act == Act.EATING) pitch = 0.25f + sin(phase * 9f) * 0.25f

        root.at(x, y, z)
        figure.turned(yaw, pitch).scaled(1f, squash, 1f)
        lastX = body.x
        lastZ = body.z
    }
}
