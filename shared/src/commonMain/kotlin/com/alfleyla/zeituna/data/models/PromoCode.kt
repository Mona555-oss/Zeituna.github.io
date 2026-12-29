package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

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
    /** Dollars off. Ignored when the code has a [discount_percent]. */
    val discount: Double = 0.0,
    val discount_percent: Double? = null,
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
) {
    private val percent: Double? get() = discount_percent?.takeIf { it > 0 }?.coerceAtMost(100.0)

    /** The price with this code, worked out as the "paypal" function does. */
    fun priceAfter(price: Double): Double =
        percent?.let { (price * (100 - it)).roundToLong() / 100.0 } ?: (price - discount).coerceAtLeast(0.0)

    /** "10% off" or "$5.00 off". */
    val offText: String
        get() = percent?.let { "${if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()}% off" }
            ?: "$${formatMoney(discount)} off"
}

/** One line of a film scene, in Arabic and in English. */
@Serializable
data class SceneLine(val arabic: String = "", val english: String = "")
