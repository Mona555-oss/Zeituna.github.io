package com.alfleyla.zeituna.data

import com.alfleyla.zeituna.data.models.Booking
import com.alfleyla.zeituna.data.models.StudentProgress

/** The road from the first word to free conversation. Every level ends with a test, except the last. */
enum class CourseLevel(val title: String, val goal: String) {
    A1("First words", "Introduce yourself, ask simple questions and talk about your day."),
    A2("Everyday life", "Shop, order, travel and talk about what you did."),
    B1("Telling stories", "Tell stories, give your opinion and follow a conversation."),
    B2("Real conversations", "Discuss films, news and work, and understand most of what you hear."),
    C1("Everything in Arabic", "Free conversation without a word of English: politics, science, cultures, travel, food or anything you love.");

    val isLast get() = this == entries.last()
    val next get() = entries.getOrNull(ordinal + 1)

    /** One book for each level, until the last one, which is all conversation. */
    fun book(kind: ArabicKind): String? = when {
        isLast -> null
        kind == ArabicKind.Egyptian -> "Book ${ordinal + 1}: Kallimni ʿArabi"
        else -> "Book ${ordinal + 1}"
    }
}

fun StudentProgress.courseLevel() = CourseLevel.entries.firstOrNull { it.name == level } ?: CourseLevel.A1

/** True when the teacher confirmed this level, in Egyptian or in Fusha. */
fun List<StudentProgress>.reached(level: CourseLevel) = any { it.courseLevel() >= level }

fun List<StudentProgress>.of(kind: ArabicKind) = firstOrNull { it.kind == kind.id }

/** The kind of Arabic a course teaches, or null when it can be both. */
fun courseKind(courseName: String): ArabicKind? {
    val egyptian = courseName.contains("egyptian", ignoreCase = true)
    val fusha = listOf("msa", "fusha", "standard").any { courseName.contains(it, ignoreCase = true) }
    return when {
        egyptian == fusha -> null
        fusha -> ArabicKind.Fusha
        else -> ArabicKind.Egyptian
    }
}

/** What to show first: the Arabic the student is learning, as far as we know. */
fun suggestedKind(progress: List<StudentProgress>, packages: List<Booking>): ArabicKind =
    packages.sortedByDescending { it.created_at }.firstNotNullOfOrNull { pkg -> pkg.service?.let { courseKind(it.course_name) } }
        ?: ArabicKind.entries.singleOrNull { kind -> progress.any { it.kind == kind.id } }
        ?: ArabicKind.Egyptian
