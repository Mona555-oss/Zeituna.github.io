package com.alfleyla.zeituna.data

import com.alfleyla.zeituna.data.models.AvailabilityWindow
import com.alfleyla.zeituna.data.models.CancelTerms
import com.alfleyla.zeituna.data.models.CreditEntry
import com.alfleyla.zeituna.data.models.TimeOff
import com.alfleyla.zeituna.data.models.TimeSlot
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * All booking logic lives in Supabase (see supabase/migrations/20261216_native_booking.sql).
 * This object is the app's only way to reach it.
 */
object BookingRepository {
    private val db get() = SupabaseClientObj.client.postgrest

    @Serializable
    private data class SlotRow(val slot_time: String, val teacher_time_zone: String)

    /** Turns a database error into the plain message written in the SQL functions. */
    fun friendlyMessage(e: Throwable): String =
        (e as? RestException)?.error?.takeIf { it.isNotBlank() } ?: e.message ?: "Something went wrong"

    suspend fun getFreeSlots(serviceId: String, date: String): List<TimeSlot> =
        db.rpc("get_free_slots", buildJsonObject {
            put("p_service_id", serviceId)
            put("p_date", date)
        }).decodeList<SlotRow>().map { TimeSlot(it.slot_time, it.teacher_time_zone) }

    /** Books one lesson from [packageId]. Returns the new lesson's id. */
    suspend fun bookLesson(packageId: String, date: String, time: String): Result<String> = try {
        val result = db.rpc("book_lesson", buildJsonObject {
            put("p_package_id", packageId)
            put("p_date", date)
            put("p_time", time.take(5))
        })
        Result.success(result.data.trim().trim('"'))
    } catch (e: Exception) {
        Result.failure(Exception(friendlyMessage(e)))
    }

    /** What the student gets back if they cancel this lesson now. */
    suspend fun getCancellationTerms(lessonId: String): Result<CancelTerms> = try {
        Result.success(db.rpc("cancellation_terms", buildJsonObject {
            put("p_lesson_id", lessonId)
        }).decodeAs<CancelTerms>())
    } catch (e: Exception) {
        Result.failure(Exception(friendlyMessage(e)))
    }

    /** [expected] is the result the person was shown; the server refuses if it has changed since. */
    suspend fun cancelLesson(lessonId: String, reason: String?, expected: String): Result<CancelTerms> = try {
        Result.success(db.rpc("cancel_lesson", buildJsonObject {
            put("p_lesson_id", lessonId)
            put("p_reason", reason)
            put("p_expected", expected)
        }).decodeAs<CancelTerms>())
    } catch (e: Exception) {
        Result.failure(Exception(friendlyMessage(e)))
    }

    /** The logged-in student's credit changes, newest first. */
    suspend fun getCredits(userId: String): List<CreditEntry> =
        db["credit_entries"].select {
            filter { eq("user_id", userId) }
        }.decodeList<CreditEntry>().sortedByDescending { it.created_at }

    // ----- Teacher availability -----

    suspend fun getWeeklyHours(teacherId: String): List<AvailabilityWindow> =
        db["teacher_availability"].select {
            filter { eq("teacher_id", teacherId) }
        }.decodeList<AvailabilityWindow>().sortedWith(compareBy({ it.weekday }, { it.start_time }))

    suspend fun addWeeklyHours(teacherId: String, weekday: Int, start: String, end: String) {
        db["teacher_availability"].insert(buildJsonObject {
            put("teacher_id", teacherId)
            put("weekday", weekday)
            put("start_time", start)
            put("end_time", end)
        })
    }

    suspend fun deleteWeeklyHours(id: String) {
        db["teacher_availability"].delete { filter { eq("id", id) } }
    }

    suspend fun getTimeOff(teacherId: String, fromDate: String): List<TimeOff> =
        db["teacher_time_off"].select {
            filter {
                eq("teacher_id", teacherId)
                gte("day", fromDate)
            }
        }.decodeList<TimeOff>().sortedBy { it.day }

    suspend fun addTimeOff(teacherId: String, day: String, note: String?) {
        db["teacher_time_off"].upsert(buildJsonObject {
            put("teacher_id", teacherId)
            put("day", day)
            put("note", note)
        }) {
            onConflict = "teacher_id,day"
        }
    }

    suspend fun deleteTimeOff(id: String) {
        db["teacher_time_off"].delete { filter { eq("id", id) } }
    }
}
