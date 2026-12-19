package com.alfleyla.zeituna.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alfleyla.zeituna.data.BookingRepository
import com.alfleyla.zeituna.data.PaymentRepository
import com.alfleyla.zeituna.data.SupabaseClientObj
import com.alfleyla.zeituna.data.models.*
import com.alfleyla.zeituna.utils.platformLog
import com.alfleyla.zeituna.utils.platformOpenUrl
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.*

class CalendarBookingViewModel : ViewModel() {

    private val _slots = MutableStateFlow<List<TimeSlot>>(emptyList())
    val slots: StateFlow<List<TimeSlot>> = _slots

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _bookingStatus = MutableStateFlow<Result<Boolean>?>(null)
    val bookingStatus: StateFlow<Result<Boolean>?> = _bookingStatus

    
    private val _userProfile = MutableStateFlow<Profile?>(null)
    val userProfile: StateFlow<Profile?> = _userProfile

    private val _serviceDetails = MutableStateFlow<LessonService?>(null)
    val serviceDetails: StateFlow<LessonService?> = _serviceDetails

    /** Null until it is known whether this student has bought a course before. */
    private val _hasPreviousPurchases = MutableStateFlow<Boolean?>(null)
    val hasPreviousPurchases: StateFlow<Boolean?> = _hasPreviousPurchases

    /** Read each time the checkout opens: another student may have logged in since. */
    fun refreshPurchaseHistory() {
        _hasPreviousPurchases.value = null
        fetchCurrentUserProfile()
    }

    private val _creditBalance = MutableStateFlow(0.0)
    val creditBalance: StateFlow<Double> = _creditBalance

    /** Credits change when a lesson is cancelled or bought, so the checkout reads them each time it opens. */
    fun refreshCredits() {
        viewModelScope.launch {
            _creditBalance.value = try {
                SupabaseClientObj.client.auth.awaitInitialization()
                val user = SupabaseClientObj.client.auth.currentUserOrNull()
                if (user == null) 0.0 else BookingRepository.getCredits(user.id).sumOf { it.amount }
            } catch (e: Exception) {
                platformLog("CalendarVM", "Credits not loaded: ${e.message}", true)
                0.0
            }
        }
    }

    init {
        fetchCurrentUserProfile()
    }

    private fun safeTimeZone(tz: String? = "Europe/Madrid"): TimeZone {
        return com.alfleyla.zeituna.utils.DateTimeUtils.safeTimeZone(tz, preferMadrid = true)
    }

    fun fetchCurrentUserProfile() {
        viewModelScope.launch {
            try {
                SupabaseClientObj.client.auth.awaitInitialization()
                val user = SupabaseClientObj.client.auth.currentUserOrNull()
                platformLog("CalendarVM", "Current user: ${user?.id}")

                if (user != null) {
                    val profile = fetchProfileSync(user.id)
                    _userProfile.value = profile

                    val result = SupabaseClientObj.client.postgrest["Bookings"].select {
                        filter { eq("user_id", user.id) }
                        limit(1)
                    }
                    val bookings = result.decodeList<Booking>()
                    _hasPreviousPurchases.value = bookings.isNotEmpty()
                    platformLog("CalendarVM", "Profile loaded. Agreed: ${profile?.agreed_to_purchase_terms}, Has Purchases: ${bookings.isNotEmpty()}")
                }
            } catch (e: Exception) {
                platformLog("CalendarVM", "Error fetching profile: ${e.message}", true)
                _hasPreviousPurchases.value = false   // not sure: show the terms
            }
        }
    }

    fun fetchServiceDetails(supabaseId: String) {
        viewModelScope.launch {
            val service = fetchServiceSync(supabaseId)
            _serviceDetails.value = service
        }
    }

    fun updatePurchaseAgreement() {
        viewModelScope.launch {
            try {
                val user = SupabaseClientObj.client.auth.currentUserOrNull() ?: return@launch
                SupabaseClientObj.client.postgrest["profiles"].update(mapOf("agreed_to_purchase_terms" to true)) {
                    filter { eq("id", user.id) }
                }
                _userProfile.value = _userProfile.value?.copy(agreed_to_purchase_terms = true)
                platformLog("CalendarVM", "Agreement updated in database")
            } catch (e: Exception) {
                platformLog("CalendarVM", "Error updating agreement: ${e.message}", true)
            }
        }
    }

