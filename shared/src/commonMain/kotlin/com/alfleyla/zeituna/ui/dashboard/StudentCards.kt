package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.models.Booking
import com.alfleyla.zeituna.data.models.LessonEvent
import com.alfleyla.zeituna.data.models.formatMoney
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import com.alfleyla.zeituna.utils.DateTimeUtils
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.sub_sub_icon

private val Cream = Color(0xFFFFFBF0)

private fun String.capitalWord() = lowercase().replaceFirstChar { it.uppercase() }
private fun LocalDate.shortMonth() = month.name.take(3).capitalWord()
private fun LocalDate.pretty() = "$dayOfMonth ${shortMonth()} $year"

private fun prettyDay(timestamp: String?): String? = try {
    timestamp?.let { LocalDate.parse(it.take(10)).pretty() }
} catch (e: IllegalArgumentException) {
    null
}

/** The start of a lesson in the student's own time zone. */
@Composable
private fun localStart(lesson: LessonEvent): LocalDateTime? =
    remember(lesson.date, lesson.start, lesson.teacher_timezone) {
        DateTimeUtils.convertTeacherToLocal(
            dateStr = lesson.date,
            timeStr = lesson.start,
            teacherTZStr = lesson.teacher_timezone ?: "Europe/Madrid",
            localTZ = DateTimeUtils.safeTimeZone(null)
        )
    }

@Composable
fun WelcomeCard(
    name: String?,
    email: String?,
    credits: Double?,
    width: Dp,
    onCreditsClick: () -> Unit,
    onBookClick: () -> Unit
) {
    val wide = width >= 600.dp
    Card(
        elevation = 3.dp,
        shape = CardShape,
        backgroundColor = TurquoisePrimary,
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(if (wide) 24.dp else 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(36.dp)).background(Cream),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(Res.drawable.sub_sub_icon),
                        contentDescription = null,
                        modifier = Modifier.size(58.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                    val firstName = name?.trim()?.substringBefore(" ").orEmpty()
                    Text(
                        text = if (firstName.isEmpty()) "Welcome" else "Welcome, $firstName",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    email?.let {
                        Text(it, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    credits?.let {
                        Text(
                            text = "Credits: ${formatMoney(it)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TurquoiseDark.copy(alpha = 0.35f))
                                .clickable(onClick = onCreditsClick)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
                if (wide) BookButton(onBookClick, Modifier)
            }
            if (!wide) BookButton(onBookClick, Modifier.fillMaxWidth().padding(top = 16.dp))
        }
    }
}

@Composable
private fun BookButton(onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(backgroundColor = Cream, contentColor = TurquoiseDark),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text("Book a course", fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun UpcomingLessonCard(lesson: LessonEvent, link: String?, modifier: Modifier, onCancelClick: () -> Unit) {
    val start = localStart(lesson)
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
        Column {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TurquoisePrimary.copy(alpha = 0.12f))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = start?.date?.dayOfMonth?.toString() ?: lesson.date.takeLast(2),
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoisePrimary
                    )
                    Text(
                        text = start?.date?.shortMonth() ?: lesson.date.take(7),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        color = TurquoiseDark
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        text = lesson.service_name ?: "Lesson",
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoiseDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            start?.date?.dayOfWeek?.name?.capitalWord(),
                            (start?.time?.toString() ?: lesson.start).take(5)
                        ).joinToString(", "),
                        fontSize = 15.sp,
                        color = SoftText
                    )
                    if (lesson.in_progress) Text("Now", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                }
                if (!lesson.in_progress) TextButton(onClick = onCancelClick) {
                    Text("Cancel", fontSize = 13.sp, color = TurquoisePrimary)
                }
            }
            if (link != null) JoinLessonButton(link, Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp))
        }
    }
}

@Composable
fun CourseCard(booking: Booking, modifier: Modifier, onScheduleClick: () -> Unit) {
    val left = booking.remaining_lessons
    val total = maxOf(booking.service?.count ?: 0, left)
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = booking.service?.course_name ?: "Course",
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TurquoiseDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$left of $total lessons left to schedule",
                fontSize = 14.sp,
                color = SoftText,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            )
            LinearProgressIndicator(
                progress = if (total > 0) (total - left).toFloat() / total else 0f,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = TurquoisePrimary,
                backgroundColor = TurquoisePrimary.copy(alpha = 0.15f)
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = prettyDay(booking.expires_at)?.let { "Valid until $it" }.orEmpty(),
                    fontSize = 13.sp,
                    color = SoftText,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Button(
                    onClick = onScheduleClick,
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Schedule", color = Color.White)
                }
            }
        }
    }
}

/** Past lessons: two tabs in one card, so old lessons do not push the important things away. */
@Composable
fun LessonHistory(completed: List<LessonEvent>, cancelled: List<LessonEvent>) {
    var tab by remember { mutableStateOf(0) }
    var showAll by remember(tab) { mutableStateOf(false) }
    val lessons = if (tab == 0) completed else cancelled

    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Column {
            TabRow(selectedTabIndex = tab, backgroundColor = Color.White, contentColor = TurquoisePrimary) {
                listOf("Completed (${completed.size})", "Cancelled (${cancelled.size})").forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                        unselectedContentColor = SoftText
                    )
                }
            }
            if (lessons.isEmpty()) {
                Text(
                    text = if (tab == 0) "Your completed lessons will appear here." else "You have no cancelled lessons.",
                    fontSize = 14.sp,
                    color = SoftText,
                    modifier = Modifier.padding(20.dp)
                )
            }
            (if (showAll) lessons else lessons.take(4)).forEachIndexed { index, lesson ->
                if (index > 0) Divider(modifier = Modifier.padding(horizontal = 16.dp))
                HistoryRow(lesson)
            }
            if (lessons.size > 4) {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (showAll) "Show fewer" else "Show all ${lessons.size}", color = TurquoisePrimary)
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(lesson: LessonEvent) {
    val start = localStart(lesson)
    val returned = when (lesson.cancel_result) {
        "full" -> "Lesson returned"
        "half" -> "${formatMoney(lesson.cancel_credits ?: 0.0)} credits issued"
        "none" -> "Late cancellation"
        else -> null
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(lesson.service_name ?: "Lesson", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            Text(
                text = (start?.date?.pretty() ?: lesson.date) + ", " + (start?.time?.toString() ?: lesson.start).take(5),
                fontSize = 13.sp,
                color = SoftText
            )
            lesson.unschedule_reason?.takeIf { it.isNotBlank() }?.let {
                Text("Reason: $it", fontSize = 13.sp, color = SoftText)
            }
        }
        returned?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary) }
    }
}

@Composable
fun EmptyCard(text: String) {
    Card(elevation = 0.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 15.sp, color = SoftText, modifier = Modifier.padding(20.dp))
    }
}
