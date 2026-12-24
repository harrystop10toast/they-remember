package dev.pocketcity.core

import kotlin.math.hypot

data class Point(val x: Float, val z: Float) {
    fun to(other: Point) = hypot(other.x - x, other.z - z)
}

/** Walking nodes of section 5 and shortest paths that stay out of the fountain. */
object PathGraph {
    private const val JOIN = 0.2f

    val nodes: List<Point>
    private val edges: List<Pair<Int, Int>>

    init {
        val points = mutableListOf<Point>()
        val links = mutableListOf<Pair<Int, Int>>()
        fun add(x: Float, z: Float): Int {
            points.add(Point(x, z))
            return points.lastIndex
        }
        val sidewalk = Building.entries.map { b ->
            val door = add(b.x, Rules.DOOR_Z)
            val walk = add(b.x, Rules.SIDEWALK_Z)
            links.add(door to walk)
            walk
        }
        sidewalk.zipWithNext().forEach { links.add(it) }

        val p1 = add(-0.48f, 0.12f)
        val p2 = add(-0.24f, 0.12f)
        val p3 = add(-0.12f, 0.12f)
        val p4 = add(0f, 0.24f)
        val p5 = add(0.12f, 0.12f)
        val p6 = add(0.30f, 0.12f)
        val p7 = add(0.48f, 0.12f)
        val p8 = add(0f, 0f)
        links.addAll(listOf(p3 to p4, p4 to p5, p5 to p8, p8 to p3))
        links.addAll(listOf(p1 to p2, p2 to p3, p5 to p6, p6 to p7))
        for (p in listOf(p1, p2, p8, p6, p7)) {
            links.add(p to sidewalk.minBy { points[p].to(points[it]) })
        }
        nodes = points
        edges = links
    }

    val segments: List<Pair<Point, Point>> get() = edges.map { nodes[it.first] to nodes[it.second] }

    fun crossesFountain(a: Point, b: Point): Boolean {
        val dx = b.x - a.x
        val dz = b.z - a.z
        val length = dx * dx + dz * dz
        val t = if (length == 0f) 0f else
            (((Rules.FOUNTAIN_X - a.x) * dx + (Rules.FOUNTAIN_Z - a.z) * dz) / length).coerceIn(0f, 1f)
        val closest = Point(a.x + dx * t, a.z + dz * t)
        return closest.to(Point(Rules.FOUNTAIN_X, Rules.FOUNTAIN_Z)) < Rules.FOUNTAIN_RADIUS - 1e-4f
    }

    /** The points to walk through after [from], ending at [to]. */
    fun route(from: Point, to: Point): List<Point> {
        val all = nodes + from + to
        val start = nodes.size
        val end = start + 1
        val next = Array(all.size) { mutableListOf<Int>() }
        fun link(a: Int, b: Int) {
            next[a].add(b)
            next[b].add(a)
        }
        edges.forEach { link(it.first, it.second) }
        for (terminal in listOf(start, end)) {
            val clear = nodes.indices.filter { !crossesFountain(all[terminal], nodes[it]) }
            val near = clear.filter { all[terminal].to(nodes[it]) <= JOIN }
            (near.ifEmpty { listOfNotNull(clear.minByOrNull { all[terminal].to(nodes[it]) }) })
                .forEach { link(terminal, it) }
        }
        if (from.to(to) <= JOIN && !crossesFountain(from, to)) link(start, end)

        val distance = FloatArray(all.size) { Float.MAX_VALUE }
        val previous = IntArray(all.size) { -1 }
        val open = all.indices.toMutableSet()
        distance[start] = 0f
        while (open.isNotEmpty()) {
            val here = open.minBy { distance[it] }
            if (here == end || distance[here] == Float.MAX_VALUE) break
            open.remove(here)
            for (other in next[here]) {
                val d = distance[here] + all[here].to(all[other])
                if (d < distance[other]) {
                    distance[other] = d
                    previous[other] = here
                }
            }
        }
        val path = ArrayDeque<Point>()
        var step = end
        while (step != start && step >= 0) {
            path.addFirst(all[step])
            step = previous[step]
        }
        return path
    }
}
