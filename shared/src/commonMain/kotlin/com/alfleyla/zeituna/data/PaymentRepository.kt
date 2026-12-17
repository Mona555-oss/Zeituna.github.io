package com.alfleyla.zeituna.data

import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Talks to the "paypal" Supabase Edge Function (supabase/functions/paypal).
 * The server decides the price, talks to PayPal and creates the package;
 * the website never creates paid packages itself.
 */
object PaymentRepository {
    private val http = HttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Reply(
        val ok: Boolean = false,
        val error: String? = null,
        val approve_url: String? = null,
        val booking_id: String? = null
    )

    /** What happens after starting a checkout. */
    sealed class Checkout {
        /** Send the student to this PayPal page. */
        data class GoToPayPal(val url: String) : Checkout()
        /** Nothing to pay (fully discounted): the package already exists. */
        data class Paid(val bookingId: String) : Checkout()
    }

    suspend fun startCheckout(serviceId: String, promoCode: String?, returnBase: String): Result<Checkout> = runCatching {
        val reply = call(buildJsonObject {
            put("action", "create")
            put("service_id", serviceId)
            put("promo_code", promoCode?.takeIf { it.isNotBlank() })
            put("return_base", returnBase)
        })
        when {
            reply.approve_url != null -> Checkout.GoToPayPal(reply.approve_url)
            reply.booking_id != null -> Checkout.Paid(reply.booking_id)
            else -> throw Exception("The payment could not be started.")
        }
    }

    /** Called when the student comes back from PayPal. Returns the new package id. */
    suspend fun completeCheckout(paypalOrderId: String): Result<String> = runCatching {
        call(buildJsonObject {
            put("action", "capture")
            put("order_id", paypalOrderId)
        }).booking_id ?: throw Exception("The payment could not be confirmed.")
    }

    private suspend fun call(body: JsonObject): Reply {
        val auth = SupabaseClientObj.client.auth
        auth.awaitInitialization()
        val token = auth.currentAccessTokenOrNull()
            ?: throw Exception("Your session has expired. Please log in again.")

        val response = http.post("${SupabaseClientObj.SUPABASE_URL}/functions/v1/paypal") {
            header(HttpHeaders.Authorization, "Bearer $token")
            header("apikey", SupabaseClientObj.SUPABASE_KEY)
            setBody(TextContent(body.toString(), ContentType.Application.Json))
        }
        val text = response.bodyAsText()
        val reply = try {
            json.decodeFromString<Reply>(text)
        } catch (e: Exception) {
            throw Exception("The payment service is not available (${response.status.value}). Please try again later.")
        }
        if (!reply.ok) throw Exception(reply.error ?: "Payment failed.")
        return reply
    }

    /** Reads the PayPal order id ("token") from the address PayPal sent the student back to. */
    fun orderIdFromReturnUrl(url: String): String? =
        url.substringAfter("?", "")
            .split("&")
            .firstOrNull { it.startsWith("token=") }
            ?.substringAfter("=")
            ?.takeIf { it.isNotBlank() }
}
