package com.alfleyla.zeituna.profile

import com.alfleyla.zeituna.data.BookingRepository
import com.alfleyla.zeituna.data.PaymentRepository
import com.alfleyla.zeituna.data.ProgressRepository
import com.alfleyla.zeituna.data.SupabaseClientObj
import com.alfleyla.zeituna.data.CourseLibrary
import com.alfleyla.zeituna.data.LessonLinkRepository
import com.alfleyla.zeituna.data.LessonRepository
import com.alfleyla.zeituna.data.LessonsState
import com.alfleyla.zeituna.data.PersonalLesson
import com.alfleyla.zeituna.data.PersonalLessonRepository
import com.alfleyla.zeituna.utils.platformShowHtml
import com.alfleyla.zeituna.data.models.*
import com.alfleyla.zeituna.utils.platformGetCurrentUrl
import com.alfleyla.zeituna.utils.platformGetSessionData
import com.alfleyla.zeituna.utils.platformGetTimeZoneId
import com.alfleyla.zeituna.utils.platformLog
import com.alfleyla.zeituna.utils.DateTimeUtils
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.serialization.json.jsonPrimitive

class ProfileViewModel : ViewModel() {
    private val _profile = MutableStateFlow<Profile?>(null)
    val profile: StateFlow<Profile?> = _profile

    private val _activePackages = MutableStateFlow<List<Booking>>(emptyList())
    val activePackages: StateFlow<List<Booking>> = _activePackages

    /** The course lessons this person can open, and the titles of the ones they cannot. */
    private val _library = MutableStateFlow(CourseLibrary(emptyList()))
    val library: StateFlow<CourseLibrary> = _library

    private val _lessonsState = MutableStateFlow(LessonsState.Loading)
    val lessonsState: StateFlow<LessonsState> = _lessonsState

    private val _upcomingLessons = MutableStateFlow<List<LessonEvent>>(emptyList())
    val upcomingLessons: StateFlow<List<LessonEvent>> = _upcomingLessons

    /** Lesson id to Zoom or Google Meet link, for booked lessons. */
    private val _lessonLinks = MutableStateFlow<Map<String, String>>(emptyMap())
    val lessonLinks: StateFlow<Map<String, String>> = _lessonLinks

    private val _completedLessons = MutableStateFlow<List<LessonEvent>>(emptyList())
    val completedLessons: StateFlow<List<LessonEvent>> = _completedLessons

    private val _unscheduledLessons = MutableStateFlow<List<LessonEvent>>(emptyList())
    val unscheduledLessons: StateFlow<List<LessonEvent>> = _unscheduledLessons

    private val _materials = MutableStateFlow<Map<String, List<PromoCode>>>(emptyMap())
    val materials: StateFlow<Map<String, List<PromoCode>>> = _materials

    /** Ids of the lesson games and homework tasks the student has finished. */
    private val _practiceDone = MutableStateFlow<Set<String>>(emptySet())
    val practiceDone: StateFlow<Set<String>> = _practiceDone

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _unscheduleMessage = MutableStateFlow<String?>(null)
    val unscheduleMessage: StateFlow<String?> = _unscheduleMessage

    private val _deleteStatus = MutableStateFlow<Result<Unit>?>(null)
    val deleteStatus: StateFlow<Result<Unit>?> = _deleteStatus

    /** The student's credit changes, or null when they could not be loaded. */
    private val _credits = MutableStateFlow<List<CreditEntry>?>(null)
    val credits: StateFlow<List<CreditEntry>?> = _credits

    /** The student's level in each kind of Arabic. Empty until the teacher sets one. */
    private val _progress = MutableStateFlow<List<StudentProgress>>(emptyList())
    val progress: StateFlow<List<StudentProgress>> = _progress

    /** For a teacher: their students and levels. */
    private val _students = MutableStateFlow<List<TeacherStudent>>(emptyList())
    val students: StateFlow<List<TeacherStudent>> = _students

    /** What the student gets back for the lesson in [showReasonInput]. */
    private val _cancelTerms = MutableStateFlow<CancelTerms?>(null)
    val cancelTerms: StateFlow<CancelTerms?> = _cancelTerms

