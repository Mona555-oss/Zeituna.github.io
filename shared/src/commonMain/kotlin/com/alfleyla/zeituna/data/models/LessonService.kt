package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable

@Serializable
data class LessonService(
    val id: String? = null,
    val bookitit_service_id: String? = null,
    val bookitit_agenda_id: String? = null, // New field to link service to a teacher
    val course_name: String,
    val teacher: String? = null, // Added teacher field
    val duration: Int,
    val count: Int,
    val price: Double,
    val bookitit_url: String? = null,
    val validity_days: Int? = null,
    val description: String? = null,
    /** The lowest level that can buy this course, such as "B2". Null means everyone can. */
    val min_level: String? = null,
    /** The trial lesson: once per student. */
    val is_trial: Boolean = false,
    /** Not for sale, such as the course used for testing payments. */
    val is_hidden: Boolean = false
) {
    val displayLabel: String
        get() = if (is_trial) "Trial Lesson (${duration}m)" else if (count == 1) "Individual Lesson (${duration}m)" else "$count Lessons (${duration}m)"

    /** More than one lesson. Promo codes only work on packages; the database checks it too. */
    val isPackage: Boolean
        get() = count > 1 && !is_trial

    val pricePerLesson: Double
        get() = if (count > 0) price / count else price
}
