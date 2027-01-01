package com.alfleyla.zeituna.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val zoomLink = Regex("""(?:https?://)?((?:[a-z0-9-]+\.)*zoom\.us/(?:j|my)/[A-Za-z0-9._-]+(?:\?[A-Za-z0-9=&._%-]*)?)""")
private val meetLink = Regex("""(?:https?://)?(meet\.google\.com/[a-z]{3}-[a-z]{4}-[a-z]{3})(?![a-z-])""")

/** Finds the meeting link in what the teacher pasted: the link alone, or the whole Zoom invitation. */
fun lessonLinkIn(text: String): String? =
    (zoomLink.find(text) ?: meetLink.find(text))?.let { "https://" + it.groupValues[1].trimEnd('.') }

/** The teacher's Zoom or Google Meet link. Only the teacher and students with a booked lesson can read it. */
object LessonLinkRepository {
    @Serializable
    private data class LinkRow(val lesson_id: String, val url: String)

    private val db get() = SupabaseClientObj.client.postgrest

    /** The link this teacher saved, or null. */
    suspend fun mine(): String? {
        val answer = db.rpc("my_lesson_link").data
        return if (answer.isBlank()) null else Json.decodeFromString<String?>(answer)
    }

    /** An empty [url] removes the saved link. */
    suspend fun save(url: String): Result<Unit> = try {
        db.rpc("save_my_lesson_link", buildJsonObject { put("p_url", url) })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }

    /** Lesson id to link, for this person's booked lessons that have not ended. */
    suspend fun forMyLessons(): Map<String, String> =
        db.rpc("my_lesson_links").decodeList<LinkRow>().associate { it.lesson_id to it.url }
}
