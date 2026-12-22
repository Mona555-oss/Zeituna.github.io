package com.alfleyla.zeituna.data

import com.alfleyla.zeituna.utils.platformLog
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * A lesson that comes with a lesson package. Its text is never in this project, which is public:
 * Supabase sends it only to package students and teachers. Everyone else gets no [content].
 */
@Serializable
data class PaidLesson(
    val id: String,
    val kind: String,
    val level: String,
    val number: Int,
    val title: String,
    val summary: String,
    val content: JsonObject? = null
)

@Serializable
private data class LessonContent(
    val phrases: List<Phrase>,
    val dialogueTitle: String,
    val dialogue: List<DialogueLine>,
    val pairs: List<Phrase>,
    val situations: List<SituationQuestion>,
    val wordOrder: List<WordOrderQuestion>,
    val homework: List<HomeworkTask>,
    val note: String? = null
)

private val lessonJson = Json { ignoreUnknownKeys = true }

private fun PaidLesson.toCourseLesson(): CourseLesson {
    val text = content?.let { lessonJson.decodeFromJsonElement<LessonContent>(it) }
    return CourseLesson(
        id = id,
        number = number,
        title = title,
        summary = summary,
        phrases = text?.phrases.orEmpty(),
        dialogueTitle = text?.dialogueTitle.orEmpty(),
        dialogue = text?.dialogue.orEmpty(),
        pairs = text?.pairs.orEmpty(),
        situations = text?.situations.orEmpty(),
        wordOrder = text?.wordOrder.orEmpty(),
        homework = text?.homework.orEmpty(),
        note = text?.note,
        isLocked = text == null
    )
}

/** Every lesson of the website: the free ones and the ones from Supabase. */
class CourseLibrary(paid: List<PaidLesson>) {
    private val lessons: Map<String, List<CourseLesson>>

    init {
        val all = mutableListOf(
            key(ArabicKind.Egyptian.id, CourseLevel.A1.name) to freeEgyptianLesson,
            key(ArabicKind.Fusha.id, CourseLevel.A1.name) to freeFushaLesson
        )
        paid.forEach { row ->
            // One lesson with a mistake in it must not hide the others
            try {
                all += key(row.kind, row.level) to row.toCourseLesson()
            } catch (e: Exception) {
                platformLog("Lessons", "Lesson ${row.id} could not be read: ${e.message}", true)
            }
        }
        lessons = all.groupBy({ it.first }, { it.second }).mapValues { (_, list) -> list.sortedBy { it.number } }
    }

    val hasLockedLessons = lessons.values.any { list -> list.any { it.isLocked } }

    fun lessonsFor(kind: ArabicKind, level: CourseLevel): List<CourseLesson> = lessons[key(kind.id, level.name)].orEmpty()

    private fun key(kind: String, level: String) = "$kind-$level"
}

/** How far we are with the lessons from Supabase. */
enum class LessonsState { Loading, Ready, Failed }

object LessonRepository {
    suspend fun getPaidLessons(): List<PaidLesson> =
        SupabaseClientObj.client.postgrest.rpc("get_course_lessons").decodeList()
}
