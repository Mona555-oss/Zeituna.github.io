package com.alfleyla.zeituna.data

import com.alfleyla.zeituna.data.models.StudentProgress
import com.alfleyla.zeituna.data.models.TeacherStudent
import com.alfleyla.zeituna.utils.platformLog
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object ProgressRepository {
    private val db get() = SupabaseClientObj.client.postgrest

    suspend fun getOwn(userId: String): List<StudentProgress> =
        db["student_progress"].select { filter { eq("user_id", userId) } }.decodeList()

    /** Null when we cannot tell. */
    suspend fun getOwnOrNull(): List<StudentProgress>? = try {
        SupabaseClientObj.client.auth.currentUserOrNull()?.let { getOwn(it.id) }
    } catch (e: Exception) {
        platformLog("Progress", "Level not loaded: ${e.message}", true)
        null
    }

    suspend fun getStudents(): List<TeacherStudent> = db.rpc("teacher_students").decodeList()

    suspend fun setLevel(studentId: String, progress: StudentProgress): Result<Unit> = try {
        db.rpc("set_student_level", buildJsonObject {
            put("p_student", studentId)
            put("p_kind", progress.kind)
            put("p_level", progress.level)
            put("p_book_done", progress.book_done)
        })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }
}
