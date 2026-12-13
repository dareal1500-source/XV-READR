package com.example.xvcinematiq.domain

import org.json.JSONArray
import org.json.JSONObject

/**
 * XV Writers Suite, five stages in order:
 * Inspiration -> Story Writer -> Screenplay Builder -> Marketing, Collab & Promo -> Development & Distribution.
 */
enum class WriterStage(val label: String, val purpose: String) {
    INSPIRATION("Inspiration", "A short summary of the story you are telling."),
    STORY_WRITER("Story Writer", "Your drafts plus the character matrix and development."),
    SCREENPLAY("Screenplay Builder", "Builds the screenplay and keeps every element separate for later edits."),
    MARKETING("Marketing, Collab & Promo", "Tagline, posts, trailer beats, collab targets and a promo schedule."),
    DISTRIBUTION("Development & Distribution", "From table read to release, with steps that can run automatically."),
}

/** One row of the character matrix. */
data class StoryCharacter(
    val name: String,
    val role: String = "",
    val want: String = "",
    val need: String = "",
    val flaw: String = "",
    val arc: String = "",
    val voice: String = "",
) {
    /** How complete the development is, 0..100 (name plus six traits). */
    val developmentPercent: Int
        get() = listOf(role, want, need, flaw, arc, voice).count { it.isNotBlank() } * 100 / 6
}

enum class ElementType { SCENE_HEADING, ACTION, CHARACTER, PARENTHETICAL, DIALOGUE, TRANSITION, MUSIC_CUE }

/** Every screenplay element is held on its own so it can be edited, moved or deleted later. */
data class ScreenplayElement(val id: Int, val type: ElementType, val text: String, val scene: Int)

data class WritersProject(
    val title: String = "",
    val inspiration: String = "",
    val draft: String = "",
    val characters: List<StoryCharacter> = emptyList(),
    val elements: List<ScreenplayElement> = emptyList(),
    val genre: String = "",
)

data class Breakdown(
    val scenes: Int,
    val locations: List<String>,
    val speakingParts: Map<String, Int>,
    val musicCues: List<String>,
    val wordCount: Int,
)

object ScreenplayBuilder {
    private val heading = Regex("^(INT\\.|EXT\\.|INT/EXT\\.|I/E\\.)", RegexOption.IGNORE_CASE)
    private val transition = Regex("^[A-Z ]+TO:$|^FADE (IN|OUT)[:.]?$")
    private val speaker = Regex("^([A-Z][A-Za-z0-9 .'\\-]{0,30}):\\s*(.+)$")

    /**
     * Turns a plain draft into separate elements. Rules:
     * INT./EXT. lines are scene headings; "NAME: words" is a character line plus dialogue;
     * "(words)" is a parenthetical; "CUT TO:" style lines are transitions; "MUSIC: ..." is a music cue;
     * anything else is action.
     */
    fun build(draft: String): List<ScreenplayElement> {
        val out = mutableListOf<ScreenplayElement>()
        var scene = 0
        var id = 1
        fun add(t: ElementType, text: String) { out += ScreenplayElement(id++, t, text, maxOf(scene, 1)) }
        draft.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            when {
                heading.containsMatchIn(line) -> { scene++; add(ElementType.SCENE_HEADING, line.uppercase()) }
                line.startsWith("MUSIC:", ignoreCase = true) -> add(ElementType.MUSIC_CUE, line.substringAfter(":").trim())
                transition.matches(line) -> add(ElementType.TRANSITION, line)
                line.startsWith("(") && line.endsWith(")") -> add(ElementType.PARENTHETICAL, line)
                speaker.matches(line) -> {
                    val m = speaker.find(line)!!
                    add(ElementType.CHARACTER, m.groupValues[1].uppercase())
                    add(ElementType.DIALOGUE, m.groupValues[2])
                }
                else -> add(ElementType.ACTION, line)
            }
        }
        return out
    }

    fun toFountain(title: String, elements: List<ScreenplayElement>): String = buildString {
        appendLine("Title: ${title.ifBlank { "Untitled" }}")
        appendLine("Credit: Written with XV Cinematiq")
        appendLine()
        elements.forEach { e ->
            when (e.type) {
                ElementType.SCENE_HEADING -> { appendLine(); appendLine(e.text); appendLine() }
                ElementType.CHARACTER -> { appendLine(); appendLine(e.text) }
                ElementType.PARENTHETICAL, ElementType.DIALOGUE -> appendLine(e.text)
                ElementType.TRANSITION -> { appendLine(); appendLine("> ${e.text}") }
                ElementType.MUSIC_CUE -> { appendLine(); appendLine("[[MUSIC: ${e.text}]]") }
                ElementType.ACTION -> { appendLine(); appendLine(e.text) }
            }
        }
    }

    fun breakdown(elements: List<ScreenplayElement>) = Breakdown(
        scenes = elements.count { it.type == ElementType.SCENE_HEADING },
        locations = elements.filter { it.type == ElementType.SCENE_HEADING }
            .map { it.text.replace(heading, "").substringBefore(" - ").trim() }.distinct(),
        speakingParts = elements.filter { it.type == ElementType.CHARACTER }.groupingBy { it.text }.eachCount(),
        musicCues = elements.filter { it.type == ElementType.MUSIC_CUE }.map { it.text },
        wordCount = elements.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } },
    )

    fun edit(elements: List<ScreenplayElement>, id: Int, newText: String) =
        elements.map { if (it.id == id) it.copy(text = newText) else it }

    fun delete(elements: List<ScreenplayElement>, id: Int) = elements.filterNot { it.id == id }

    /** Moves an element one step up (-1) or down (+1). */
    fun move(elements: List<ScreenplayElement>, id: Int, delta: Int): List<ScreenplayElement> {
        val i = elements.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in elements.indices) return elements
        return elements.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
    }
}

