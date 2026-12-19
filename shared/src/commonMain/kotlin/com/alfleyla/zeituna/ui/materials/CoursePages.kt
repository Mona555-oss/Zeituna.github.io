package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.CourseLesson
import com.alfleyla.zeituna.data.HomeworkTask
import com.alfleyla.zeituna.data.egyptianA1Lessons
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.theme.arabicFont
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardGrid
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SectionTitle
import com.alfleyla.zeituna.ui.SoftText
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.conversation

@Composable
fun ArabicText(text: String, size: Int, center: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = arabicFont(),
            fontWeight = FontWeight.Bold,
            fontSize = size.sp,
            lineHeight = (size * 1.5).sp,
            textDirection = TextDirection.Rtl,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
            color = TurquoiseDark
        )
    )
}

/** How a phrase sounds, in Latin letters. */
@Composable
fun SoundText(text: String, center: Boolean = false) {
    Text(
        text = text,
        fontFamily = arabicFont(),
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TurquoisePrimary,
        textAlign = if (center) TextAlign.Center else TextAlign.Start
    )
}

private fun practiceLine(lessons: List<CourseLesson>, done: Set<String>): String {
    val all = lessons.flatMap { it.practiceIds }
    return "${all.count { it in done }} of ${all.size} activities done"
}

