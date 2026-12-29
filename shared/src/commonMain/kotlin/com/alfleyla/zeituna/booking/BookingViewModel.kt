package com.alfleyla.zeituna.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alfleyla.zeituna.data.SupabaseClientObj
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.data.models.PromoCode
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.alfleyla.zeituna.utils.platformLog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class CheckedPromo(
    val id: Long,
    val code: String,
    val discount: Double,
    val already_used: Boolean,
    val discount_percent: Double? = null
)

class BookingViewModel : ViewModel() {
    private val _services = MutableStateFlow<List<LessonService>>(emptyList())
    val services: StateFlow<List<LessonService>> = _services

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _activePromo = MutableStateFlow<PromoCode?>(null)
    val activePromo: StateFlow<PromoCode?> = _activePromo

    private val _promoError = MutableStateFlow<String?>(null)
    val promoError: StateFlow<String?> = _promoError

    fun fetchServices() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = SupabaseClientObj.client.postgrest["Services"]
                    .select()
                    .decodeList<LessonService>()
                // The trial first, because new students start there
                _services.value = result.filterNot { it.is_hidden }.sortedByDescending { it.is_trial }
            } catch (e: Exception) {
                platformLog("BookingVM", "Error fetching services: ${e.message}", isError = true)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Validates a manually entered promo code.
     */
    fun validateCode(inputCode: String) {
        viewModelScope.launch {
            _promoError.value = null
            try {
                // The database looks the code up, so private codes never reach the browser.
                val found = SupabaseClientObj.client.postgrest.rpc("check_promo_code", buildJsonObject {
                    put("p_code", inputCode.trim().uppercase())
                }).decodeList<CheckedPromo>().firstOrNull()

                if (found == null || found.already_used) {
                    _promoError.value =
                        if (found == null) "This code is not valid." else "You have already used this promo code."
                    _activePromo.value = null
                    return@launch
                }

                val promo = PromoCode(
                    id = found.id, code = found.code, discount = found.discount, discount_percent = found.discount_percent
                )
                _activePromo.value = promo
                platformLog("BookingVM", "Promo applied: ${promo.offText}")
            } catch (e: Exception) {
                platformLog("BookingVM", "Promo check failed: ${e.message}", isError = true)
                _promoError.value = "We could not check the code. Please try again."
            }
        }
    }

    fun clearPromo() {
        _activePromo.value = null
        _promoError.value = null
    }
}
