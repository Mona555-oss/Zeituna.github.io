package com.alfleyla.zeituna

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.alfleyla.zeituna.auth.AuthViewModel
import com.alfleyla.zeituna.booking.BookingViewModel
import com.alfleyla.zeituna.booking.CalendarBookingViewModel
import com.alfleyla.zeituna.data.SupabaseClientObj
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.profile.AvailabilityViewModel
import com.alfleyla.zeituna.profile.ProfileViewModel
import com.alfleyla.zeituna.theme.loadArabicFont
import com.alfleyla.zeituna.theme.ZeitunaTheme
import com.alfleyla.zeituna.ui.auth.LoginScreen
import com.alfleyla.zeituna.ui.auth.RegisterScreen
import com.alfleyla.zeituna.ui.dashboard.AvailabilityScreen
import com.alfleyla.zeituna.ui.dashboard.TeacherDashboardScreen
import com.alfleyla.zeituna.ui.dashboard.StudentDashboardScreen
import com.alfleyla.zeituna.ui.booking.BookingScreen
import com.alfleyla.zeituna.ui.booking.CalendarBookingScreen
import com.alfleyla.zeituna.ui.booking.ServiceDetailsScreen
import com.alfleyla.zeituna.ui.materials.MaterialsScreen
import com.alfleyla.zeituna.ui.profile.AccountScreen
import com.alfleyla.zeituna.utils.platformGetCurrentUrl
import com.alfleyla.zeituna.utils.platformGetSessionData
import com.alfleyla.zeituna.utils.platformOnAddressChange
import com.alfleyla.zeituna.utils.platformSetSignedIn
import com.alfleyla.zeituna.utils.platformShowHome
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch

enum class Screen {
    Login, Register, Dashboard, Booking, ServiceDetails, CalendarBooking, Materials, Account, Availability
}

/** The screen the home page asked for: "materials" for an address ending in #/materials. */
private fun requestedRoute(): String = platformGetCurrentUrl().substringAfter("#/", "")

private fun screenFor(route: String): Screen? = when (route) {
    "lessons" -> Screen.Dashboard
    "book" -> Screen.Booking
    "materials" -> Screen.Materials
    "account" -> Screen.Account
    else -> null
}

