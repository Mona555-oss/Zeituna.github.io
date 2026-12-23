package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.data.MyReview
import com.alfleyla.zeituna.data.MyReviewState
import com.alfleyla.zeituna.data.ReviewRepository
import com.alfleyla.zeituna.data.StudentReview
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SectionTitle
import com.alfleyla.zeituna.ui.SoftText
import kotlinx.coroutines.launch

private val ErrorRed = Color(0xFFB3261E)
private val StarGold = Color(0xFFC58A00)
private val StarEmpty = Color(0xFFD5D5C8)

@Composable
private fun Stars(rating: Int, size: Dp = 20.dp) {
    Row {
        for (star in 1..5) {
            Icon(
                Icons.Default.Star,
                contentDescription = if (star == 1) "$rating out of 5 stars" else null,
                tint = if (star <= rating) StarGold else StarEmpty,
                modifier = Modifier.size(size)
            )
        }
    }
}

/** The student's words. Arabic runs from right to left, whatever the language of the page. */
@Composable
private fun ReviewText(text: String) {
    Text(
        text, fontSize = 16.sp, lineHeight = 23.sp, color = Color.Black,
        style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

/** On the student's page: write, change or delete the review. Hidden until the first lesson is over. */
@Composable
fun MyReviewSection(fullName: String?) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<MyReviewState?>(null) }
    var writing by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        // Without an answer the section stays as it was: the rest of the page does not need it.
        try { state = ReviewRepository.mine() } catch (e: Exception) { }
    }
    LaunchedEffect(Unit) { load() }

    val current = state ?: return
    val review = current.review
    if (!current.can_write && review == null) return

    SectionTitle(if (review == null) "Write a review" else "My review")
    Card(elevation = 0.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            if (review == null) {
                Text(
                    "How are your lessons going? Your review helps other students choose.",
                    fontSize = 16.sp, lineHeight = 23.sp, color = SoftText
                )
                Button(
                    onClick = { writing = true },
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(top = 12.dp)
                ) { Text("Write a review", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            } else {
                Stars(review.rating)
                ReviewText(review.body)
                Text(review.shown_name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(top = 6.dp))
                Text(
                    when (review.status) {
                        "shown" -> "Your review is on the Zeituna home page. Thank you!"
                        "private" -> "Your teacher has read your review. It is not shown on the website."
                        else -> "Thank you! Your teacher will read your review before it appears on the website."
                    },
                    fontSize = 14.sp, lineHeight = 20.sp, color = SoftText, modifier = Modifier.padding(top = 10.dp)
                )
                Row(modifier = Modifier.padding(top = 6.dp)) {
                    if (current.can_write) {
                        TextButton(onClick = { writing = true }) { Text("Change", color = TurquoisePrimary, fontWeight = FontWeight.Bold) }
                    }
                    TextButton(onClick = {
                        if (!askDelete) {
                            askDelete = true
                        } else {
                            askDelete = false
                            scope.launch {
                                ReviewRepository.deleteMine().onSuccess { error = null; load() }.onFailure { error = it.message }
                            }
                        }
                    }) {
                        if (askDelete) Text("Sure? Delete", color = ErrorRed, fontWeight = FontWeight.Bold)
                        else Text("Delete", color = SoftText)
                    }
                }
            }
            error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = ErrorRed, modifier = Modifier.padding(top = 6.dp)) }
        }
    }

    if (writing) {
        WriteReviewDialog(
            old = review,
            firstName = fullName.orEmpty().trim().substringBefore(' ').take(ReviewRepository.MAX_NAME),
            onDismiss = { writing = false },
            onSaved = {
                writing = false
                askDelete = false
                error = null
                scope.launch { load() }
            }
        )
    }
}

