package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.data.PersonalLesson
import com.alfleyla.zeituna.data.PersonalLessonRepository
import com.alfleyla.zeituna.data.models.TeacherStudent
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.SoftText
import com.alfleyla.zeituna.utils.platformPickFile
import com.alfleyla.zeituna.utils.platformShowHtml
import kotlinx.coroutines.launch

private val ErrorRed = Color(0xFFB3261E)

/** The teacher adds, opens and deletes the personal lessons of one student. */
@Composable
fun PersonalLessonsDialog(student: TeacherStudent, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var lessons by remember { mutableStateOf<List<PersonalLesson>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var practises by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf<String?>(null) }
    var html by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loadFailed = false
            lessons = try { PersonalLessonRepository.forStudent(student.user_id) } catch (e: Exception) { loadFailed = true; null }
        }
    }
    LaunchedEffect(student.user_id) { load() }

    fun pick() {
        error = null
        info = null
        platformPickFile(listOf("html", "htm")) { bytes, name ->
            if (bytes == null) return@platformPickFile
            html = bytes.decodeToString()
            fileName = name
            if (title.isBlank()) {
                title = (name ?: "").substringBeforeLast('.').replace('-', ' ').replace('_', ' ').trim()
                    .replaceFirstChar { it.uppercase() }.take(120)
            }
        }
    }

    fun upload() {
        val page = html ?: return
        if (title.isBlank()) {
            error = "Please give the lesson a title."
            return
        }
        busy = true
        error = null
        scope.launch {
            PersonalLessonRepository.add(student.user_id, title, practises, page)
                .onSuccess {
                    info = "Added. ${student.name} can see it now in Materials, Made for you."
                    title = ""
                    practises = ""
                    html = null
                    fileName = null
                    load()
                }
                .onFailure { error = it.message }
            busy = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("Personal lessons", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Text(
                    "For ${student.name}. Only this student sees them, while they have a lesson package.",
                    fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 2.dp)
                )

                Text("Add a lesson", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(top = 18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    OutlinedButton(onClick = { pick() }, enabled = !busy, shape = RoundedCornerShape(10.dp)) {
                        Text("Choose HTML file", color = TurquoisePrimary, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        fileName ?: "No file chosen", fontSize = 14.sp, lineHeight = 19.sp,
                        color = if (fileName == null) SoftText else TurquoiseDark, modifier = Modifier.padding(start = 10.dp)
                    )
                }
                val fieldColors = TextFieldDefaults.outlinedTextFieldColors(focusedBorderColor = TurquoisePrimary, focusedLabelColor = TurquoisePrimary)
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(120); error = null },
                    label = { Text("Title, such as My plans for the future") }, singleLine = true, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = practises, onValueChange = { practises = it.take(120) },
                    label = { Text("Practises (optional), such as A2, future tense") }, singleLine = true, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
                Button(
                    onClick = { upload() },
                    enabled = !busy && html != null,
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) { Text(if (busy) "Adding..." else "Add the lesson", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = ErrorRed, modifier = Modifier.padding(top = 6.dp)) }
                info?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = TurquoisePrimary, modifier = Modifier.padding(top = 6.dp)) }

                Text("Lessons so far", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
                val list = lessons
                when {
                    list == null && loadFailed -> TextButton(onClick = { load() }) { Text("Could not load them. Try again", color = TurquoisePrimary) }
                    list == null -> Text("Loading...", fontSize = 15.sp, color = SoftText)
                    list.isEmpty() -> Text("None yet.", fontSize = 15.sp, color = SoftText)
                    else -> list.forEach { lesson ->
                        Divider(color = TurquoisePrimary.copy(alpha = 0.15f))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lesson.title, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                                Text(
                                    listOfNotNull(lesson.day, lesson.practises).joinToString(", "),
                                    fontSize = 14.sp, lineHeight = 19.sp, color = SoftText
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    PersonalLessonRepository.open(lesson.id)
                                        .onSuccess { platformShowHtml(it, lesson.title) }
                                        .onFailure { error = it.message }
                                }
                            }) { Text("Open", color = TurquoisePrimary, fontWeight = FontWeight.Bold) }
                            if (askDelete == lesson.id) {
                                TextButton(onClick = {
                                    askDelete = null
                                    scope.launch {
                                        PersonalLessonRepository.delete(lesson.id).onSuccess { load() }.onFailure { error = it.message }
                                    }
                                }) { Text("Sure? Delete", color = ErrorRed, fontWeight = FontWeight.Bold) }
                            } else {
                                TextButton(onClick = { askDelete = lesson.id }) { Text("Delete", color = SoftText) }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", fontSize = 16.sp, color = TurquoisePrimary) }
                }
            }
        }
    }
}
