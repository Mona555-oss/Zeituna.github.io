package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.Phrase
import com.alfleyla.zeituna.data.SituationQuestion
import com.alfleyla.zeituna.data.WordOrderQuestion
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText

private const val BACK_TO_LESSON = "Back to the lesson"

internal val RightFill = Color(0xFFE3ECD2)
private val WrongFill = Color(0xFFF8E1DC)
private val WrongText = Color(0xFF8E2F20)

/** A card to tap in a game. */
@Composable
private fun AnswerCard(
    modifier: Modifier,
    fill: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        elevation = 0.dp,
        shape = CardShape,
        backgroundColor = fill,
        border = if (selected) BorderStroke(2.dp, TurquoisePrimary) else CardBorder,
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
internal fun Feedback(text: String, right: Boolean) {
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = if (right) TurquoisePrimary else WrongText,
        modifier = Modifier.padding(top = 14.dp)
    )
}

@Composable
fun GameButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
        modifier = Modifier.padding(top = 16.dp)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Progress(done: Int, total: Int) {
    LinearProgressIndicator(
        progress = if (total == 0) 0f else done.toFloat() / total,
        color = TurquoisePrimary,
        backgroundColor = TurquoisePrimary.copy(alpha = 0.15f),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp).height(8.dp)
    )
}

@Composable
internal fun GameFinished(backLabel: String, onAgain: () -> Unit, onBack: () -> Unit) {
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ArabicText("برافو!", 40)
            Text("Well done, you finished the game.", fontSize = 17.sp, color = SoftText, textAlign = TextAlign.Center)
            GameButton(backLabel, onClick = onBack)
            TextButton(onClick = onAgain, modifier = Modifier.padding(top = 4.dp)) {
                Text("Play again", fontSize = 16.sp, color = TurquoisePrimary)
            }
        }
    }
}