@Composable
fun App() {
    var currentScreen by remember { mutableStateOf(Screen.Login) }
    var selectedService by remember { mutableStateOf<LessonService?>(null) }
    var selectedBookingId by remember { mutableStateOf<String?>(null) }
    var appliedDiscount by remember { mutableStateOf(0.0) }
    var appliedPromoCode by remember { mutableStateOf<String?>(null) }
    
    val scope = rememberCoroutineScope()
    val sessionStatus = SupabaseClientObj.client.auth.sessionStatus.collectAsState()
    val authViewModel: AuthViewModel = viewModel { AuthViewModel() }
    val profileViewModel: ProfileViewModel = viewModel { ProfileViewModel() }

    // Where to go after logging in. "login" means back to the home page.
    var route by remember { mutableStateOf(requestedRoute()) }
    // True when the home page opened this screen, so its back arrow returns there.
    var openedFromHome by remember { mutableStateOf(false) }

    fun isLoggedIn() = SupabaseClientObj.client.auth.sessionStatus.value is SessionStatus.Authenticated

    fun logOut() {
        scope.launch {
            try {
                SupabaseClientObj.client.auth.awaitInitialization()
                SupabaseClientObj.client.auth.signOut()
            } catch (e: Exception) {
                try { SupabaseClientObj.client.auth.clearSession() } catch (e: Exception) {}
            }
            currentScreen = Screen.Login
            platformShowHome()
        }
    }

    fun backToHome() {
        currentScreen = if (isLoggedIn()) Screen.Dashboard else Screen.Login
        openedFromHome = false
        platformShowHome()
    }

    fun openRoute(requested: String) {
        route = requested
        val screen = screenFor(requested)
        when {
            requested == "logout" -> logOut()
            !isLoggedIn() -> currentScreen = Screen.Login
            screen != null -> {
                selectedBookingId = null
                appliedDiscount = 0.0
                appliedPromoCode = null
                currentScreen = screen
                openedFromHome = true
            }
            requested == "login" -> backToHome()
            else -> currentScreen = Screen.Dashboard   // the visitor went back to the home page
        }
    }

    LaunchedEffect(Unit) {
        platformOnAddressChange { openRoute(requestedRoute()) }
        if (route == "logout") logOut()
    }

    // Keep the home page's top bar up to date.
    val signedInProfile by profileViewModel.profile.collectAsState()
    LaunchedEffect(sessionStatus.value, signedInProfile?.full_name) {
        when (sessionStatus.value) {
            is SessionStatus.Authenticated -> signedInProfile?.let { platformSetSignedIn(true, it.full_name ?: "") }
            is SessionStatus.NotAuthenticated -> platformSetSignedIn(false, "")
            else -> {}
        }
    }

    ZeitunaTheme {
        val fontReady = loadArabicFont()

        // Restore state if returning from PayPal
        LaunchedEffect(Unit) {
            val url = platformGetCurrentUrl()
            if (url.contains("payment=success")) {
                val savedSId = platformGetSessionData("pending_sid")
                if (!savedSId.isNullOrEmpty()) {
                    try {
                        val service = SupabaseClientObj.client.postgrest["Services"]
                            .select { filter { eq("id", savedSId) } }
                            .decodeSingleOrNull<LessonService>()
                        
                        if (service != null) {
                            selectedService = service
                            selectedBookingId = null
                            currentScreen = Screen.CalendarBooking
                        }
                    } catch (e: Exception) { }
                }
            }
        }

        LaunchedEffect(sessionStatus.value) {
            if (sessionStatus.value is SessionStatus.Authenticated) {
                if (currentScreen == Screen.Login || currentScreen == Screen.Register) {
                    val screen = screenFor(route)
                    currentScreen = screen ?: Screen.Dashboard
                    openedFromHome = screen != null
                    if (route == "login") platformShowHome()
                    route = ""
                }
            } else {
                if (currentScreen != Screen.Register) {
                    currentScreen = Screen.Login
                }
            }
        }

        if (!fontReady) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else when (currentScreen) {
            Screen.Login -> if (sessionStatus.value is SessionStatus.Initializing) {
                // Still checking for a saved login
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LoginScreen(
                    viewModel = authViewModel,
                    onNavigateHome = ::backToHome,
                    onNavigateToRegister = { 
                        authViewModel.clearError()
                        currentScreen = Screen.Register 
                    }
                )
            }
            Screen.Register -> {
                RegisterScreen(
                    viewModel = authViewModel,
                    onNavigateHome = ::backToHome,
                    onNavigateToLogin = { 
                        authViewModel.clearError()
                        currentScreen = Screen.Login 
                    }
                )
            }
            Screen.Dashboard -> {
                val profile by profileViewModel.profile.collectAsState()
                
                if (profile?.role == "teacher") {
                    TeacherDashboardScreen(
                        viewModel = profileViewModel,
                        onLogout = ::logOut,
                        onNavigateHome = ::backToHome,
                        onPackageClick = { },
                        onNavigateToMaterials = {
                            openedFromHome = false
                            currentScreen = Screen.Materials
                        },
                        onNavigateToAccount = {
                            openedFromHome = false
                            currentScreen = Screen.Account
                        },
                        onNavigateToAvailability = { currentScreen = Screen.Availability }
                    )
                } else {
                    StudentDashboardScreen(
                        viewModel = profileViewModel,
                        onLogout = ::logOut,
                        onNavigateHome = ::backToHome,
                        onBuyClick = {
                            selectedBookingId = null
                            appliedDiscount = 0.0
                            appliedPromoCode = null
                            currentScreen = Screen.Booking
                        },
                        onPackageClick = { pkg ->
                            selectedService = pkg.service
                            selectedBookingId = pkg.id
                            appliedDiscount = 0.0
                            appliedPromoCode = null
                            currentScreen = Screen.CalendarBooking
                        },
                        onNavigateToMaterials = {
                            openedFromHome = false
                            currentScreen = Screen.Materials
                        },
                        onNavigateToAccount = {
                            openedFromHome = false
                            currentScreen = Screen.Account
                        }
                    )
                }
            }
            Screen.Booking -> {
                val bookingViewModel: BookingViewModel = viewModel { BookingViewModel() }
                BookingScreen(
                    viewModel = bookingViewModel,
                    onBackToProfile = { currentScreen = Screen.Dashboard },
                    onLogout = ::logOut,
                    onNavigateToMaterials = {
                            openedFromHome = false
                            currentScreen = Screen.Materials
                        },
                    onServiceClick = { service, discount, code ->
                        selectedService = service
                        selectedBookingId = null
                        appliedDiscount = discount
                        appliedPromoCode = code
                        currentScreen = Screen.ServiceDetails
                    }
                )
            }
            Screen.ServiceDetails -> {
                selectedService?.let { service ->
                    ServiceDetailsScreen(
                        service = service,
                        onBack = { currentScreen = Screen.Booking },
                        onConfirmBuy = { currentScreen = Screen.CalendarBooking }
                    )
                }
            }
            Screen.CalendarBooking -> {
                val calendarViewModel: CalendarBookingViewModel = viewModel { CalendarBookingViewModel() }
                selectedService?.let { service ->
                    CalendarBookingScreen(
                        viewModel = calendarViewModel,
                        service = service.copy(price = service.price - appliedDiscount),
                        existingBookingId = selectedBookingId,
                        promoCode = appliedPromoCode,
                        onBack = { 
                            if (selectedBookingId != null) {
                                currentScreen = Screen.Dashboard
                            } else {
                                currentScreen = Screen.ServiceDetails
                            }
                        },
                        onSuccess = { 
                            currentScreen = Screen.Dashboard 
                        }
                    )
                }
            }
            Screen.Materials -> {
                MaterialsScreen(
                    viewModel = profileViewModel,
                    onPackages = {
                        selectedBookingId = null
                        appliedDiscount = 0.0
                        appliedPromoCode = null
                        currentScreen = Screen.Booking
                    },
                    onBack = { if (openedFromHome) backToHome() else currentScreen = Screen.Dashboard }
                )
            }
            Screen.Availability -> {
                val availabilityViewModel: AvailabilityViewModel = viewModel { AvailabilityViewModel() }
                val profile by profileViewModel.profile.collectAsState()
                AvailabilityScreen(
                    viewModel = availabilityViewModel,
                    teacherTimeZone = profile?.time_zone,
                    onBack = { currentScreen = Screen.Dashboard }
                )
            }
            Screen.Account -> {
                AccountScreen(
                    viewModel = profileViewModel,
                    onBack = { if (openedFromHome) backToHome() else currentScreen = Screen.Dashboard },
                    onLogout = ::logOut
                )
            }
        }
    }
}
