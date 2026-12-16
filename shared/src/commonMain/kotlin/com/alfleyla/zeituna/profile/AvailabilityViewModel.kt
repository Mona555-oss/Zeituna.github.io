package com.alfleyla.zeituna.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alfleyla.zeituna.data.BookingRepository
import com.alfleyla.zeituna.data.SupabaseClientObj
import com.alfleyla.zeituna.data.models.AvailabilityWindow
import com.alfleyla.zeituna.data.models.TimeOff
import com.alfleyla.zeituna.utils.DateTimeUtils
import com.alfleyla.zeituna.utils.platformLog
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.toLocalDateTime

/** Lets a teacher manage their weekly hours and days off. */
class AvailabilityViewModel : ViewModel() {

    private val _weeklyHours = MutableStateFlow<List<AvailabilityWindow>>(emptyList())
    val weeklyHours: StateFlow<List<AvailabilityWindow>> = _weeklyHours

    private val _timeOff = MutableStateFlow<List<TimeOff>>(emptyList())
    val timeOff: StateFlow<List<TimeOff>> = _timeOff

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init { load() }

    private fun teacherId(): String? = SupabaseClientObj.client.auth.currentUserOrNull()?.id

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                SupabaseClientObj.client.auth.awaitInitialization()
                val id = teacherId() ?: return@launch
                val today = Clock.System.now().toLocalDateTime(DateTimeUtils.safeTimeZone(null)).date
                _weeklyHours.value = BookingRepository.getWeeklyHours(id)
                _timeOff.value = BookingRepository.getTimeOff(id, today.toString())
            } catch (e: Exception) {
                platformLog("AvailabilityVM", "Load failed: ${e.message}", true)
                _message.value = "Could not load your availability: ${BookingRepository.friendlyMessage(e)}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addWeeklyHours(weekday: Int, start: String, end: String) {
        if (toMinutes(end) <= toMinutes(start)) {
            _message.value = "The end time must be after the start time."
            return
        }
        run("Hours added") { id -> BookingRepository.addWeeklyHours(id, weekday, start, end) }
    }

    fun deleteWeeklyHours(window: AvailabilityWindow) {
        val windowId = window.id ?: return
        run("Hours removed") { BookingRepository.deleteWeeklyHours(windowId) }
    }

    fun addTimeOff(day: String, note: String?) {
        run("Day off added") { id -> BookingRepository.addTimeOff(id, day, note?.ifBlank { null }) }
    }

    fun deleteTimeOff(item: TimeOff) {
        val itemId = item.id ?: return
        run("Day off removed") { BookingRepository.deleteTimeOff(itemId) }
    }

    fun clearMessage() { _message.value = null }

    private fun run(successMessage: String, action: suspend (teacherId: String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val id = teacherId() ?: throw Exception("Your session has expired. Please log in again.")
                action(id)
                _message.value = successMessage
                load()
            } catch (e: Exception) {
                platformLog("AvailabilityVM", "Save failed: ${e.message}", true)
                _message.value = "Could not save: ${BookingRepository.friendlyMessage(e)}"
                _isLoading.value = false
            }
        }
    }

    companion object {
        fun toMinutes(time: String): Int {
            val parts = time.trim().split(":")
            return parts[0].toInt() * 60 + (parts.getOrNull(1)?.take(2)?.toInt() ?: 0)
        }

        /** "09:00:00" -> "09:00", "24:00:00" -> "24:00". */
        fun display(time: String): String = time.take(5)
    }
}
