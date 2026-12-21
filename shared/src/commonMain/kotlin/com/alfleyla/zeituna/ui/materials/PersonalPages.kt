package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.PersonalLesson
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText

/** The student's personal lessons. [lessons] is null while they load or when they could not be loaded. */
@Composable
fun MadeForYouPage(
    lessons: List<PersonalLesson>?,
    failed: Boolean,
    message: String?,
    onOpen: (PersonalLesson) -> Unit,
    onPackages: () -> Unit,
    onRetry: () -> Unit
) {
    Text("Made for you", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Text(
        "Your teacher prepares these lessons and games just for you, about the things you talk about in class.",
        fontSize = 16.sp, lineHeight = 23.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
    )
    message?.let {
        Text(it, fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFB3261E), modifier = Modifier.padding(bottom = 12.dp))
    }
    when {
        lessons == null && failed -> {
            Text("The lessons could not be loaded.", fontSize = 16.sp, color = TurquoiseDark)
            OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) { Text("Try again", color = TurquoisePrimary) }
        }
        lessons == null -> Text("Loading...", fontSize = 16.sp, color = SoftText)
        lessons.isEmpty() -> Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Nothing here yet. After your classes, your teacher will add lessons made just for you.",
                fontSize = 16.sp, lineHeight = 23.sp, color = TurquoiseDark, modifier = Modifier.padding(18.dp)
            )
        }
        else -> lessons.forEach { lesson ->
            Card(
                elevation = 2.dp, shape = CardShape, border = CardBorder,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clickable { if (lesson.can_open) onOpen(lesson) else onPackages() }
            ) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lesson.title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                        lesson.practises?.let {
                            Text("Practises: $it", fontSize = 15.sp, lineHeight = 21.sp, color = TurquoisePrimary, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text(
                            if (lesson.can_open) lesson.day else "${lesson.day}. Comes with a lesson package. See the packages",
                            fontSize = 14.sp, lineHeight = 20.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (lesson.can_open) {
                        Text("Open", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(start = 12.dp))
                    } else {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = SoftText, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}
