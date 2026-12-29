package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3

fun rgb(hex: Int) = Color4(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, 1f)

/** Every mesh and material is built once and shared. */
class Palette {
    private val lit = HashMap<Int, PhysicallyBasedMaterial>()
    private val glow = HashMap<Int, UnlitMaterial>()
    private val boxes = HashMap<List<Float>, MeshResource>()
    private val balls = HashMap<Float, MeshResource>()
    private val rods = HashMap<Pair<Float, Float>, MeshResource>()
    private val cones = HashMap<Pair<Float, Float>, MeshResource>()

    fun cone(height: Float, radius: Float) = cones.getOrPut(height to radius) { MeshResource.createCone(height, radius) }

    fun lit(hex: Int): PhysicallyBasedMaterial = lit.getOrPut(hex) {
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(rgb(hex))
            setRoughness(0.75f)
            setMetallic(0f)
        }
    }

    private val glass = HashMap<Int, PhysicallyBasedMaterial>()

    /** Smoother than paint, for windows and towers. */
    fun glass(hex: Int): PhysicallyBasedMaterial = glass.getOrPut(hex) {
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(rgb(hex))
            setRoughness(0.2f)
            setMetallic(0.15f)
        }
    }

    /** Ignores the lights: windows, the sun. */
    fun glow(hex: Int): UnlitMaterial = glow.getOrPut(hex) {
        UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColor(rgb(hex)) }
    }

    private val veils = HashMap<Pair<Int, Float>, UnlitMaterial>()

    /** A see-through wash of one colour: shadows and pools of lamplight. */
    fun veil(hex: Int, alpha: Float): UnlitMaterial = veils.getOrPut(hex to alpha) {
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setBaseColor(Color4(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, alpha)) }
    }

    /** A box with properly rounded edges, for car bodies and people. */
    fun soft(w: Float, h: Float, d: Float) = softs.getOrPut(listOf(w, h, d)) {
        MeshResource.createBox(Vector3(w, h, d), minOf(w, h, d) * 0.42f)
    }

    private val softs = HashMap<List<Float>, MeshResource>()
    private val shiny = HashMap<Int, PhysicallyBasedMaterial>()

    /** Polished metal and car paint: it picks up the sun and the room. */
    fun metal(hex: Int): PhysicallyBasedMaterial = shiny.getOrPut(hex) {
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(rgb(hex))
            setRoughness(0.28f)
            setMetallic(0.55f)
        }
    }

    fun box(w: Float, h: Float, d: Float) = boxes.getOrPut(listOf(w, h, d)) {
        MeshResource.createBox(Vector3(w, h, d), minOf(w, h, d) * 0.15f)
    }

    fun ball(radius: Float) = balls.getOrPut(radius) { MeshResource.createSphere(radius) }

    fun rod(height: Float, radius: Float) = rods.getOrPut(height to radius) { MeshResource.createCylinder(height, radius) }
}

fun Entity.at(x: Float, y: Float, z: Float): Entity {
    components[TransformComponent::class.java]?.setPosition(Vector3(x, y, z))
    return this
}

fun Entity.scaled(x: Float, y: Float, z: Float): Entity {
    components[TransformComponent::class.java]?.setScaleVector(Vector3(x, y, z))
    return this
}

/** Turn about the up axis (yaw), then tip forward or back (pitch), in radians. */
fun Entity.turned(yaw: Float, pitch: Float = 0f): Entity {
    components[TransformComponent::class.java]?.setQuaternion(
        Quat(Vector3(0f, 1f, 0f), yaw) * Quat(Vector3(1f, 0f, 0f), pitch))
    return this
}

/** Lean to the side, in radians. */
fun Entity.rolled(roll: Float): Entity {
    components[TransformComponent::class.java]?.setQuaternion(Quat(Vector3(0f, 0f, 1f), roll))
    return this
}

fun Entity.part(mesh: MeshResource, material: Material, x: Float = 0f, y: Float = 0f, z: Float = 0f): Entity {
    val child = ModelEntity(mesh, material)
    addChild(child)
    return child.at(x, y, z)
}

fun Entity.group(x: Float = 0f, y: Float = 0f, z: Float = 0f): Entity {
    val child = Entity()
    addChild(child)
    return child.at(x, y, z)
}
