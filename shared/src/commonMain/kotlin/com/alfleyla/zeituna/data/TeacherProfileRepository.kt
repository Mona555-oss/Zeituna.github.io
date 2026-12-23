package com.alfleyla.zeituna.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** How a teacher introduces themselves on the home page. */
@Serializable
data class TeacherProfile(
    val shown_name: String = "",
    val intro: String = "",
    /** One per line. */
    val highlights: String = "",
    val youtube_id: String? = null,
    /** A small JPEG, as base64 text. */
    val photo: String? = null,
    val is_shown: Boolean = false
)

object TeacherProfileRepository {
    const val MAX_NAME = 40
    const val MAX_INTRO = 1200
    const val MAX_HIGHLIGHTS = 4
    const val MAX_HIGHLIGHT = 80

    private val db get() = SupabaseClientObj.client.postgrest
    private val json = Json { ignoreUnknownKeys = true }

    /** Null when the teacher has not written one yet. */
    suspend fun mine(): TeacherProfile? {
        val answer = db.rpc("my_teacher_profile").data
        return if (answer.isBlank()) null else json.decodeFromString<TeacherProfile?>(answer)
    }

    suspend fun save(profile: TeacherProfile): Result<Unit> = try {
        db.rpc("save_my_teacher_profile", buildJsonObject {
            put("p_name", profile.shown_name.trim())
            put("p_intro", profile.intro.trim())
            put("p_highlights", profile.highlights.trim())
            put("p_youtube_id", profile.youtube_id)
            put("p_photo", profile.photo)
            put("p_show", profile.is_shown)
        })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }
}