/** Tap an Arabic phrase, then its meaning. */
@Composable
fun MatchGame(pairs: List<Phrase>, onFinished: () -> Unit, onBack: () -> Unit, backLabel: String = BACK_TO_LESSON) {
    var round by remember { mutableStateOf(0) }
    key(round) {
        val left = remember { pairs.indices.shuffled() }
        val right = remember { pairs.indices.shuffled() }
        var matched by remember { mutableStateOf(emptySet<Int>()) }
        var arabic by remember { mutableStateOf<Int?>(null) }
        var english by remember { mutableStateOf<Int?>(null) }
        var lastRight by remember { mutableStateOf<Boolean?>(null) }

        fun compare() {
            val a = arabic ?: return
            val e = english ?: return
            lastRight = a == e
            if (a == e) {
                matched = matched + a
                if (matched.size == pairs.size) onFinished()
            }
            arabic = null
            english = null
        }

        Text("Tap a phrase, then tap what it means.", fontSize = 16.sp, color = SoftText)
        Progress(matched.size, pairs.size)

        if (matched.size == pairs.size) {
            GameFinished(backLabel, onAgain = { round++ }, onBack = onBack)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                left.zip(right).forEach { (a, e) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnswerCard(
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp),
                            fill = if (a in matched) RightFill else Color.White,
                            selected = arabic == a,
                            enabled = a !in matched,
                            onClick = { arabic = a; lastRight = null; compare() }
                        ) {
                            ArabicText(pairs[a].arabic, 24, center = true)
                        }
                        AnswerCard(
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp),
                            fill = if (e in matched) RightFill else Color.White,
                            selected = english == e,
                            enabled = e !in matched,
                            onClick = { english = e; lastRight = null; compare() }
                        ) {
                            Text(pairs[e].english, fontSize = 16.sp, color = TurquoiseDark, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            when (lastRight) {
                true -> Feedback("Right!", true)
                false -> Feedback("Not a pair. Try again.", false)
                null -> {}
            }
        }
    }
}

/** Choose what to say. A question answered wrongly comes back at the end. */
@Composable
fun SituationGame(
    questions: List<SituationQuestion>,
    onFinished: () -> Unit,
    onBack: () -> Unit,
    intro: String = "Choose the best thing to say.",
    backLabel: String = BACK_TO_LESSON
) {
    var round by remember { mutableStateOf(0) }
    key(round) {
        var queue by remember { mutableStateOf(questions.indices.toList()) }
        var turn by remember { mutableStateOf(0) }
        var chosen by remember { mutableStateOf<Phrase?>(null) }

        Text(intro, fontSize = 16.sp, color = SoftText)
        Progress(questions.size - queue.size, questions.size)

        if (queue.isEmpty()) {
            GameFinished(backLabel, onAgain = { round++ }, onBack = onBack)
        } else {
            val question = questions[queue.first()]
            val answer = question.options.first()
            val options = remember(turn) { question.options.shuffled() }

            Text(question.situation, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { option ->
                    AnswerCard(
                        modifier = Modifier.fillMaxWidth(),
                        fill = when {
                            chosen != null && option == answer -> RightFill
                            chosen == option -> WrongFill
                            else -> Color.White
                        },
                        selected = chosen == option,
                        enabled = chosen == null,
                        onClick = { chosen = option }
                    ) {
                        ArabicText(option.arabic, 26, center = true)
                        SoundText(option.sound, center = true)
                    }
                }
            }
            chosen?.let { picked ->
                val right = picked == answer
                Feedback(
                    if (right) "Right! ${answer.english}" else "The answer is “${answer.sound}”. This question will come back.",
                    right
                )
                GameButton("Next") {
                    queue = if (right) queue.drop(1) else queue.drop(1) + queue.first()
                    chosen = null
                    turn++
                    if (queue.isEmpty()) onFinished()
                }
            }
        }
    }
}

/** Put the words of a sentence in order, from right to left. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordOrderGame(questions: List<WordOrderQuestion>, onFinished: () -> Unit, onBack: () -> Unit, backLabel: String = BACK_TO_LESSON) {
    var round by remember { mutableStateOf(0) }
    key(round) {
        var index by remember { mutableStateOf(0) }

        Text("Tap the words in the right order. Arabic starts on the right.", fontSize = 16.sp, color = SoftText)
        Progress(index, questions.size)

        if (index >= questions.size) {
            GameFinished(backLabel, onAgain = { round++ }, onBack = onBack)
        } else key(index) {
            val question = questions[index]
            val words = question.words
            val shuffled = remember {
                var order = words.indices.shuffled()
                while (words.size > 1 && order == words.indices.toList()) order = words.indices.shuffled()
                order
            }
            var placed by remember { mutableStateOf(emptyList<Int>()) }
            var right by remember { mutableStateOf<Boolean?>(null) }

            Text(question.english, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    elevation = 0.dp,
                    shape = CardShape,
                    border = CardBorder,
                    backgroundColor = when (right) {
                        true -> RightFill
                        false -> WrongFill
                        null -> Color.White
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        placed.forEach { word ->
                            WordTile(words[word], enabled = right != true) {
                                placed = placed - word
                                right = null
                            }
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shuffled.filter { it !in placed }.forEach { word ->
                        WordTile(words[word], enabled = true) {
                            placed = placed + word
                            right = null
                        }
                    }
                }
            }

            when (right) {
                true -> Feedback("Right!", true)
                false -> Feedback("Not quite. Tap a word to take it back.", false)
                null -> {}
            }
            if (right == true) {
                GameButton("Next") {
                    index++
                    if (index >= questions.size) onFinished()
                }
            } else {
                GameButton("Check", enabled = placed.size == words.size) {
                    right = placed.map { words[it] } == words
                }
            }
        }
    }
}

@Composable
private fun WordTile(word: String, enabled: Boolean, onClick: () -> Unit) {
    AnswerCard(Modifier, fill = Color(0xFFFFFBF0), selected = false, enabled = enabled, onClick = onClick) {
        ArabicText(word, 26, center = true)
    }
}
