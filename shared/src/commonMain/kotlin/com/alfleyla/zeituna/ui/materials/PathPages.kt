package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.CourseLesson
import com.alfleyla.zeituna.data.CourseLevel
import com.alfleyla.zeituna.data.courseLevel
import com.alfleyla.zeituna.data.models.StudentProgress
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.verb_go

private val LockedGrey = Color(0xFF6F756B)
private val LockedFill = Color(0xFFF3F2EA)

/** The whole road from A1 to C1, with the student's place on it. */
@Composable
fun PathPage(
    kind: ArabicKind,
    progress: StudentProgress?,
    isTeacher: Boolean,
    lessonsOf: (CourseLevel) -> List<CourseLesson>,
    done: Set<String>,
    width: Dp,
    onKind: (ArabicKind) -> Unit,
    onLessons: (CourseLevel) -> Unit
) {
    Text("My path in ${kind.title}", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Text(
        when {
            isTeacher -> "This is the path of your students. For you, every level is open."
            progress == null -> "Everyone starts here. Your teacher will confirm your level in your first lessons."
            else -> "When you finish a level, you take a test with your teacher and the next level opens."
        },
        fontSize = 16.sp, lineHeight = 23.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp)
    )
    KindSwitch(kind, onKind)
    Spacer(Modifier.height(22.dp))

    val current = progress?.courseLevel() ?: CourseLevel.A1
    CourseLevel.entries.forEach { level ->
        LevelStop(
            kind = kind,
            level = level,
            lessons = lessonsOf(level),
            isDone = !isTeacher && level < current,
            isCurrent = !isTeacher && level == current,
            isLocked = !isTeacher && level > current,
            bookDone = progress?.book_done == true,
            done = done,
            showPicture = width >= 480.dp,
            onLessons = { onLessons(level) }
        )
    }
}

@Composable
private fun LevelStop(
    kind: ArabicKind,
    level: CourseLevel,
    lessons: List<CourseLesson>,
    isDone: Boolean,
    isCurrent: Boolean,
    isLocked: Boolean,
    bookDone: Boolean,
    done: Set<String>,
    showPicture: Boolean,
    onLessons: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp).fillMaxHeight()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(52.dp)
                    .background(if (isLocked) LockedFill else TurquoisePrimary, CircleShape)
                    .border(2.dp, if (isLocked) LockedGrey.copy(alpha = 0.4f) else TurquoisePrimary, CircleShape)
            ) {
                when {
                    isDone -> Icon(Icons.Default.Check, contentDescription = "Finished", tint = Color.White)
                    isLocked -> Icon(Icons.Default.Lock, contentDescription = "Locked", tint = LockedGrey)
                    else -> Text(level.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
            if (!level.isLast) {
                Box(
                    Modifier.width(4.dp).weight(1f)
                        .background(if (isDone) TurquoisePrimary else TurquoisePrimary.copy(alpha = 0.2f))
                )
            }
        }
        Card(
            elevation = if (isCurrent) 4.dp else if (isLocked) 0.dp else 2.dp,
            shape = CardShape,
            border = if (isCurrent) BorderStroke(2.dp, TurquoisePrimary) else CardBorder,
            backgroundColor = if (isLocked) LockedFill else Color.White,
            modifier = Modifier.weight(1f).padding(start = 12.dp, bottom = 16.dp)
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (isCurrent) Text("You are here", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                    Text(
                        "${level.name}  ${level.title}", fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold,
                        color = if (isLocked) SoftText else TurquoiseDark
                    )
                    Text(level.goal, fontSize = 15.sp, lineHeight = 22.sp, color = SoftText, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    if (isLocked) {
                        val before = CourseLevel.entries[level.ordinal - 1]
                        Text("Opens after the ${before.name} test", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = LockedGrey)
                    } else {
                        LevelSteps(kind, level, lessons, isDone, isCurrent && bookDone, done, onLessons)
                    }
                }
                if (isCurrent && showPicture) {
                    Image(
                        painterResource(Res.drawable.verb_go), contentDescription = null,
                        modifier = Modifier.padding(start = 12.dp).size(120.dp)
                    )
                }
            }
        }
    }
}

/** What a student does in one level: lessons, a book and a test. */
@Composable
private fun LevelSteps(
    kind: ArabicKind,
    level: CourseLevel,
    lessons: List<CourseLesson>,
    isDone: Boolean,
    bookDone: Boolean,
    done: Set<String>,
    onLessons: () -> Unit
) {
    level.book(kind)?.let { Step(it, isDone || bookDone) }
    if (level.isLast) Step("A new topic of your choice in every lesson", false)
    level.next?.let { Step("Test with your teacher, then ${it.name} opens", isDone) }

    if (lessons.isNotEmpty()) {
        Text(
            practiceLine(lessons, done), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary,
            modifier = Modifier.padding(top = 10.dp)
        )
        GameButton("Open the lessons", onClick = onLessons)
    } else if (!isDone) {
        Text(
            "In this level you practise with the material your teacher gives you.",
            fontSize = 14.sp, lineHeight = 20.sp, color = SoftText, modifier = Modifier.padding(top = 10.dp)
        )
    }
}

@Composable
private fun Step(text: String, isDone: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        if (isDone) {
            Icon(Icons.Default.CheckCircle, contentDescription = "Done", tint = TurquoisePrimary, modifier = Modifier.size(20.dp))
        } else {
            Box(Modifier.size(20.dp).border(2.dp, TurquoisePrimary.copy(alpha = 0.45f), CircleShape))
        }
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = TurquoiseDark, modifier = Modifier.padding(start = 10.dp))
    }
}
