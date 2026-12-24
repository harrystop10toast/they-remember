package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import kotlin.random.Random

/** Small pooled bits: splashes, drips, rain, crumbs, sparkles. */
class Particles(private val root: Entity, private val palette: Palette) {
    private class Bit(val entity: Entity, val color: Int) {
        var x = 0f
        var y = 0f
        var z = 0f
        var vx = 0f
        var vy = 0f
        var vz = 0f
        var gravity = 0f
        var life = 0f
    }

    private val live = mutableListOf<Bit>()
    private val free = HashMap<Int, ArrayDeque<Bit>>()
    private val random = Random(5)

    fun spread(amount: Float) = (random.nextFloat() - 0.5f) * 2f * amount

    fun emit(color: Int, x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float,
             gravity: Float, life: Float, size: Float, tall: Float = 1f) {
        val bit = free[color]?.removeLastOrNull() ?: Bit(
            ModelEntity(palette.box(0.006f, 0.006f, 0.006f), palette.glow(color)).also { root.addChild(it) }, color)
        bit.x = x; bit.y = y; bit.z = z
        bit.vx = vx; bit.vy = vy; bit.vz = vz
        bit.gravity = gravity
        bit.life = life
        bit.entity.enabled = true
        bit.entity.at(x, y, z).scaled(size, size * tall, size)
        live.add(bit)
    }

    fun burst(color: Int, x: Float, y: Float, z: Float, count: Int, speed: Float, up: Float) = repeat(count) {
        emit(color, x, y, z, spread(speed), up + spread(up * 0.4f), spread(speed), 0.9f, 0.8f, 1.2f)
    }

    fun update(dt: Float) {
        val each = live.iterator()
        while (each.hasNext()) {
            val bit = each.next()
            bit.life -= dt
            bit.vy -= bit.gravity * dt
            bit.x += bit.vx * dt
            bit.y += bit.vy * dt
            bit.z += bit.vz * dt
            if (bit.life <= 0f || bit.y < 0f) {
                bit.entity.enabled = false
                free.getOrPut(bit.color) { ArrayDeque() }.add(bit)
                each.remove()
            } else bit.entity.at(bit.x, bit.y, bit.z)
        }
    }
}