    private val _showReasonInput = MutableStateFlow<LessonEvent?>(null)
    val showReasonInput: StateFlow<LessonEvent?> = _showReasonInput

    // True when this page was opened by PayPal sending the student back in the same tab. The
    // calendar screen finishes that purchase and shows the result, so we leave it alone here.
    private var calendarFinishesPayment =
        platformGetCurrentUrl().contains("payment=success") && !platformGetSessionData("pending_date").isNullOrBlank()

    init {
        viewModelScope.launch {
            try {
                SupabaseClientObj.client.auth.awaitInitialization()
                SupabaseClientObj.client.auth.sessionStatus.collect { status ->
                    if (status is SessionStatus.Authenticated) {
                        loadProfileData()
                        fetchMaterials()
                        loadCourseLessons()
                        finishOpenPayments()
                    } else if (status is SessionStatus.NotAuthenticated) {
                        _profile.value = null
                        clearData()
                    }
                }
            } catch (e: Exception) {
                platformLog("ProfileVM", "Init error: ${e.message}", true)
            }
        }
    }

    /**
     * Saves the time zone of the student's device, so emails show lesson times in it.
     * A teacher's time zone is never touched: their weekly hours depend on it.
     */
    private fun rememberStudentTimeZone(saved: Profile) {
        if (saved.role == "teacher") return
        val zone = platformGetTimeZoneId()
        if (!zone.contains("/") || zone == saved.time_zone) return
        viewModelScope.launch {
            try {
                SupabaseClientObj.client.postgrest["profiles"].update(mapOf("time_zone" to zone)) {
                    filter { eq("id", saved.id) }
                }
            } catch (e: Exception) {
                platformLog("ProfileVM", "Saving time zone failed: ${e.message}", true)
            }
        }
    }

    /** Finishes purchases that were approved on PayPal while the student never came back to the website. */
    private fun finishOpenPayments() {
        if (calendarFinishesPayment) {
            calendarFinishesPayment = false
            return
        }
        viewModelScope.launch {
            PaymentRepository.recoverPurchases()
                .onSuccess { finished ->
                    if (finished.isEmpty()) return@onSuccess
                    val problem = finished.firstNotNullOfOrNull { it.lesson_error }
                    _unscheduleMessage.value = when {
                        problem != null -> "Your PayPal payment is complete and your course is saved, but the time you chose could not be booked: $problem You can choose another time from your booked courses."
                        finished.all { it.lesson_id != null } -> "Your PayPal payment is complete and your lesson is booked."
                        else -> "Your PayPal payment is complete and your course is saved."
                    }
                    loadProfileData()
                }
                .onFailure { e -> platformLog("ProfileVM", "Checking open payments failed: ${e.message}", true) }
        }
    }

    private fun clearData() {
        _activePackages.value = emptyList()
        _library.value = CourseLibrary(emptyList())
        _lessonsState.value = LessonsState.Loading
        _upcomingLessons.value = emptyList()
        _lessonLinks.value = emptyMap()
        _completedLessons.value = emptyList()
        _unscheduledLessons.value = emptyList()
        _materials.value = emptyMap()
        _practiceDone.value = emptySet()
        _credits.value = null
        _progress.value = emptyList()
        _students.value = emptyList()
    }

    private fun getTeacherTimeZone(event: LessonEvent? = null): TimeZone {
        val userProfile = _profile.value
        val tzId = if (userProfile?.role == "teacher") userProfile.time_zone else event?.teacher_timezone
        return DateTimeUtils.safeTimeZone(tzId, preferMadrid = true)
    }

    fun loadProfileData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val user = SupabaseClientObj.client.auth.currentUserOrNull()
                if (user == null) {
                    _isLoading.value = false
                    return@launch
                }

                val dbProfile = fetchSupabaseProfile(user.id)
                val finalProfile = if (dbProfile == null) {
                    val nameFromMeta = user.userMetadata?.get("full_name")?.jsonPrimitive?.content
                    Profile(
                        id = user.id, 
                        email = user.email, 
                        full_name = nameFromMeta ?: user.email?.substringBefore("@") ?: "User",
                        role = "user" 
                    )
                } else {
                    dbProfile.copy(email = dbProfile.email ?: user.email)
                }