@Composable
private fun WriteReviewDialog(old: MyReview?, firstName: String, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rating by remember { mutableStateOf(old?.rating ?: 0) }
    var body by remember { mutableStateOf(old?.body ?: "") }
    var name by remember { mutableStateOf(old?.shown_name ?: firstName) }
    var agree by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun send() {
        error = when {
            rating == 0 -> "Please choose 1 to 5 stars."
            body.trim().length < ReviewRepository.MIN_LENGTH -> "Please write a few words about your lessons."
            name.isBlank() -> "Please write the name to show."
            !agree -> "Please agree that your review can appear on the website."
            else -> null
        }
        if (error != null) return
        busy = true
        scope.launch {
            ReviewRepository.save(rating, body, name, agree).onSuccess { onSaved() }.onFailure { error = it.message }
            busy = false
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(if (old == null) "Write a review" else "Change my review", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    for (star in 1..5) {
                        IconButton(onClick = { rating = star; error = null }) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = if (star == 1) "1 star" else "$star stars",
                                tint = if (star <= rating) StarGold else StarEmpty,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
                val fieldColors = TextFieldDefaults.outlinedTextFieldColors(focusedBorderColor = TurquoisePrimary, focusedLabelColor = TurquoisePrimary)
                OutlinedTextField(
                    value = body, onValueChange = { body = it.take(ReviewRepository.MAX_LENGTH); error = null },
                    label = { Text("How are your lessons?") }, colors = fieldColors,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 130.dp)
                )
                Text("${body.length} of ${ReviewRepository.MAX_LENGTH}", fontSize = 13.sp, color = SoftText, modifier = Modifier.align(Alignment.End))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(ReviewRepository.MAX_NAME); error = null },
                    label = { Text("Name to show") }, singleLine = true, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { agree = !agree; error = null }
                ) {
                    Checkbox(
                        checked = agree, onCheckedChange = { agree = it; error = null },
                        colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary)
                    )
                    Text(
                        "My stars, my words and this name can appear on the Zeituna home page, where everyone can see them.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = Color.Black
                    )
                }
                Text(
                    "Your teacher reads each review first. You can change or delete yours at any time.",
                    fontSize = 14.sp, lineHeight = 20.sp, color = SoftText, modifier = Modifier.padding(top = 8.dp)
                )
                error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = ErrorRed, modifier = Modifier.padding(top = 8.dp)) }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel", fontSize = 16.sp, color = TurquoisePrimary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { send() }, enabled = !busy,
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(if (busy) "Sending..." else "Send", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** On the teacher's page: read the reviews and choose which ones the home page shows. */
@Composable
fun TeacherReviewsSection() {
    val scope = rememberCoroutineScope()
    var reviews by remember { mutableStateOf<List<StudentReview>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loadFailed = false
        try { reviews = ReviewRepository.forTeacher() } catch (e: Exception) { loadFailed = true }
    }
    LaunchedEffect(Unit) { load() }

    val list = reviews
    val waiting = list.orEmpty().count { it.status == "waiting" }
    CollapsibleSection(title = if (waiting > 0) "Student reviews ($waiting new)" else "Student reviews", initiallyExpanded = true) {
        Column(modifier = Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = ErrorRed) }
            when {
                loadFailed -> TextButton(onClick = { scope.launch { load() } }) { Text("Could not load the reviews. Try again", color = TurquoisePrimary) }
                list == null -> Text("Loading...", color = SoftText)
                list.isEmpty() -> Text("No reviews yet. Students can write one on their page after their first lesson.")
                else -> list.forEach { review ->
                    TeacherReviewCard(review, enabled = !busy) { show ->
                        busy = true
                        scope.launch {
                            error = ReviewRepository.setShown(review, show).exceptionOrNull()?.message
                            load()
                            busy = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherReviewCard(review: StudentReview, enabled: Boolean, onChoose: (Boolean) -> Unit) {
    Card(elevation = 1.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Stars(review.rating)
            ReviewText(review.body)
            Text(
                if (review.student == review.shown_name) review.shown_name else "${review.shown_name} (student: ${review.student})",
                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                when (review.status) {
                    "shown" -> "On the website"
                    "private" -> "Private: only you and the student see it"
                    else -> "New: not on the website yet"
                },
                fontSize = 14.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp)
            )
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (review.status != "shown") {
                    Button(
                        onClick = { onChoose(true) }, enabled = enabled,
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Show on website") }
                }
                if (review.status != "private") {
                    OutlinedButton(onClick = { onChoose(false) }, enabled = enabled, shape = RoundedCornerShape(10.dp)) {
                        Text("Keep private", color = TurquoisePrimary)
                    }
                }
            }
        }
    }
}