    fun fetchAvailability(serviceId: String, date: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val availableSlots = BookingRepository.getFreeSlots(serviceId, date)
                platformLog("CalendarVM", "Fetched ${availableSlots.size} slots for $date")
                _slots.value = availableSlots
            } catch (e: Exception) {
                platformLog("CalendarVM", "Error fetching slots: ${BookingRepository.friendlyMessage(e)}", true)
                _slots.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun validateSchedulingMargin(date: String, time: String, teacherTimeZone: String? = null): Result<Boolean> {
        return try {
            val tz = safeTimeZone(teacherTimeZone ?: "Europe/Madrid")
            val lessonDT = LocalDateTime(LocalDate.parse(date), LocalTime.parse(time.padStart(5, '0').take(5)))
            val lessonInstant = lessonDT.toInstant(tz)
            val now = Clock.System.now()
            val diff = lessonInstant - now
            if (diff.inWholeHours < 20) {
                Result.failure(Exception("Lessons must be scheduled at least 20 hours in advance."))
            } else { Result.success(true) }
        } catch (e: Throwable) { 
            Result.success(true) 
        }
    }

    fun validateExpirationMargin(date: String, time: String, expiresAt: String?): Result<Boolean> {
        if (expiresAt == null) return Result.success(true)
        return try {
            val tz = safeTimeZone()
            val lessonDT = LocalDateTime(LocalDate.parse(date), LocalTime.parse(time.padStart(5, '0').take(5)))
            val lessonInstant = lessonDT.toInstant(tz)
            val expiryInstant = Instant.parse(expiresAt)
            if (lessonInstant > expiryInstant) {
                Result.failure(Exception("The lesson date is past the package expiration date."))
            } else { Result.success(true) }
        } catch (e: Exception) { Result.success(true) }
    }

    /**
     * Starts a purchase. The server works out the price (including any promo code)
     * and returns either a PayPal page to send the student to, or, for a fully
     * discounted package, the new package straight away.
     */
    fun startCheckout(serviceId: String, promoCode: String?, date: String, time: String, returnBase: String, useCredits: Boolean) {
        viewModelScope.launch {
            _isLoading.value = true
            PaymentRepository.startCheckout(serviceId, promoCode, date, time, returnBase, useCredits)
                .onSuccess { checkout ->
                    when (checkout) {
                        is PaymentRepository.Checkout.GoToPayPal -> {
                            platformLog("CalendarVM", "Sending student to PayPal")
                            platformOpenUrl(checkout.url) // page leaves; keep the spinner
                        }
                        is PaymentRepository.Checkout.Paid -> {
                            showPurchaseResult(checkout.purchase, date, time)
                            _isLoading.value = false
                        }
                    }
                }
                .onFailure { e ->
                    platformLog("CalendarVM", "Checkout failed: ${e.message}", true)
                    _bookingStatus.value = Result.failure(e)
                    _isLoading.value = false
                }
        }
    }

    /** Called when the student returns from PayPal: the server confirms the payment and books the chosen time. */
    fun completeCheckout(paypalOrderId: String, date: String, time: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                PaymentRepository.completeCheckout(paypalOrderId)
                    .onSuccess { purchase ->
                        platformLog("CalendarVM", "Payment confirmed, package ${purchase.booking_id}")
                        showPurchaseResult(purchase, date, time)
                    }
                    .onFailure { e ->
                        platformLog("CalendarVM", "Payment confirmation failed: ${e.message}", true)
                        _bookingStatus.value = Result.failure(Exception("Your payment could not be confirmed: ${e.message}"))
                    }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun schedulePackageLesson(bookingId: String, date: String, time: String) {
        val marginCheck = validateSchedulingMargin(date, time)
        if (marginCheck.isFailure) {
            _bookingStatus.value = Result.failure(marginCheck.exceptionOrNull() ?: Exception("Notice period error"))
            return
        }
        viewModelScope.launch { 
            _isLoading.value = true
            try {
                val rootPkg = SupabaseClientObj.client.postgrest["Bookings"].select(Columns.raw("*")) { filter { eq("id", bookingId) } }.decodeSingleOrNull<Booking>()
                if (rootPkg == null) {
                    _bookingStatus.value = Result.failure(Exception("The selected package could not be found."))
                    return@launch
                }
                val expirationCheck = validateExpirationMargin(date, time, rootPkg.expires_at)
                if (expirationCheck.isFailure) {
                    _bookingStatus.value = Result.failure(expirationCheck.exceptionOrNull() ?: Exception("Notice period error"))
                    return@launch
                }
                performScheduling(bookingId, date, time)
            } catch (e: Exception) {
                _bookingStatus.value = Result.failure(e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun showPurchaseResult(purchase: PaymentRepository.Purchase, date: String, time: String) {
        when {
            purchase.lesson_id != null -> _bookingStatus.value = Result.success(true)
            purchase.lesson_error != null -> showTimeNotBooked(purchase.booking_id, date, purchase.lesson_error)
            // The server saved the package but did not get to the time: book it from here.
            else -> performScheduling(purchase.booking_id, date, time, packageJustPurchased = true)
        }
    }

    private suspend fun showTimeNotBooked(bookingId: String, date: String, reason: String?) {
        _bookingStatus.value = Result.failure(
            Exception("Your purchase is saved, but this time could not be booked: $reason You can schedule the lesson from your dashboard.")
        )
        // The time may have just been taken: refresh the list.
        fetchServiceDetailsForRefresh(bookingId, date)
    }

    private suspend fun performScheduling(bookingId: String, date: String, time: String, packageJustPurchased: Boolean = false) {
        platformLog("CalendarVM", "Booking lesson from package $bookingId at $date $time")
        BookingRepository.bookLesson(bookingId, date, time)
            .onSuccess {
                _bookingStatus.value = Result.success(true)
            }
            .onFailure { e ->
                platformLog("CalendarVM", "Booking failed: ${e.message}", true)
                if (packageJustPurchased) {
                    showTimeNotBooked(bookingId, date, e.message)
                } else {
                    _bookingStatus.value = Result.failure(e)
                    // The time may have just been taken: refresh the list.
                    fetchServiceDetailsForRefresh(bookingId, date)
                }
            }
    }

    private suspend fun fetchServiceDetailsForRefresh(bookingId: String, date: String) {
        try {
            val pkg = SupabaseClientObj.client.postgrest["Bookings"].select { filter { eq("id", bookingId) } }.decodeSingleOrNull<Booking>()
            pkg?.service_id?.let { _slots.value = BookingRepository.getFreeSlots(it, date) }
        } catch (_: Exception) { }
    }

    private suspend fun fetchProfileSync(userId: String) = try { SupabaseClientObj.client.postgrest["profiles"].select { filter { eq("id", userId) } }.decodeSingle<Profile>() } catch (e: Exception) { null }
    private suspend fun fetchServiceSync(id: String) = try { SupabaseClientObj.client.postgrest["Services"].select { filter { eq("id", id) } }.decodeSingle<LessonService>() } catch (e: Exception) { null }

    fun clearBookingStatus() {
        _bookingStatus.value = null
    }
}