                _profile.value = finalProfile
                if (dbProfile != null) rememberStudentTimeZone(dbProfile)
                
                val isTeacher = finalProfile.role == "teacher"
                if (isTeacher) {
                    loadStudents()
                } else {
                    loadCredits(finalProfile.id)
                    loadProgress(finalProfile.id)
                }
                loadLessonLinks()
                val sourceTZ = getTeacherTimeZone()
                val sourceTZStr = DateTimeUtils.getDisplayId(sourceTZ)
                
                val allBookings = fetchUserBookings(finalProfile)
                
                _activePackages.value = allBookings.filter { it.parent_package_id == null && it.remaining_lessons > 0 }

                val mergedLessons = mutableListOf<LessonEvent>()
                allBookings.filter { !it.start_date.isNullOrEmpty() || it.status == "unscheduled" }.forEach { booking ->
                    mergedLessons.add(LessonEvent(
                        date = booking.start_date ?: "",
                        start = booking.start_time ?: "",
                        end = booking.end_time ?: "",
                        service_name = booking.service?.course_name ?: "Lesson",
                        status = booking.status,
                        created_at = booking.created_at,
                        supabase_id = booking.id,
                        parent_package_id = booking.parent_package_id,
                        client_name = booking.student_name,
                        unschedule_reason = booking.unschedule_reason,
                        cancel_result = booking.cancel_result,
                        cancel_credits = booking.cancel_credits,
                        teacher_timezone = booking.teacher_time_zone ?: if (isTeacher) sourceTZStr else "Europe/Madrid"
                    ))
                }

                val now = Clock.System.now()
                val upcoming = mutableListOf<LessonEvent>()
                val completed = mutableListOf<LessonEvent>()
                val unscheduled = mutableListOf<LessonEvent>()

                mergedLessons.forEach { event ->
                    if (event.status?.lowercase() == "unscheduled") {
                        unscheduled.add(event)
                    } else if (isPastLesson(event, now, getTeacherTimeZone(event)) || event.status == "completed") {
                        completed.add(event.copy(status = "completed"))
                    } else {
                        upcoming.add(event.copy(in_progress = hasStarted(event, now, getTeacherTimeZone(event))))
                    }
                }

