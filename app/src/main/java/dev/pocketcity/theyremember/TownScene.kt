package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3

/** M1 throwaway scene: ground, fountain, one resident and one light. Draws only; no rules. */
class TownScene {
    val root = Entity()
    val resident = Entity()

    private val coats = listOf(Color4(0.15f, 0.35f, 0.85f, 1f), Color4(0.95f, 0.45f, 0.10f, 1f))
    private var coat = 0
    private val coatMaterial = lit(coats[0])

    init {
        val ground = ModelEntity(
            MeshResource.createBox(Vector3(1.20f, 0.03f, 0.80f), 0.01f), lit(Color4(0.35f, 0.55f, 0.28f, 1f)))
        ground.at(0f, -0.015f, 0f)
        root.addChild(ground)

        // createCylinder(height, radius)
        val fountain = ModelEntity(MeshResource.createCylinder(0.04f, 0.07f), lit(Color4(0.45f, 0.70f, 0.85f, 1f)))
        fountain.at(0f, 0.02f, 0.12f)
        root.addChild(fountain)

        buildResident()
        root.addChild(resident)

        val sun = Entity()
        sun.components.set(DirectionalLightComponent(Color4(1f, 0.97f, 0.92f, 1f), LIGHT_LUX))
        // Light shines along -Z: tip it down and slightly to the side.
        sun.components[TransformComponent::class.java]?.setQuaternion(
            Quat(Vector3(0f, 1f, 0f), 0.6f) * Quat(Vector3(1f, 0f, 0f), -0.8f))
        root.addChild(sun)
    }

    fun toggleCoat() {
        coat = (coat + 1) % coats.size
        coatMaterial.setBaseColor(coats[coat])
    }

    private fun buildResident() {
        val skin = lit(Color4(0.95f, 0.75f, 0.60f, 1f))
        val dark = lit(Color4(0.08f, 0.08f, 0.10f, 1f))
        fun part(mesh: MeshResource, material: PhysicallyBasedMaterial, x: Float, y: Float, z: Float) =
            resident.addChild(ModelEntity(mesh, material).apply { at(x, y, z) })

        part(MeshResource.createCylinder(0.024f, 0.012f), coatMaterial, 0f, 0.012f, 0f)
        part(MeshResource.createSphere(0.012f), coatMaterial, 0f, 0.024f, 0f)
        part(MeshResource.createSphere(0.012f), skin, 0f, 0.041f, 0f)
        part(MeshResource.createSphere(0.0022f), dark, -0.0045f, 0.043f, 0.0112f)
        part(MeshResource.createSphere(0.0022f), dark, 0.0045f, 0.043f, 0.0112f)
        part(MeshResource.createCylinder(0.005f, 0.011f), coatMaterial, 0f, 0.053f, 0f) // flat cap

        resident.setName("res:gus")
        resident.components.set(
            CollisionComponent(
                collisionShape = listOf(
                    ShapeResource.createBox(Vector3(0.045f, 0.065f, 0.045f))
                        .offsetByTranslation(Vector3(0f, 0.03f, 0f))),
                physicsMaterial = PhysicsMaterialResource()))
        resident.components.set(InteractableComponent())
        resident.components.set(HoverEffectComponent())
    }

    private fun lit(color: Color4) =
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(color)
            setRoughness(0.7f)
            setMetallic(0f)
        }

    companion object {
        private const val LIGHT_LUX = 2000f
    }
}

fun Entity.at(x: Float, y: Float, z: Float) {
    components[TransformComponent::class.java]?.setPosition(Vector3(x, y, z))
}
