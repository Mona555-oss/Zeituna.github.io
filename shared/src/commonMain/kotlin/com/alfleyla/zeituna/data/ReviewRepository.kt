package com.alfleyla.zeituna.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The review a student wrote. */
@Serializable
data class MyReview(
    val rating: Int,
    val body: String,
    val shown_name: String,
    /** waiting, shown or private. */
    val status: String
)

@Serializable
data class MyReviewState(
    /** True after the first lesson. */
    val can_write: Boolean = false,
    val review: MyReview? = null
)

/** A review as the teacher sees it. */
@Serializable
data class StudentReview(
    val id: String,
    val student: String,
    val shown_name: String,
    val rating: Int,
    val body: String,
    val status: String,
    /** Goes up when the student changes the text, so the teacher never approves words they have not read. */
    val version: Int
)

object ReviewRepository {
    const val MIN_LENGTH = 10
    const val MAX_LENGTH = 600
    const val MAX_NAME = 40

    private val db get() = SupabaseClientObj.client.postgrest

    suspend fun mine(): MyReviewState = db.rpc("my_review").decodeAs()

    suspend fun save(rating: Int, body: String, name: String, agree: Boolean): Result<Unit> = attempt {
        db.rpc("save_my_review", buildJsonObject {
            put("p_rating", rating)
            put("p_body", body.trim())
            put("p_name", name.trim())
            put("p_agree", agree)
        })
    }

    suspend fun deleteMine(): Result<Unit> = attempt { db.rpc("delete_my_review") }

    /** For the teacher: the reviews of their students, new ones first. */
    suspend fun forTeacher(): List<StudentReview> = db.rpc("teacher_reviews").decodeList()

    suspend fun setShown(review: StudentReview, show: Boolean): Result<Unit> = attempt {
        db.rpc("set_review_shown", buildJsonObject {
            put("p_id", review.id)
            put("p_version", review.version)
            put("p_show", show)
        })
    }

    private suspend fun attempt(request: suspend () -> Unit): Result<Unit> = try {
        request()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(BookingRepository.friendlyMessage(e)))
    }
}
