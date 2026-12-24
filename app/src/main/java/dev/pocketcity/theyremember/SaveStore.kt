package dev.pocketcity.theyremember

import android.content.Context
import android.util.Log
import dev.pocketcity.core.Grudge
import dev.pocketcity.core.GuideStep
import dev.pocketcity.core.LogEntry
import dev.pocketcity.core.Memory
import dev.pocketcity.core.MemoryKind
import dev.pocketcity.core.NewsKind
import dev.pocketcity.core.Paper
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.SavedResident
import dev.pocketcity.core.Snapshot
import dev.pocketcity.core.Story
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** The town in one JSON file in the app's own folder. A damaged file starts a new town. */
class SaveStore(context: Context) {
    private val file = File(context.filesDir, "town.json")

    fun load(): Snapshot? = try {
        if (file.exists()) decode(JSONObject(file.readText())) else null
    } catch (e: Exception) {
        Log.w(TAG, "save unreadable, starting a new town", e)
        null
    }

    fun save(town: Snapshot) {
        try {
            val next = File(file.path + ".new")
            next.writeText(encode(town).toString())
            next.renameTo(file) // all or nothing
            Log.i(TAG, "saved t=${town.t}")
        } catch (e: Exception) {
            Log.w(TAG, "could not save", e)
        }
    }

    fun delete() {
        file.delete()
    }

    private fun <T> list(items: Iterable<T>, f: (T) -> Any) = JSONArray().also { a -> items.forEach { a.put(f(it)) } }

    private fun <T> JSONArray.items(f: (Int) -> T) = List(length(), f)

    private fun ids(set: Set<ResidentId>) = list(set) { it.name }

    private fun JSONObject.ids(key: String) =
        getJSONArray(key).let { a -> a.items { ResidentId.valueOf(a.getString(it)) }.toSet() }

    private fun JSONObject.who(key: String) = if (isNull(key)) null else ResidentId.valueOf(getString(key))

    private fun story(s: Story) = JSONObject().put("kind", s.kind.name).put("who", s.who?.name).put("headline", s.headline)

    private fun story(o: JSONObject) = Story(NewsKind.valueOf(o.getString("kind")), o.who("who"), o.getInt("headline"))

    private fun encode(town: Snapshot) = JSONObject()
        .put("version", 1)
        .put("t", town.t.toDouble())
        .put("residents", list(town.residents) { r ->
            JSONObject().put("id", r.id.name).put("trust", r.trust.toDouble()).put("fear", r.fear.toDouble())
                .put("wish", r.wishGranted).put("home", r.sentHomeUntil.toDouble())
                .put("x", r.x.toDouble()).put("z", r.z.toDouble()).put("inside", r.inside)
                .put("memories", list(r.memories) { m ->
                    JSONObject().put("kind", m.kind.name).put("day", m.day).put("hour", m.hour.toDouble())
                        .put("about", m.aboutId?.name).put("first", m.firstHand)
                })
        })
        .put("affinity", town.affinity)
        .put("statue", town.statue)
        .put("guardFrom", town.gusGuardFrom?.toDouble())
        .put("retired", town.gusRetired)
        .put("blocks", town.gusBlocks)
        .put("dropped", town.umbrellaDropped)
        .put("grudges", list(town.grudges) {
            JSONObject().put("victim", it.victim.name).put("day", it.day).put("warned", it.warned)
        })
        .put("log", list(town.log) {
            JSONObject().put("t", it.t.toDouble()).put("kind", it.kind.name).put("who", it.who?.name)
        })
        .put("paper", town.paper?.let { p ->
            JSONObject().put("day", p.day).put("lead", story(p.lead)).put("second", p.second?.let(::story))
                .put("footer", p.footer)
        })
        .put("guide", town.guide.name)
        .put("cakeOnStand", town.cakeOnStand)
        .put("peeked", ids(town.peeked))
        .put("dived", ids(town.dived))
        .put("boated", town.boated)
        .put("cafe", ids(town.putByCafe))
        .put("date", town.dateToday)
        .put("rained", town.rainLogged)

    private fun decode(o: JSONObject): Snapshot {
        require(o.getInt("version") == 1)
        val residents = o.getJSONArray("residents")
        val grudges = o.getJSONArray("grudges")
        val log = o.getJSONArray("log")
        return Snapshot(
            t = o.getDouble("t").toFloat(),
            residents = residents.items { i ->
                val r = residents.getJSONObject(i)
                val memories = r.getJSONArray("memories")
                SavedResident(
                    id = ResidentId.valueOf(r.getString("id")),
                    trust = r.getDouble("trust").toFloat(),
                    fear = r.getDouble("fear").toFloat(),
                    memories = memories.items { j ->
                        val m = memories.getJSONObject(j)
                        Memory(
                            MemoryKind.valueOf(m.getString("kind")), m.getInt("day"),
                            m.getDouble("hour").toFloat(), m.who("about"), m.getBoolean("first"))
                    },
                    wishGranted = r.getBoolean("wish"),
                    sentHomeUntil = r.getDouble("home").toFloat(),
                    x = r.getDouble("x").toFloat(),
                    z = r.getDouble("z").toFloat(),
                    inside = r.getBoolean("inside"))
            }.also { require(it.size == ResidentId.entries.size) },
            affinity = o.getInt("affinity"),
            statue = o.getBoolean("statue"),
            gusGuardFrom = if (o.isNull("guardFrom")) null else o.getDouble("guardFrom").toFloat(),
            gusRetired = o.getBoolean("retired"),
            gusBlocks = o.getInt("blocks"),
            umbrellaDropped = o.getBoolean("dropped"),
            grudges = grudges.items { i ->
                val g = grudges.getJSONObject(i)
                Grudge(ResidentId.valueOf(g.getString("victim")), g.getInt("day"), g.getBoolean("warned"))
            },
            log = log.items { i ->
                val e = log.getJSONObject(i)
                LogEntry(e.getDouble("t").toFloat(), NewsKind.valueOf(e.getString("kind")), e.who("who"))
            },
            paper = if (o.isNull("paper")) null else o.getJSONObject("paper").let { p ->
                Paper(
                    p.getInt("day"), story(p.getJSONObject("lead")),
                    if (p.isNull("second")) null else story(p.getJSONObject("second")), p.getInt("footer"))
            },
            guide = GuideStep.valueOf(o.getString("guide")),
            cakeOnStand = o.getBoolean("cakeOnStand"),
            peeked = o.ids("peeked"),
            dived = o.ids("dived"),
            boated = o.getBoolean("boated"),
            putByCafe = o.ids("cafe"),
            dateToday = o.getBoolean("date"),
            rainLogged = o.getBoolean("rained"))
    }
}
