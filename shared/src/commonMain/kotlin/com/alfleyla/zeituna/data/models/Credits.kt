package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToLong

/** One change to a student's credits. 1 credit = 1 US dollar; the balance is the sum of all changes. */
@Serializable
data class CreditEntry(
    val amount: Double,
    val reason: String = "manual",
    val note: String? = null,
    val created_at: String? = null
) {
    val label: String
        get() = when (reason) {
            "cancellation" -> "Cancelled lesson"
            "purchase" -> "Used for a purchase"
            else -> note?.takeIf { it.isNotBlank() } ?: "From your teacher"
        }
}

/** What cancelling a lesson gives back. [result] is "full" (the lesson returns), "half" ([credits]) or "none". */
@Serializable
data class CancelTerms(
    val result: String,
    val credits: Double = 0.0
)

/** 8.5 -> "8.50" */
fun formatMoney(amount: Double): String {
    val cents = abs((amount * 100).roundToLong())
    val sign = if (amount < 0 && cents > 0) "-" else ""
    return "$sign${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}