                _upcomingLessons.value = upcoming.sortedBy { it.date + it.start }
                _completedLessons.value = completed.sortedByDescending { it.date + it.start }
                _unscheduledLessons.value = unscheduled.sortedByDescending { it.created_at ?: it.date }
                
            } catch (t: Throwable) {
                platformLog("ProfileVM", "Data load error: ${t.message}", isError = true)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadLessonLinks() {
        viewModelScope.launch {
            try {
                _lessonLinks.value = LessonLinkRepository.forMyLessons()
            } catch (e: Exception) {
                platformLog("ProfileVM", "Lesson links not loaded: ${e.message}", true)
            }
        }
    }

    private fun loadProgress(userId: String) {
        viewModelScope.launch {
            try {
                _progress.value = ProgressRepository.getOwn(userId)
            } catch (e: Exception) {
                platformLog("ProfileVM", "Level not loaded: ${e.message}", true)
            }
        }
    }

    private fun loadStudents() {
        viewModelScope.launch {
            try {
                _students.value = ProgressRepository.getStudents()
            } catch (e: Exception) {
                platformLog("ProfileVM", "Students not loaded: ${e.message}", true)
            }
        }
    }

    /** Adds a student by email. Gives back the student, or a message saying what went wrong. */
    fun addStudentByEmail(email: String, onDone: (TeacherStudent?, String?) -> Unit) {
        viewModelScope.launch {
            ProgressRepository.addStudentByEmail(email)
                .onSuccess { id ->
                    val list = try { ProgressRepository.getStudents() } catch (e: Exception) { null }
                    if (list != null) _students.value = list
                    onDone(list?.firstOrNull { it.user_id == id }, null)
                }
                .onFailure { e -> onDone(null, e.message ?: "Something went wrong") }
        }
    }

    fun setStudentLevel(student: TeacherStudent, progress: StudentProgress) {
        viewModelScope.launch {
            ProgressRepository.setLevel(student.user_id, progress)
                .onSuccess { loadStudents() }
                .onFailure { e -> _unscheduleMessage.value = "Failed: ${e.message}" }
        }
    }

    private fun loadCredits(userId: String) {
        viewModelScope.launch {
            _credits.value = try {
                BookingRepository.getCredits(userId)
            } catch (e: Exception) {
                platformLog("ProfileVM", "Credits not loaded: ${e.message}", true)
                null
            }
        }
    }

    /** The student's personal lessons. Null while loading or when they could not be loaded. */
    private val _personalLessons = MutableStateFlow<List<PersonalLesson>?>(null)
    val personalLessons: StateFlow<List<PersonalLesson>?> = _personalLessons
    private val _personalFailed = MutableStateFlow(false)
    val personalFailed: StateFlow<Boolean> = _personalFailed
    private val _personalMessage = MutableStateFlow<String?>(null)
    val personalMessage: StateFlow<String?> = _personalMessage

    fun loadPersonalLessons() {
        if (SupabaseClientObj.client.auth.currentUserOrNull() == null) return
        viewModelScope.launch {
            _personalFailed.value = false
            try {
                _personalLessons.value = PersonalLessonRepository.mine()
            } catch (e: Exception) {
                platformLog("ProfileVM", "Personal lessons not loaded: ${e.message}", true)
                if (_personalLessons.value == null) _personalFailed.value = true
            }
        }
    }

    fun openPersonalLesson(lesson: PersonalLesson) {
        _personalMessage.value = null
        viewModelScope.launch {
            PersonalLessonRepository.open(lesson.id)
                .onSuccess { platformShowHtml(it, lesson.title) }
                .onFailure { _personalMessage.value = it.message }
        }
    }

    /** Asks again each time the materials open, so a package bought a minute ago counts at once. */
    fun loadCourseLessons() {
        if (SupabaseClientObj.client.auth.currentUserOrNull() == null) return
        if (_lessonsState.value == LessonsState.Failed) _lessonsState.value = LessonsState.Loading
        viewModelScope.launch {
            try {
                _library.value = CourseLibrary(LessonRepository.getPaidLessons())
                _lessonsState.value = LessonsState.Ready
            } catch (e: Exception) {
                platformLog("ProfileVM", "Lessons not loaded: ${e.message}", true)
                // Lessons we already have stay on the page
                if (_lessonsState.value == LessonsState.Loading) _lessonsState.value = LessonsState.Failed
            }
        }
    }

    fun fetchMaterials() {
        viewModelScope.launch {
            try {
                val result = SupabaseClientObj.client.postgrest["promo_codes"]
                    .select { filter { eq("is_active", true) } }
                    .decodeList<PromoCode>()
                
                _materials.value = result.groupBy { it.language.trim().ifEmpty { "Other" } }
            } catch (e: Exception) {
                platformLog("ProfileVM", "Materials error: ${e.message}", true)
            }
        }
    }

    fun claimPromo(promoId: Long) {
        viewModelScope.launch {
            try {
                val currentProfile = _profile.value ?: return@launch
                val updatedList = currentProfile.used_promos.toMutableList()
                val idStr = promoId.toString()
                
                if (!updatedList.contains(idStr)) {
                    updatedList.add(idStr)
                    SupabaseClientObj.client.postgrest["profiles"].update(mapOf("used_promos" to updatedList)) { 
                        filter { eq("id", currentProfile.id) } 
                    }
                    _profile.value = currentProfile.copy(used_promos = updatedList)
                }
            } catch (e: Exception) { platformLog("ProfileVM", "Claim error: ${e.message}", true) }
        }
    }

    /**
     * Marks a quiz as solved when correct answers are submitted.
     */
    fun markQuizAsSolved(promoId: Long) {
        viewModelScope.launch {
            try {
                val currentProfile = _profile.value ?: return@launch
                val updatedList = currentProfile.solved_quizzes.toMutableList()
                val idStr = promoId.toString()
                
                if (!updatedList.contains(idStr)) {
                    updatedList.add(idStr)
                    SupabaseClientObj.client.postgrest["profiles"].update(mapOf("solved_quizzes" to updatedList)) { 
                        filter { eq("id", currentProfile.id) } 
                    }
                    _profile.value = currentProfile.copy(solved_quizzes = updatedList)
                }
            } catch (e: Exception) { platformLog("ProfileVM", "Solve error: ${e.message}", true) }
        }
    }

    /** Ticks or unticks a lesson game or homework task. Kept with the solved quizzes. */
    fun setPracticeDone(practiceId: String, done: Boolean) {
        _practiceDone.value = if (done) _practiceDone.value + practiceId else _practiceDone.value - practiceId
        viewModelScope.launch {
            try {
                val currentProfile = _profile.value ?: return@launch
                if (currentProfile.solved_quizzes.contains(practiceId) == done) return@launch
                val updatedList =
                    if (done) currentProfile.solved_quizzes + practiceId else currentProfile.solved_quizzes - practiceId
                SupabaseClientObj.client.postgrest["profiles"].update(mapOf("solved_quizzes" to updatedList)) {
                    filter { eq("id", currentProfile.id) }
                }
                _profile.value = currentProfile.copy(solved_quizzes = updatedList)
            } catch (e: Exception) { platformLog("ProfileVM", "Practice error: ${e.message}", true) }
        }
    }

    fun deleteMaterial(promoId: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                SupabaseClientObj.client.postgrest["promo_codes"].delete {
                    filter { eq("id", promoId) }
                }
                fetchMaterials()
            } catch (e: Exception) {
                platformLog("ProfileVM", "Delete error: ${e.message}", true)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun createVideoQuiz(
        subject: String, 
        language: String, 
        questions: List<String>, 
        options: List<String>, 
        answers: List<String>, 
        code: String, 
        discount: Double, 
        videoData: ByteArray?,
        videoName: String?,
        thumbnailData: ByteArray? = null,
        thumbnailName: String? = null,
        scene: com.alfleyla.zeituna.data.FilmScene? = null
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val timestamp = Clock.System.now().toEpochMilliseconds()
                val cleanLang = language.replace(" ", "_")
                val cleanSub = subject.replace(" ", "_")
                
                // Upload the video file. A film scene stays on YouTube instead.
                var videoUrl = ""
                if (scene == null && videoData != null && videoName != null) {
                    val videoBucket = SupabaseClientObj.client.storage["quiz-videos"]
                    val videoPath = "$cleanLang/${cleanSub}_${timestamp}_$videoName"
                    videoBucket.upload(videoPath, videoData)
                    videoUrl = videoBucket.publicUrl(videoPath)
                }

                // Upload Thumbnail if provided
                var thumbnailUrl: String? = null
                if (thumbnailData != null && thumbnailName != null) {
                    val thumbBucket = SupabaseClientObj.client.storage["quiz-thumbnails"]
                    val thumbPath = "$cleanLang/${cleanSub}_${timestamp}_$thumbnailName"
                    thumbBucket.upload(thumbPath, thumbnailData)
                    thumbnailUrl = thumbBucket.publicUrl(thumbPath)
                }

                val promo = PromoCode(
                    subject = subject, 
                    language = language, 
                    video_url = videoUrl, 
                    thumbnail = thumbnailUrl,
                    questions = questions, 
                    options = options, 
                    answers = answers, 
                    code = code,
                    discount = discount,
                    youtube_id = scene?.youtubeId,
                    start_seconds = scene?.startSeconds,
                    end_seconds = scene?.endSeconds,
                    film_title = scene?.title?.ifBlank { null },
                    film_year = scene?.year,
                    film_director = scene?.director?.ifBlank { null },
                    film_stars = scene?.stars?.ifBlank { null },
                    film_about = scene?.about?.ifBlank { null },
                    scene_lines = scene?.lines ?: emptyList()
                )
                SupabaseClientObj.client.postgrest["promo_codes"].insert(promo)
                
                _unscheduleMessage.value = "Quiz created successfully!"
                fetchMaterials()
            } catch (e: Exception) { 
                _unscheduleMessage.value = "Failed: ${e.message}" 
            } finally { _isLoading.value = false }
        }
    }

    private fun hasStarted(event: LessonEvent, now: Instant, teacherTZ: TimeZone): Boolean {
        if (event.date.isEmpty() || event.start.isEmpty()) return false
        return try {
            val date = LocalDate.parse(event.date)
            val time = DateTimeUtils.parseLocalTimeSafe(event.start) ?: return false
            LocalDateTime(date, time).toInstant(teacherTZ) < now
        } catch (e: Throwable) { false }
    }

    /** A lesson is past when it has ended, so the link to join stays visible during the lesson. */
    private fun isPastLesson(event: LessonEvent, now: Instant, teacherTZ: TimeZone): Boolean {
        if (!hasStarted(event, now, teacherTZ)) return false
        return try {
            val date = LocalDate.parse(event.date)
            val start = DateTimeUtils.parseLocalTimeSafe(event.start) ?: return true
            val end = event.end?.takeIf { it.isNotBlank() }?.let { DateTimeUtils.parseLocalTimeSafe(it) } ?: return true
            val endDate = if (end <= start) date.plus(1, DateTimeUnit.DAY) else date   // ends after midnight
            LocalDateTime(endDate, end).toInstant(teacherTZ) < now
        } catch (e: Throwable) { true }
    }

    /** Asks the server what cancelling gives back, then opens the dialog that shows it. */
    fun requestUnschedule(lesson: LessonEvent) {
        val lessonId = lesson.supabase_id ?: return
        viewModelScope.launch {
            _isLoading.value = true
            BookingRepository.getCancellationTerms(lessonId)
                .onSuccess { terms ->
                    _cancelTerms.value = terms
                    _showReasonInput.value = lesson
                }
                .onFailure { e -> _unscheduleMessage.value = "Failed: ${e.message}" }
            _isLoading.value = false
        }
    }

    fun performUnschedule(lesson: LessonEvent, reason: String? = null) {
        val lessonId = lesson.supabase_id ?: return
        val terms = _cancelTerms.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            BookingRepository.cancelLesson(lessonId, reason, terms.result)
                .onSuccess { done ->
                    _unscheduleMessage.value = when {
                        done.result == "full" -> "The lesson is cancelled and back in the course."
                        done.credits > 0 -> "The lesson is cancelled. You received ${formatMoney(done.credits)} credits for your next purchase."
                        else -> "The lesson is cancelled."
                    }
                    loadProfileData()
                }
                .onFailure { e ->
                    _unscheduleMessage.value = "Failed: ${e.message}"
                    _isLoading.value = false
                }
        }
    }

    private suspend fun fetchSupabaseProfile(userId: String): Profile? = try { 
        SupabaseClientObj.client.postgrest["profiles"].select { filter { eq("id", userId) } }.decodeSingleOrNull<Profile>() 
    } catch (e: Exception) { null }

    private suspend fun fetchUserBookings(profile: Profile): List<Booking> = try {
        SupabaseClientObj.client.postgrest["Bookings"].select(Columns.raw("*, service:Services(*)")) {
            filter { 
                if (profile.role == "teacher") {
                    eq("bookitit_agenda_id", profile.bookitit_agenda_id ?: "")
                } else {
                    eq("user_id", profile.id)
                }
            }
        }.decodeList<Booking>()
    } catch (e: Exception) {
        platformLog("ProfileVM", "Bookings not loaded: ${e.message}", true)
        emptyList()
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val user = SupabaseClientObj.client.auth.currentUserOrNull()
                if (user == null) {
                    _deleteStatus.value = Result.failure(Exception("Not logged in"))
                    return@launch
                }
                SupabaseClientObj.client.postgrest["profiles"].delete {
                    filter { eq("id", user.id) }
                }
                SupabaseClientObj.client.auth.signOut()
                _deleteStatus.value = Result.success(Unit)
            } catch (e: Exception) {
                platformLog("ProfileVM", "Delete account failed: ${e.message}", true)
                _deleteStatus.value = Result.failure(e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun logout() { viewModelScope.launch { SupabaseClientObj.client.auth.signOut() } }
    fun clearDeleteStatus() { _deleteStatus.value = null }
    fun clearUnscheduleMessage() { _unscheduleMessage.value = null }
    fun clearReasonInput() { _showReasonInput.value = null }
}