/** The three parts of the materials. */
@Composable
fun MaterialsHome(
    width: Dp,
    done: Set<String>,
    onCourse: () -> Unit,
    onMedia: () -> Unit,
    onVerbs: () -> Unit
) {
    val wide = width >= 600.dp
    Text("What would you like to practise?", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Spacer(Modifier.height(18.dp))

    Card(
        elevation = 3.dp,
        shape = CardShape,
        border = CardBorder,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCourse)
    ) {
        Row(modifier = Modifier.padding(if (wide) 24.dp else 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("My course", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Text(
                    "Egyptian Arabic, level A1. Phrases, games and homework for every lesson.",
                    fontSize = 16.sp, lineHeight = 23.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    practiceLine(egyptianA1Lessons, done),
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 12.dp)
                )
            }
            if (wide) {
                Image(
                    painter = painterResource(Res.drawable.conversation),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 24.dp).width(250.dp).height(178.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    val parts = listOf(
        MaterialsPart(Icons.Default.PlayArrow, "Learn with media", "Watch short videos, answer the questions and earn discounts.", null, onMedia),
        MaterialsPart(Icons.Default.Star, "Verb trainer", "Egyptian Arabic verbs with examples and practice.", "Coming soon", onVerbs)
    )
    CardGrid(parts, if (wide) 2 else 1) { part, modifier ->
        Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier.clickable(onClick = part.onClick)) {
            Row(modifier = Modifier.padding(18.dp)) {
                Icon(part.icon, contentDescription = null, tint = TurquoisePrimary, modifier = Modifier.size(32.dp))
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(part.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                    Text(part.text, fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))
                    part.note?.let {
                        Text(it, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}

private class MaterialsPart(val icon: ImageVector, val title: String, val text: String, val note: String?, val onClick: () -> Unit)

@Composable
fun CourseLessonsPage(done: Set<String>, onLesson: (CourseLesson) -> Unit) {
    Text("Egyptian Arabic, level A1", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Text("Use these pages after each lesson with your teacher.", fontSize = 16.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        egyptianA1Lessons.forEach { lesson ->
            Card(
                elevation = 2.dp, shape = CardShape, border = CardBorder,
                modifier = Modifier.fillMaxWidth().clickable { onLesson(lesson) }
            ) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(lesson.number.toString(), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                    Column(modifier = Modifier.weight(1f).padding(start = 18.dp)) {
                        Text(lesson.title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                        Text(lesson.summary, fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 2.dp))
                        Text(practiceLine(listOf(lesson), done), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
    Text("More lessons are coming soon.", fontSize = 16.sp, color = SoftText, modifier = Modifier.padding(top = 20.dp))
}

@Composable
fun VerbTrainerPage() {
    Text("Verb trainer", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Coming soon", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
            Text(
                "Here you will find the most useful Egyptian Arabic verbs, with their forms, everyday examples and practice games.",
                fontSize = 16.sp, lineHeight = 23.sp, color = SoftText, modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

enum class LessonGame(val title: String, val text: String) {
    Match("Find the pairs", "Match each phrase with its meaning."),
    Situations("What do you say?", "Choose the right phrase for the moment."),
    WordOrder("Build the sentence", "Put the words in the right order.");

    fun idIn(lesson: CourseLesson) = when (this) {
        Match -> lesson.matchId
        Situations -> lesson.situationsId
        WordOrder -> lesson.wordOrderId
    }
}

@Composable
fun LessonPage(
    lesson: CourseLesson,
    width: Dp,
    done: Set<String>,
    onGame: (LessonGame) -> Unit,
    onHomework: (HomeworkTask, Boolean) -> Unit
) {
    val columns = if (width >= 600.dp) 2 else 1
    Text("Lesson ${lesson.number}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
    Text(lesson.title, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Text(lesson.summary, fontSize = 16.sp, lineHeight = 23.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))

    SectionTitle("Games")
    CardGrid(LessonGame.entries, if (columns == 2) 3 else 1) { game, modifier ->
        Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier.clickable { onGame(game) }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(game.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Text(game.text, fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))
                if (game.idIn(lesson) in done) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TurquoisePrimary, modifier = Modifier.size(18.dp))
                        Text("Done", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(start = 6.dp))
                    }
                } else {
                    Text("Play", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }

    SectionTitle("Homework")
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        lesson.homework.forEach { task -> HomeworkCard(task, task.id in done) { onHomework(task, it) } }
    }

    SectionTitle(lesson.dialogueTitle)
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        var showEnglish by remember { mutableStateOf(false) }
        Column(modifier = Modifier.padding(18.dp)) {
            lesson.dialogue.forEach { line ->
                Text(line.speaker, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SoftText)
                ArabicText(line.phrase.arabic, 22, modifier = Modifier.fillMaxWidth())
                SoundText(line.phrase.sound)
                if (showEnglish) Text(line.phrase.english, fontSize = 15.sp, lineHeight = 21.sp, color = TurquoiseDark)
                Spacer(Modifier.height(16.dp))
            }
            OutlinedButton(onClick = { showEnglish = !showEnglish }) {
                Text(if (showEnglish) "Hide the English" else "Show the English", fontSize = 15.sp, color = TurquoisePrimary)
            }
        }
    }

    SectionTitle("Phrases to remember")
    CardGrid(lesson.phrases, columns) { phrase, modifier ->
        Card(elevation = 1.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                ArabicText(phrase.arabic, 24, modifier = Modifier.fillMaxWidth())
                SoundText(phrase.sound)
                Text(phrase.english, fontSize = 15.sp, lineHeight = 21.sp, color = TurquoiseDark)
            }
        }
    }
}

@Composable
private fun HomeworkCard(task: HomeworkTask, done: Boolean, onDone: (Boolean) -> Unit) {
    val links = LocalUriHandler.current
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(task.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            Text(task.text, fontSize = 15.sp, lineHeight = 22.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))
            task.arabic?.let { ArabicText(it, 24, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) }
            task.recording?.let { recording ->
                Text(
                    recording.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary,
                    modifier = Modifier.clickable { links.openUri(recording.url) }.padding(vertical = 8.dp)
                )
                SoundText(recording.credit)
                Text(
                    "We recommend buying the book", fontSize = 15.sp, color = TurquoisePrimary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { links.openUri(recording.bookUrl) }.padding(vertical = 8.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp).clickable { onDone(!done) }.padding(end = 12.dp)
            ) {
                Checkbox(checked = done, onCheckedChange = onDone, colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary))
                Text(if (done) "Done" else "I did this", fontSize = 15.sp, color = TurquoiseDark)
            }
        }
    }
}