data class MarketingKit(
    val tagline: String,
    val announcementPost: String,
    val trailerBeats: List<String>,
    val collabTargets: List<String>,
    val promoSchedule: List<String>,
)

object WritersMarketing {
    fun kit(p: WritersProject): MarketingKit {
        val b = ScreenplayBuilder.breakdown(p.elements)
        val lead = p.characters.firstOrNull()?.name?.ifBlank { null }
        val summary = p.inspiration.trim().ifBlank { "A new story from XV Cinematiq." }
        val firstSentence = summary.split(Regex("(?<=[.!?])\\s+")).first()
        val tagline = if (lead != null) "$lead. ${firstSentence.removeSuffix(".")}." else firstSentence
        val beats = p.elements.filter { it.type == ElementType.DIALOGUE || it.type == ElementType.ACTION }
            .sortedByDescending { it.text.length }.take(3).map { it.text.take(90) }
        val collabs = buildList {
            if (p.genre.isNotBlank()) add("Creators who make ${p.genre} content (reaction, breakdown, fan theories)")
            if (b.musicCues.isNotEmpty()) add("Artists for the ${b.musicCues.size} music cue(s): feature their songs, cross-post")
            add("Voice and on-camera talent for the ${b.speakingParts.size.coerceAtLeast(1)} speaking part(s)")
            add("Local brands for product placement in ${b.locations.firstOrNull() ?: "your main location"}")
        }
        return MarketingKit(
            tagline = tagline,
            announcementPost = "${p.title.ifBlank { "Coming soon" }}: $summary Follow for the trailer.",
            trailerBeats = beats.ifEmpty { listOf(firstSentence) },
            collabTargets = collabs,
            promoSchedule = listOf(
                "Week 1: announcement post + character reveals",
                "Week 2: behind-the-scenes and script excerpts",
                "Week 3: trailer + collab posts",
                "Release week: daily clips, live Q&A, premiere link",
                "After release: best scenes as Shorts, pitch a sequel or series",
            ),
        )
    }
}

data class DistributionStep(val name: String, val automatable: Boolean, val done: Boolean = false)

object WritersDistribution {
    val PIPELINE = listOf(
        DistributionStep("Table read (voice the script)", automatable = true),
        DistributionStep("Storyboard and shot list", automatable = true),
        DistributionStep("Render scenes", automatable = true),
        DistributionStep("Edit, score and captions", automatable = true),
        DistributionStep("Monetize Max review", automatable = true),
        DistributionStep("Release: YouTube, socials, festivals", automatable = false),
        DistributionStep("Pitch streaming / VOD distributors", automatable = false),
    )

    /** Payload sent to the automation webhook (Make) to kick off the automatable steps. */
    fun automationPayload(p: WritersProject): String = JSONObject()
        .put("kind", "writers_suite_release")
        .put("title", p.title)
        .put("inspiration", p.inspiration)
        .put("fountain", ScreenplayBuilder.toFountain(p.title, p.elements))
        .put("steps", JSONArray(PIPELINE.filter { it.automatable }.map { it.name }))
        .toString()
}

/** Saves and loads a project as JSON so each element stays separate on disk. */
object WritersStore {
    fun toJson(p: WritersProject): String = JSONObject()
        .put("title", p.title).put("inspiration", p.inspiration).put("draft", p.draft).put("genre", p.genre)
        .put("characters", JSONArray(p.characters.map {
            JSONObject().put("name", it.name).put("role", it.role).put("want", it.want).put("need", it.need)
                .put("flaw", it.flaw).put("arc", it.arc).put("voice", it.voice)
        }))
        .put("elements", JSONArray(p.elements.map {
            JSONObject().put("id", it.id).put("type", it.type.name).put("text", it.text).put("scene", it.scene)
        }))
        .toString()

    fun fromJson(s: String): WritersProject {
        if (s.isBlank()) return WritersProject()
        val o = JSONObject(s)
        val chars = o.optJSONArray("characters") ?: JSONArray()
        val els = o.optJSONArray("elements") ?: JSONArray()
        return WritersProject(
            title = o.optString("title"), inspiration = o.optString("inspiration"), draft = o.optString("draft"),
            genre = o.optString("genre"),
            characters = List(chars.length()) { i ->
                val c = chars.getJSONObject(i)
                StoryCharacter(c.optString("name"), c.optString("role"), c.optString("want"), c.optString("need"),
                    c.optString("flaw"), c.optString("arc"), c.optString("voice"))
            },
            elements = List(els.length()) { i ->
                val e = els.getJSONObject(i)
                ScreenplayElement(e.getInt("id"), ElementType.valueOf(e.getString("type")), e.optString("text"), e.optInt("scene", 1))
            },
        )
    }
}
