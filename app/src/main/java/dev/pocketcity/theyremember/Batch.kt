package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshInstancesResource
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Transform
import com.pico.spatial.core.math.Vector3

enum class Shape { BOX, ROD, CONE, BALL }

private fun unit(shape: Shape) =
    when (shape) {
        Shape.BOX -> MeshResource.createBox(Vector3(1f, 1f, 1f), 0f)
        Shape.ROD -> MeshResource.createCylinder(1f, 0.5f)
        Shape.CONE -> MeshResource.createCone(1f, 0.5f)
        Shape.BALL -> MeshResource.createSphere(0.5f)
    }

/**
 * Draws all the parts that share a shape and a material in one go. The city is thousands of boxes;
 * one entity each was too much for the headset.
 */
class Batch(private val name: String) {
    private class Group(val shape: Shape, val material: Material) {
        val parts = mutableListOf<Part>()
        var resource: MeshInstancesResource? = null
    }

    /** One drawn part, which can later be cut down or put back. */
    class Part internal constructor(
        internal val id: String, val x: Float, val y: Float, val z: Float,
        val sx: Float, val sy: Float, val sz: Float, internal val roll: Float,
    ) {
        internal var resource: MeshInstancesResource? = null

        private fun transform(y: Float, sx: Float, sy: Float, sz: Float) =
            Transform(Vector3(x, y, z), Quat(Vector3(0f, 0f, 1f), roll), Vector3(sx, sy, sz))

        internal fun whole() = transform(y, sx, sy, sz)

        /** Leaves only what is below [level]. */
        fun cut(level: Float) {
            val bottom = y - sy / 2
            val top = y + sy / 2
            val now = when {
                top <= level -> whole()
                bottom >= level -> transform(y, 0f, 0f, 0f)
                else -> transform((bottom + level) / 2, sx, level - bottom, sz)
            }
            resource?.update(id, now)
        }
    }

    private val groups = LinkedHashMap<Pair<Shape, Material>, Group>()
    private var count = 0

    fun add(
        shape: Shape, material: Material, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, roll: Float = 0f,
    ): Part {
        val part = Part("p${count++}", x, y, z, sx, sy, sz, roll)
        groups.getOrPut(shape to material) { Group(shape, material) }.parts.add(part)
        return part
    }

    fun box(material: Material, w: Float, h: Float, d: Float, x: Float, y: Float, z: Float, roll: Float = 0f) =
        add(Shape.BOX, material, x, y, z, w, h, d, roll)

    fun flush(parent: Entity) {
        groups.values.forEachIndexed { i, group ->
            val instances = group.parts.map { MeshInstancesResource.Instance(it.id, it.whole()) }
            val resource = MeshInstancesResource.create("$name$i", instances)
            val entity = ModelEntity(unit(group.shape), group.material)
            entity.components[ModelComponent::class.java]?.meshInstances = resource
            parent.addChild(entity)
            group.resource = resource
            group.parts.forEach { it.resource = resource }
        }
    }
}
