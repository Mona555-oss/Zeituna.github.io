package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.LessonLinkRepository
import com.alfleyla.zeituna.data.lessonLinkIn
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import kotlinx.coroutines.launch

@Composable
fun JoinLessonButton(link: String, modifier: Modifier = Modifier) {
    val links = LocalUriHandler.current
    Button(
        onClick = { links.openUri(link) },
        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) { Text("Join the lesson", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

/** On the teacher's page: the one link used for all their lessons. */
@Composable
fun LessonLinkSection(onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    suspend fun load() {
        loadFailed = false
        try {
            saved = LessonLinkRepository.mine()
            text = saved ?: ""
            loaded = true
        } catch (e: Exception) {
            loadFailed = true
        }
    }
    LaunchedEffect(Unit) { load() }

    fun save() {
        val link = if (text.isBlank()) "" else lessonLinkIn(text)
        if (link == null) {
            isError = true
            message = "I cannot find a Zoom or Google Meet link here. Please copy it again."
            return
        }
        busy = true
        scope.launch {
            LessonLinkRepository.save(link)
                .onSuccess {
                    saved = link.ifEmpty { null }
                    text = link
                    isError = false
                    message = if (link.isEmpty()) "Link removed." else "Saved. Your students now see this link."
                    onSaved()
                }
                .onFailure { isError = true; message = it.message }
            busy = false
        }
    }

    CollapsibleSection(title = "My lesson link", initiallyExpanded = true) {
        when {
            loadFailed -> TextButton(onClick = { scope.launch { load() } }) { Text("Could not load your link. Try again", color = TurquoisePrimary) }
            !loaded -> Text("Loading...", color = SoftText, modifier = Modifier.padding(vertical = 8.dp))
            else -> Card(elevation = 1.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "One Google Meet or Zoom link for all your lessons. Students with a booked lesson get it by email and on their dashboard. If you change it, emails already sent still have the old link.",
                        fontSize = 15.sp, lineHeight = 22.sp, color = SoftText
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(3000); message = null },
                        label = { Text("Paste your link here") },
                        singleLine = true,
                        enabled = !busy,
                        colors = TextFieldDefaults.outlinedTextFieldColors(focusedBorderColor = TurquoisePrimary, focusedLabelColor = TurquoisePrimary),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                    message?.let {
                        Text(it, fontSize = 15.sp, color = if (isError) Color(0xFFB3261E) else TurquoisePrimary, modifier = Modifier.padding(top = 8.dp))
                    }
                    Button(
                        onClick = { save() },
                        enabled = !busy && text.trim() != (saved ?: ""),
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 12.dp)
                    ) { Text(if (busy) "Saving..." else "Save link", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
