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

    /**
     * The book for this level, until the last one, which is all conversation.
     * Egyptian has one Kallimni ʿArabi book a level. Fusha follows one book, Complete Arabic
     * (Teach Yourself), in parts, up to B1.
     */
    fun book(kind: ArabicKind): String? = when {
        isLast -> null
        kind == ArabicKind.Egyptian -> "Book ${ordinal + 1}: Kallimni ʿArabi"
        else -> fushaUnits[this]?.let { "Complete Arabic, Units $it" }
    }
}

private val fushaUnits = mapOf(CourseLevel.A1 to "1–6", CourseLevel.A2 to "7–11", CourseLevel.B1 to "12–16")

/** Where each Fusha lesson is in Complete Arabic. We only name the unit and never copy the book. */
private val fushaLessonUnits = mapOf(
    "arb-a1-1" to "Units 1–3",
    "arb-a1-2" to "Unit 5",
    "arb-a1-3" to "Unit 10, for more practice",
    "arb-a1-4" to "Unit 4",
    "arb-a1-5" to "Unit 6"
)

/** Where each Egyptian lesson is in Kallimni ʿArabi. Lesson 2 (family) is an extra topic, not in Book 1. */
private val egyptianLessonModules = mapOf(
    "arz-a1-1" to "Module 1",
    "arz-a1-3" to "Module 7",
    "arz-a1-4" to "Modules 3 and 7",
    "arz-a1-5" to "Modules 5 and 6",
    "arz-a1-6" to "Modules 2 and 3",
    "arz-a1-7" to "Module 4",
    "arz-a1-8" to "Module 8",
    "arz-a1-9" to "Module 9",
    "arz-a1-10" to "Module 10",
    "arz-a1-11" to "Module 10"
)

fun bookLine(lessonId: String): String? =
    fushaLessonUnits[lessonId]?.let { "Goes with Complete Arabic, $it" }
        ?: egyptianLessonModules[lessonId]?.let { "Goes with Kallimni ʿArabi, $it" }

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
