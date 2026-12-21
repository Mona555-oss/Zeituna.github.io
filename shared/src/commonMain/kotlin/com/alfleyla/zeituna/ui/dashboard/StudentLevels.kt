package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.CourseLevel
import com.alfleyla.zeituna.data.courseKind
import com.alfleyla.zeituna.data.courseLevel
import com.alfleyla.zeituna.data.models.StudentProgress
import com.alfleyla.zeituna.data.models.TeacherStudent
import com.alfleyla.zeituna.data.of
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import com.alfleyla.zeituna.ui.materials.KindSwitch

/** On the student's page: a short look at the road from A1 to C1. Opens the materials. */
@Composable
fun PathCard(kind: ArabicKind, progress: List<StudentProgress>, onClick: () -> Unit) {
    val current = progress.of(kind)?.courseLevel()
    Card(
        elevation = 2.dp, shape = CardShape, border = CardBorder,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "My path in ${kind.title}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark,
                    modifier = Modifier.weight(1f)
                )
                Text("Open", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
            }
            Text(
                current?.let { "You are at ${it.name}: ${it.title}" } ?: "Your teacher will set your level in your first lessons.",
                fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CourseLevel.entries.forEach { level ->
                    val reached = current != null && level <= current
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                .background(TurquoisePrimary.copy(alpha = if (reached) 1f else 0.18f))
                        )
                        Text(
                            level.name, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            color = if (reached) TurquoisePrimary else SoftText, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Adds a student who has not booked yet, by the email of their Zeituna account. */
@Composable
fun AddStudentBox(onAdd: (email: String, done: (error: String?) -> Unit) -> Unit) {
    var email by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun add() {
        if (busy || email.isBlank()) return
        if (!email.contains("@")) {
            error = "Please write the whole email."
            return
        }
        busy = true
        error = null
        onAdd(email) { e ->
            busy = false
            error = e
            if (e == null) email = ""
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp)) {
        Text("Add a student by email", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
        Text(
            "For a student who has not booked with you yet. They need a Zeituna account with this email.",
            fontSize = 14.sp, lineHeight = 20.sp, color = SoftText
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; error = null },
                label = { Text("Student's email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                colors = TextFieldDefaults.outlinedTextFieldColors(focusedBorderColor = TurquoisePrimary, focusedLabelColor = TurquoisePrimary),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { add() },
                enabled = !busy && email.isNotBlank(),
                colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(start = 8.dp, top = 8.dp).height(52.dp)
            ) { Text(if (busy) "Adding..." else "Add", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
        error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFFB3261E), modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
fun StudentLevelCard(student: TeacherStudent, onLessons: () -> Unit, onClick: () -> Unit) {
    val levels = ArabicKind.entries.mapNotNull { kind ->
        student.progress.of(kind)?.let { "${kind.title} ${it.level}" + if (it.book_done) ", ready for the test" else "" }
    }
    Card(
        elevation = 2.dp, shape = CardShape, border = CardBorder,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(student.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                if (student.courses.isNotEmpty()) {
                    Text(student.courses.joinToString(", "), fontSize = 14.sp, lineHeight = 20.sp, color = SoftText)
                }
                Text(
                    if (levels.isEmpty()) "No level yet" else levels.joinToString("  |  "),
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (levels.isEmpty()) SoftText else TurquoisePrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("Set level", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                }
                OutlinedButton(
                    onClick = onLessons, shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("Lessons", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary) }
            }
        }
    }
}

@Composable
fun StudentLevelDialog(student: TeacherStudent, onDismiss: () -> Unit, onSave: (StudentProgress) -> Unit) {
    var kind by remember {
        mutableStateOf(
            student.courses.firstNotNullOfOrNull { courseKind(it) }
                ?: ArabicKind.entries.firstOrNull { student.progress.of(it) != null }
                ?: ArabicKind.Egyptian
        )
    }
    val saved = student.progress.of(kind)
    var level by remember(kind) { mutableStateOf(saved?.courseLevel() ?: CourseLevel.A1) }
    var bookDone by remember(kind) { mutableStateOf(saved?.book_done == true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(student.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Text("The student sees this level on their path.", fontSize = 15.sp, color = SoftText, modifier = Modifier.padding(top = 2.dp))
                KindSwitch(kind) { kind = it }

                Text(
                    "Level now", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark,
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    CourseLevel.entries.forEach { option ->
                        val chosen = option == level
                        OutlinedButton(
                            onClick = {
                                if (!chosen) {
                                    level = option
                                    bookDone = false
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                backgroundColor = if (chosen) TurquoisePrimary else Color.White,
                                contentColor = if (chosen) Color.White else TurquoisePrimary
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(option.name, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Text(level.goal, fontSize = 14.sp, lineHeight = 20.sp, color = SoftText, modifier = Modifier.padding(top = 8.dp))

                level.book(kind)?.let { book ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 10.dp).clickable { bookDone = !bookDone }.padding(end = 8.dp)
                    ) {
                        Checkbox(
                            checked = bookDone, onCheckedChange = { bookDone = it },
                            colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary)
                        )
                        Text("Finished $book", fontSize = 15.sp, color = TurquoiseDark)
                    }
                }
                level.next?.let { next ->
                    OutlinedButton(
                        onClick = {
                            level = next
                            bookDone = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text("Passed the ${level.name} test: open ${next.name}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", fontSize = 16.sp, color = SoftText) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(StudentProgress(kind.id, level.name, bookDone)) },
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Save ${kind.title} ${level.name}", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
