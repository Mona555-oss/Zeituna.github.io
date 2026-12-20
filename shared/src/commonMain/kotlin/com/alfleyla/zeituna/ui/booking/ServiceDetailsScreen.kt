package com.alfleyla.zeituna.ui.booking

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.CourseLevel
import com.alfleyla.zeituna.data.ProgressRepository
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.data.models.StudentProgress
import com.alfleyla.zeituna.data.of
import com.alfleyla.zeituna.data.reached
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.utils.PlatformVerticalScrollbar
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.*
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.bg
import silentspace.shared.generated.resources.conversation
import silentspace.shared.generated.resources.style

@Composable
fun ServiceDetailsScreen(
    service: LessonService,
    onBack: () -> Unit,
    onConfirmBuy: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val neededLevel = CourseLevel.entries.firstOrNull { it.name == service.min_level }
    var isChecking by remember { mutableStateOf(false) }
    // The student's levels, when they are not high enough for this course
    var levelsTooLow by remember { mutableStateOf<List<StudentProgress>?>(null) }

    var trialAlreadyUsed by remember { mutableStateOf(false) }

    fun book() {
        if (service.is_trial) {
            scope.launch {
                isChecking = true
                // When we cannot tell, the server decides.
                val used = ProgressRepository.trialUsedOrNull()
                isChecking = false
                if (used == true) trialAlreadyUsed = true else onConfirmBuy()
            }
            return
        }
        if (neededLevel == null) {
            onConfirmBuy()
            return
        }
        scope.launch {
            isChecking = true
            // Read now, because the teacher may have just set it. When we cannot tell, the server decides.
            val levels = ProgressRepository.getOwnOrNull()
            isChecking = false
            if (levels == null || levels.reached(neededLevel)) onConfirmBuy() else levelsTooLow = levels
        }
    }

    if (trialAlreadyUsed) {
        AlertDialog(
            onDismissRequest = { trialAlreadyUsed = false },
            title = { Text("You already had your trial lesson", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark) },
            text = {
                Text(
                    "The trial lesson is once per student. You can go on with an individual lesson or a course.",
                    fontSize = 16.sp, lineHeight = 23.sp, color = TurquoiseDark
                )
            },
            confirmButton = {
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary)) {
                    Text("See the other courses", color = Color.White)
                }
            },
            dismissButton = { TextButton(onClick = { trialAlreadyUsed = false }) { Text("Close", color = TurquoisePrimary) } }
        )
    }

    levelsTooLow?.let { levels ->
        if (neededLevel != null) {
            LevelNeededDialog(
                needed = neededLevel,
                levels = levels,
                onOtherCourses = onBack,
                onClose = { levelsTooLow = null }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFFBF0))) {
        val isStyle = service.course_name.contains("MSA", ignoreCase = true)
        val bgResource = if (isStyle) Res.drawable.style else Res.drawable.bg
        
        Image(
            painter = painterResource(bgResource),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                // Only add padding if it's NOT the style.png background
                .then(if (isStyle) Modifier else Modifier.padding(48.dp))
                .alpha(0.2f),
            // Reverted to Crop for style.png, Fit for others
            contentScale = if (isStyle) ContentScale.Crop else ContentScale.Fit
        )

        Scaffold(
            backgroundColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text("Course Details", color = Color.White) },
                    backgroundColor = TurquoisePrimary,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    },
                    elevation = 4.dp
                )
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(24.dp)
                ) {
                    Text(
                        text = service.displayLabel,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoiseDark,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = service.course_name,
                        fontSize = 18.sp,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )

                    Text(
                        text = "Expiration Policy",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    Text(
                        text = "Expires in: ${service.validity_days ?: 30} days after purchase",
                        fontSize = 16.sp,
                        color = TurquoisePrimary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    Text(
                        text = "All lessons included in this course must be scheduled and completed before the expiration date. Any unused lessons remaining after this date will become inactive and can no longer be scheduled.",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )

                    Text(
                        text = "Description",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = service.description ?: "No description available.",
                        fontSize = 16.sp,
                        color = Color.Black,
                        modifier = Modifier.padding(bottom = 32.dp)
                    )

                    Button(
                        onClick = ::book,
                        enabled = !isChecking,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Book This Course", color = Color.White, fontSize = 18.sp)
                    }

                    Spacer(modifier = Modifier.height(50.dp))

                    if (service.course_name.contains("conversation", ignoreCase = true)) {
                        Image(
                            painter = painterResource(Res.drawable.conversation),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                }

                PlatformVerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    scrollState = scrollState
                )
            }
        }
    }
}

/** Tells a student, kindly, why they cannot buy this course yet and what to do. */
@Composable
private fun LevelNeededDialog(
    needed: CourseLevel,
    levels: List<StudentProgress>,
    onOtherCourses: () -> Unit,
    onClose: () -> Unit
) {
    val known = ArabicKind.entries.mapNotNull { kind -> levels.of(kind)?.let { "${it.level} in ${kind.title}" } }
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text("This course starts at level ${needed.name}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val style = LocalTextStyle.current.copy(fontSize = 16.sp, lineHeight = 23.sp, color = TurquoiseDark)
                Text("These lessons are real conversations in Arabic, so you need level ${needed.name} or higher to enjoy them.", style = style)
                Text(
                    if (known.isEmpty()) "Your teacher has not confirmed your level yet."
                    else "Your level now: ${known.joinToString(" and ")}.",
                    style = style, fontWeight = FontWeight.Bold
                )
                Text("Do you think you are already at ${needed.name} or higher? Ask your teacher to confirm your level, and you can book this course.", style = style)
                Text("New to Zeituna? Book a trial lesson first. Your teacher will find your level with you.", style = style)
            }
        },
        confirmButton = {
            Button(onClick = onOtherCourses, colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary)) {
                Text("See the other courses", color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Close", color = TurquoisePrimary) } }
    )
}
