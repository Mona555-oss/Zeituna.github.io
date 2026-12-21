package com.alfleyla.zeituna.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A lesson the teacher made for one student. The page itself is loaded only when it is opened. */
@Serializable
data class PersonalLesson(
    val id: String,
    val title: String,
    /** What it practises, such as "A2, future tense". */
    val practises: String? = null,
    val created_at: String,
    /** False when the student has no lesson package. */
    val can_open: Boolean = true
) {
    /** Such as "21 Dec 2026". */
    val day: String
        get() {
            val parts = created_at.take(10).split("-")
            if (parts.size != 3) return created_at.take(10)
            val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val month = parts[1].toIntOrNull()?.let { months.getOrNull(it - 1) } ?: return created_at.take(10)
            return "${parts[2].trimStart('0')} $month ${parts[0]}"
        }
}

object PersonalLessonRepository {
    private val db get() = SupabaseClientObj.client.postgrest

    /** The logged-in student's own lessons, newest first. */
    suspend fun mine(): List<PersonalLesson> = db.rpc("my_personal_lessons").decodeList()

    /** For the teacher: the lessons of one of their students. */
    suspend fun forStudent(studentId: String): List<PersonalLesson> =
        db.rpc("student_personal_lessons", buildJsonObject { put("p_student", studentId) }).decodeList()

    /** The page itself. */
    suspend fun open(id: String): Result<String> = try {
        Result.success(db.rpc("open_personal_lesson", buildJsonObject { put("p_id", id) }).decodeAs<String>())
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }

    suspend fun add(studentId: String, title: String, practises: String, html: String): Result<Unit> = try {
        db.rpc("add_personal_lesson", buildJsonObject {
            put("p_student", studentId)
            put("p_title", title.trim())
            put("p_practises", practises.trim())
            put("p_html", html)
        })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }

    suspend fun delete(id: String): Result<Unit> = try {
        db.rpc("delete_personal_lesson", buildJsonObject { put("p_id", id) })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }
}
