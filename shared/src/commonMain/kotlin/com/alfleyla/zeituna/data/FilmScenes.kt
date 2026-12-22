package com.alfleyla.zeituna.data

import com.alfleyla.zeituna.data.models.PromoCode
import com.alfleyla.zeituna.data.models.SceneLine

private val youTubeIdPattern = Regex("^[A-Za-z0-9_-]{11}$")

/** The id of a YouTube video, from any usual YouTube link, or null. */
fun youTubeId(link: String): String? {
    val text = link.trim()
    if (youTubeIdPattern.matches(text)) return text
    val patterns = listOf(
        Regex("""(?:youtube\.com|youtube-nocookie\.com)/(?:watch\?(?:.*&)?v=|embed/|shorts/|live/|v/)([A-Za-z0-9_-]{11})"""),
        Regex("""youtu\.be/([A-Za-z0-9_-]{11})""")
    )
    return patterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1) }
}

/** "1:20", "01:02:03" or "80" as seconds. Empty means no time. Anything else is null. */
fun parseSceneTime(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size > 3 || parts.any { it.isEmpty() || !it.all(Char::isDigit) || it.length > 4 }) return null
    return parts.fold(0) { total, part -> total * 60 + part.toInt() }
}

/** 80 as "1:20". */
fun formatSceneTime(seconds: Int): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = (seconds % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$s" else "$m:$s"
}

/** Lines typed as "Arabic | English", one per line. Lines without Arabic are left out. */
fun parseSceneLines(text: String): List<SceneLine> =
    text.lines().mapNotNull { line ->
        val arabic = line.substringBefore("|").trim()
        val english = if ("|" in line) line.substringAfter("|").trim() else ""
        if (arabic.isEmpty()) null else SceneLine(arabic, english)
    }

/** What the player shows: YouTube's privacy-friendly player for a film scene, otherwise the uploaded file. */
val PromoCode.playUrl: String
    get() {
        val id = youtube_id?.takeIf { youTubeIdPattern.matches(it) } ?: return video_url.orEmpty()
        val times = buildList {
            start_seconds?.let { add("start=$it") }
            end_seconds?.let { add("end=$it") }
        }
        return (listOf("rel=0", "playsinline=1") + times).joinToString("&", "https://www.youtube-nocookie.com/embed/$id?")
    }

/** The picture on the card: the one uploaded, or YouTube's own picture of the film. */
val PromoCode.cardPicture: String?
    get() = thumbnail?.takeIf { it.isNotBlank() }
        ?: youtube_id?.takeIf { youTubeIdPattern.matches(it) }?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

val PromoCode.isFilmScene: Boolean get() = !youtube_id.isNullOrBlank()

/** 5.0 as "$5", 7.5 as "$7.50". */
fun dollars(amount: Double): String {
    val cents = kotlin.math.round(amount * 100).toLong()
    return if (cents % 100 == 0L) "$${cents / 100}" else "$${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}

/** A film scene typed in the teacher's form. */
data class FilmScene(
    val youtubeId: String,
    val startSeconds: Int?,
    val endSeconds: Int?,
    val title: String,
    val year: Int?,
    val director: String,
    val stars: String,
    val about: String,
    val lines: List<SceneLine>
)
