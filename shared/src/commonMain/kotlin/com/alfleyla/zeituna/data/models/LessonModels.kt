package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable

/** A free start time offered to a student. [start] is "HH:MM" in the teacher's time zone. */
@Serializable
data class TimeSlot(
    val start: String,
    val teacherTimeZone: String = "Europe/Madrid"
)

/** One lesson as shown on the dashboards (built from a "Bookings" row). */
@Serializable
data class LessonEvent(
    val date: String,
    val start: String,
    val end: String? = null,
    val service_name: String? = null,
    val status: String? = null,
    val created_at: String? = null,
    val supabase_id: String? = null,
    val parent_package_id: String? = null,
    val unschedule_reason: String? = null,
    val client_name: String? = null,
    val teacher_timezone: String? = null,
    val cancel_result: String? = null,
    val cancel_credits: Double? = null,
    /** The lesson has started and has not ended yet. */
    val in_progress: Boolean = false
)

/** A teacher's repeating weekly hours. weekday: 1 = Monday ... 7 = Sunday. */
@Serializable
data class AvailabilityWindow(
    val id: String? = null,
    val teacher_id: String? = null,
    val weekday: Int,
    val start_time: String,
    val end_time: String
)

/** A day the teacher is not available. day: "YYYY-MM-DD". */
@Serializable
data class TimeOff(
    val id: String? = null,
    val teacher_id: String? = null,
    val day: String,
    val note: String? = null
)
