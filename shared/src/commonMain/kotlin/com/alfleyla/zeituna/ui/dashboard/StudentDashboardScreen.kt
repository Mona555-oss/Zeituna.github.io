package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.suggestedKind
import com.alfleyla.zeituna.profile.ProfileViewModel
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardGrid
import com.alfleyla.zeituna.ui.IllustratedPage
import com.alfleyla.zeituna.ui.SectionTitle
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.bg
import silentspace.shared.generated.resources.sub_icon

@Composable
fun StudentDashboardScreen(
    viewModel: ProfileViewModel,
    onLogout: () -> Unit,
    onNavigateHome: () -> Unit,
    onBuyClick: () -> Unit,
    onPackageClick: (com.alfleyla.zeituna.data.models.Booking) -> Unit,
    onNavigateToMaterials: () -> Unit,
    onNavigateToAccount: () -> Unit
) {
    val profile by viewModel.profile.collectAsState()
    val activePackages by viewModel.activePackages.collectAsState()
    val upcomingLessons by viewModel.upcomingLessons.collectAsState()
    val lessonLinks by viewModel.lessonLinks.collectAsState()
    val completedLessons by viewModel.completedLessons.collectAsState()
    val unscheduledLessons by viewModel.unscheduledLessons.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    // Dialog States
    val showReasonInput by viewModel.showReasonInput.collectAsState()
    val credits by viewModel.credits.collectAsState()
    val cancelTerms by viewModel.cancelTerms.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val unscheduleMessage by viewModel.unscheduleMessage.collectAsState()

    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadProfileData()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                backgroundColor = TurquoisePrimary,
                contentPadding = PaddingValues(horizontal = 8.dp),
                elevation = 4.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.align(Alignment.CenterStart)) {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(onClick = {
                                showMenu = false
                                onNavigateHome()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Home, contentDescription = null, tint = TurquoisePrimary)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Home")
                                }
                            }
                            DropdownMenuItem(onClick = {
                                showMenu = false
                                onNavigateToMaterials()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = TurquoisePrimary)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Materials")
                                }
                            }
                            DropdownMenuItem(onClick = {
                                showMenu = false
                                onNavigateToAccount()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = TurquoisePrimary)
                                    Spacer(Modifier.width(12.dp))
                                    Text("My Account")
                                }
                            }
                        }
                    }

                    Image(
                        painter = painterResource(Res.drawable.sub_icon),
                        contentDescription = "Home",
                        modifier = Modifier.height(40.dp).align(Alignment.Center).clickable(onClick = onNavigateHome)
                    )

                    TextButton(
                        onClick = onNavigateToAccount,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Text("My Account", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            IllustratedPage(art = Res.drawable.bg, artScale = ContentScale.Fit, artAlpha = 0.16f) { width ->
                val columns = if (width >= 600.dp) 2 else 1

                WelcomeCard(
                    name = profile?.full_name,
                    email = profile?.email,
                    credits = credits?.sumOf { it.amount },
                    width = width,
                    onCreditsClick = onNavigateToAccount,
                    onBookClick = onBuyClick
                )

                PathCard(suggestedKind(progress, activePackages), progress, onNavigateToMaterials)

                SectionTitle("Upcoming lessons")
                if (upcomingLessons.isEmpty()) {
                    EmptyCard("You have no lessons scheduled.")
                } else {
                    CardGrid(upcomingLessons, columns) { lesson, modifier ->
                        UpcomingLessonCard(lesson, lessonLinks[lesson.supabase_id], modifier) { viewModel.requestUnschedule(lesson) }
                    }
                }

                SectionTitle("My courses")
                if (activePackages.isEmpty()) {
                    EmptyCard("You have no lessons left to schedule.")
                } else {
                    CardGrid(activePackages, columns) { pkg, modifier ->
                        CourseCard(pkg, modifier) { onPackageClick(pkg) }
                    }
                }

                SectionTitle("Past lessons")
                LessonHistory(completedLessons, unscheduledLessons)

                MyReviewSection(profile?.full_name)

                TextButton(
                    onClick = onLogout,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp)
                ) {
                    Text("Log out", color = TurquoisePrimary, fontSize = 15.sp)
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            
            // Dialogs
            showReasonInput?.let { lesson ->
                UnscheduleReasonDialog(
                    terms = cancelTerms,
                    isTeacher = false,
                    onDismiss = { viewModel.clearReasonInput() },
                    onConfirm = { reason ->
                        viewModel.performUnschedule(lesson, reason)
                        viewModel.clearReasonInput()
                    }
                )
            }
            
            unscheduleMessage?.let { msg ->
                AlertDialog(
                    onDismissRequest = { viewModel.clearUnscheduleMessage() },
                    title = { Text(if (msg.startsWith("Failed")) "Something went wrong" else "Done") },
                    text = { Text(msg.removePrefix("Failed: ")) },
                    confirmButton = {
                        Button(onClick = { viewModel.clearUnscheduleMessage() }) {
                            Text("OK")
                        }
                    }
                )
            }
        }
    }
}
