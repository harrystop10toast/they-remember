package dev.pocketcity.theyremember

import android.content.Context
import dev.pocketcity.core.Paper
import dev.pocketcity.core.Story
import org.json.JSONObject

/** The words of The Daily Crumb, from news.json. */
class Newspaper(context: Context) {
    private val json = JSONObject(context.assets.open("news.json").bufferedReader().use { it.readText() })

    class Page(val day: Int, val lead: String, val second: String?, val footer: String)

    private fun headline(story: Story) = json.getJSONObject("headlines").getJSONArray(story.kind.name)
        .getString(story.headline)
        .replace("{name}", story.who?.name.orEmpty())

    fun page(paper: Paper) = Page(
        paper.day, headline(paper.lead), paper.second?.let(::headline),
        json.getJSONArray("footers").getString(paper.footer))
}
