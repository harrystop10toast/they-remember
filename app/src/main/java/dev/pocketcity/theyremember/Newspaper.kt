package dev.pocketcity.theyremember

import android.content.Context
import dev.pocketcity.core.Paper
import dev.pocketcity.core.Story
import org.json.JSONObject

/** The words of The Daily Crumb, from news.json. */
class Newspaper(context: Context) {
    private val json = JSONObject(context.assets.open("news.json").bufferedReader().use { it.readText() })

    class Page(
        val day: Int, val lead: String, val second: String?, val footer: String, val city: Gazette.Edition? = null)

    private fun headline(story: Story) = json.getJSONObject("headlines").getJSONArray(story.kind.name)
        .getString(story.headline)
        .replace("{name}", story.who?.name.orEmpty())

    /** The morning paper: the six neighbours' news, then what the post office heard about yesterday. */
    fun page(paper: Paper, city: Gazette.Edition?) = Page(
        paper.day, headline(paper.lead), paper.second?.let(::headline),
        json.getJSONArray("footers").getString(paper.footer), city)

    /** An extra edition, printed on the spot with today's news so far. */
    fun extra(day: Int, city: Gazette.Edition) =
        Page(day, city.lead, null, "Printed while you wait at the Post Office. Click to close.", city)
}
