package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable

@Serializable
data class PromoCode(
    val id: Long? = null,
    val subject: String? = "",
    val language: String = "",
    val video_url: String? = "",
    val thumbnail: String? = null, // New field for the thumbnail URL
    val questions: List<String>? = emptyList(),
    val options: List<String>? = emptyList(),
    val answers: List<String>? = emptyList(),
    val code: String? = "",
    val discount: Double = 0.0,
    val is_active: Boolean? = true,
    val created_at: String? = null,
    /** A scene from a film on YouTube, shown with YouTube's own player. */
    val youtube_id: String? = null,
    val start_seconds: Int? = null,
    val end_seconds: Int? = null,
    val film_title: String? = null,
    val film_year: Int? = null,
    val film_director: String? = null,
    val film_stars: String? = null,
    val film_about: String? = null,
    val scene_lines: List<SceneLine>? = null
)

/** One line of a film scene, in Arabic and in English. */
@Serializable
data class SceneLine(val arabic: String = "", val english: String = "")
