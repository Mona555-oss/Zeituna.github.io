package com.alfleyla.zeituna.ui.materials

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.Person
import com.alfleyla.zeituna.data.Verb
import com.alfleyla.zeituna.data.a1Verbs
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.*
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The teacher's own drawing of Zeituna, doing the verb. */
private val Verb.picture: DrawableResource
    get() = when (id) {
        "love" -> Res.drawable.verb_love
        "go" -> Res.drawable.verb_go
        "write" -> Res.drawable.verb_write
        "drink" -> Res.drawable.verb_drink
        "eat" -> Res.drawable.verb_eat
        "wake" -> Res.drawable.verb_wake
        "take" -> Res.drawable.verb_take
        "goout" -> Res.drawable.verb_goout
        "read" -> Res.drawable.verb_read
        "do" -> Res.drawable.verb_do
        "sleep" -> Res.drawable.verb_sleep
        else -> error("No picture for the verb $id")
    }

/** "Zeituna drinks" */
private val Verb.zeitunaDoes get() = "Zeituna" + english(Person.She, past = false).removePrefix("she") +
        if (id == "do") " the homework" else ""

@Composable
fun VerbPicture(verb: Verb, size: Dp) {
    Image(painterResource(verb.picture), contentDescription = verb.zeitunaDoes, modifier = Modifier.size(size))
}

/** The English is hidden until the student asks for it: the picture already shows the verb. */
@Composable
private fun EnglishHint(text: String, shown: Boolean, onShown: (Boolean) -> Unit) {
    if (shown) Text(text, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    SmallButton(if (shown) "Hide English" else "View English") { onShown(!shown) }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(vertical = 8.dp)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
    }
}

private const val ROUNDS = 8
private const val BALLOONS = 4
private const val SECONDS_TO_RISE = 13f
private val BalloonWidth = 136.dp
private val BalloonHeight = 150.dp
private val SkyHeight = 350.dp
private val BalloonColors = listOf(Color(0xFFF0B2A2), Color(0xFFA9D0CC), Color(0xFFF3D77E), Color(0xFFCDD67C))

/** Zeituna does something; pop the balloon with the right verb. A verb answered wrongly comes back at the end. */
@Composable
fun BalloonGame(kind: ArabicKind, width: Dp, onBack: () -> Unit) {
    var round by remember { mutableStateOf(0) }
    var moving by remember { mutableStateOf(true) }
    var english by remember { mutableStateOf(false) }
    key(round) {
        var queue by remember { mutableStateOf(a1Verbs.shuffled().take(ROUNDS)) }
        var turn by remember { mutableStateOf(0) }

        Text("Look at Zeituna and pop the right balloon.", fontSize = 16.sp, color = SoftText)
        Progress(ROUNDS - queue.size, ROUNDS)

        if (queue.isEmpty()) {
            GameFinished(BACK_TO_VERBS, onAgain = { round++ }, onBack = onBack)
        } else key(turn) {
            val verb = queue.first()
            val choices = remember { (a1Verbs.filter { it != verb }.shuffled().take(BALLOONS - 1) + verb).shuffled() }
            var popped by remember { mutableStateOf(emptySet<Verb>()) }
            var lastWrong by remember { mutableStateOf<Verb?>(null) }
            val found = verb in popped

            Row(verticalAlignment = Alignment.CenterVertically) {
                VerbPicture(verb, 140.dp)
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    EnglishHint(verb.zeitunaDoes, english) { english = it }
                    if (found) {
                        ArabicText(verb.table(kind).present[Person.She.ordinal].arabic, 28, color = TurquoisePrimary)
                    } else {
                        SmallButton(if (moving) "Stop the balloons" else "Move the balloons") { moving = !moving }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Sky(width, moving = moving && !found, linedUp = !moving) { index ->
                val choice = choices[index]
                val form = choice.table(kind).present[Person.She.ordinal]
                Balloon(form.arabic, BalloonColors[index % BalloonColors.size], popped = choice in popped, enabled = !found) {
                    popped = popped + choice
                    lastWrong = choice.takeIf { it != verb }
                }
            }

            val wrong = lastWrong
            if (found) {
                val form = verb.table(kind).present[Person.She.ordinal]
                Feedback("Right! ${form.sound}", true)
                GameButton("Next") {
                    val missed = popped.size > 1
                    queue = if (missed) queue.drop(1) + verb else queue.drop(1)
                    turn++
                }
            } else if (wrong != null) {
                val form = wrong.table(kind).present[Person.She.ordinal]
                Feedback("“${form.sound}” means “${wrong.english(Person.She, past = false)}”. Try again.", false)
            }
        }
    }
}

/** Balloons that rise slowly, and start again from the bottom. Lined up, all of them can be seen at once. */
@Composable
private fun Sky(width: Dp, moving: Boolean, linedUp: Boolean, balloon: @Composable (index: Int) -> Unit) {
    var seconds by remember { mutableStateOf(0f) }
    LaunchedEffect(moving) {
        var last = 0L
        while (moving) withFrameNanos { now ->
            // After the page was hidden the balloons go on from where they were
            if (last != 0L) seconds += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
            last = now
        }
    }
    val lanes = if (width >= 600.dp) BALLOONS else 2
    val laneWidth = width / lanes
    Card(
        elevation = 0.dp,
        shape = CardShape,
        border = CardBorder,
        backgroundColor = Color(0xFFEFF5F3),
        modifier = Modifier.fillMaxWidth().height(SkyHeight)
    ) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            repeat(BALLOONS) { index ->
                val lane = index % lanes
                // In a lane with two balloons they stay half a way apart
                val start = 0.42f + lane * (if (lanes == 2) 0.2f else 0.75f) + (index / lanes) * 0.5f
                Box(
                    modifier = Modifier
                        .offset {
                            if (linedUp) {
                                val rows = BALLOONS / lanes
                                val rowHeight = SkyHeight / rows
                                return@offset IntOffset(
                                    x = (laneWidth * lane + (laneWidth - BalloonWidth) / 2).roundToPx(),
                                    y = (rowHeight * (index / lanes) + (rowHeight - BalloonHeight) / 2).roundToPx()
                                )
                            }
                            val way = (start + seconds / SECONDS_TO_RISE) % 1f
                            val sway = sin(seconds * 0.9f + index * PI.toFloat() / 2) * 8
                            IntOffset(
                                x = (laneWidth * lane + (laneWidth - BalloonWidth) / 2 + sway.dp).roundToPx(),
                                y = (SkyHeight - (SkyHeight + BalloonHeight) * way).roundToPx()
                            )
                        }
                        .size(BalloonWidth, BalloonHeight)
                ) {
                    balloon(index)
                }
            }
        }
    }
}

@Composable
private fun Balloon(text: String, color: Color, popped: Boolean, enabled: Boolean, onPop: () -> Unit) {
    val burst by animateFloatAsState(if (popped) 1f else 0f, tween(220))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = 1 + burst * 0.4f
                scaleY = 1 + burst * 0.4f
                alpha = 1 - burst
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled && !popped,
                onClick = onPop
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val body = size.height * 0.74f
            val line = Stroke(1.5.dp.toPx())
            val middle = size.width / 2
            val string = Path().apply {
                moveTo(middle, body + 8.dp.toPx())
                cubicTo(middle + 10.dp.toPx(), size.height * 0.86f, middle - 10.dp.toPx(), size.height * 0.92f, middle, size.height)
            }
            drawPath(string, TurquoiseDark.copy(alpha = 0.5f), style = line)
            val knot = Path().apply {
                moveTo(middle, body - 2.dp.toPx())
                lineTo(middle - 7.dp.toPx(), body + 8.dp.toPx())
                lineTo(middle + 7.dp.toPx(), body + 8.dp.toPx())
                close()
            }
            drawPath(knot, color)
            drawPath(knot, TurquoiseDark.copy(alpha = 0.5f), style = line)
            val inset = line.width
            val oval = Size(size.width - inset * 2, body - inset * 2)
            drawOval(color, Offset(inset, inset), oval)
            drawOval(TurquoiseDark.copy(alpha = 0.5f), Offset(inset, inset), oval, style = line)
            drawOval(Color.White.copy(alpha = 0.55f), Offset(size.width * 0.2f, body * 0.13f), Size(size.width * 0.2f, body * 0.1f))
        }
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.74f), contentAlignment = Alignment.Center) {
            ArabicText(text, 22, center = true)
        }
    }
}

/** The example sentence without its verb, and the place of the missing word. */
private class GapSentence(val verb: Verb, kind: ArabicKind) {
    private val table = verb.table(kind)
    val english = table.example.english
    val sound = table.example.sound
    val words = table.example.arabic.split(" ")
    val gap = words.indexOfFirst { word -> table.present.any { it.arabic == word } }
    private val person = Person.entries.first { table.present[it.ordinal].arabic == words[gap] }

    /** The right verb and two others, all for the same person. */
    val choices = (a1Verbs.filter { it != verb }.shuffled().take(2) + verb).shuffled()
    private val forms = choices.associateWith { it.table(kind).present[person.ordinal] }
    fun arabic(choice: Verb) = forms.getValue(choice).arabic
    fun meaning(choice: Verb) = "“${forms.getValue(choice).sound}” means “${choice.english(person, past = false)}”"
}

/** Drag the missing verb into the sentence. Tapping a word works too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DragVerbGame(kind: ArabicKind, onBack: () -> Unit) {
    var round by remember { mutableStateOf(0) }
    var english by remember { mutableStateOf(false) }
    key(round) {
        var queue by remember { mutableStateOf(a1Verbs.shuffled().take(ROUNDS)) }
        var turn by remember { mutableStateOf(0) }

        Text("Drag the missing word into the sentence, or tap it.", fontSize = 16.sp, color = SoftText)
        Progress(ROUNDS - queue.size, ROUNDS)

        if (queue.isEmpty()) {
            GameFinished(BACK_TO_VERBS, onAgain = { round++ }, onBack = onBack)
        } else key(turn) {
            val sentence = remember { GapSentence(queue.first(), kind) }
            var solved by remember { mutableStateOf(false) }
            var missed by remember { mutableStateOf(false) }
            var lastWrong by remember { mutableStateOf<Verb?>(null) }
            var gapBounds by remember { mutableStateOf(Rect.Zero) }
            var overGap by remember { mutableStateOf(false) }

            fun tryWord(choice: Verb) {
                solved = choice == sentence.verb
                lastWrong = choice.takeIf { !solved }
                if (!solved) missed = true
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                VerbPicture(sentence.verb, 140.dp)
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    EnglishHint(sentence.english, english) { english = it }
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    elevation = 0.dp,
                    shape = CardShape,
                    border = CardBorder,
                    backgroundColor = if (solved) RightFill else Color.White,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 22.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        sentence.words.forEachIndexed { index, word ->
                            when {
                                index != sentence.gap -> Box(Modifier.heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
                                    ArabicText(word, 26)
                                }
                                solved -> Box(Modifier.heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
                                    ArabicText(word, 26, color = TurquoisePrimary)
                                }
                                else -> Card(
                                    elevation = 0.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    backgroundColor = if (overGap) RightFill else Color(0xFFF6F3E6),
                                    border = BorderStroke(2.dp, TurquoisePrimary.copy(alpha = if (overGap) 1f else 0.45f)),
                                    modifier = Modifier.size(104.dp, 60.dp).onGloballyPositioned { gapBounds = it.boundsInRoot() }
                                ) {}
                            }
                        }
                    }
                }
            }

            if (!solved) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sentence.choices.forEach { choice ->
                        DragWord(
                            text = sentence.arabic(choice),
                            isOverGap = { word -> gapBounds.inflate(word.height / 2).contains(word.center) },
                            onOverGap = { overGap = it },
                            onChosen = { tryWord(choice) }
                        )
                    }
                }
            }

            val wrong = lastWrong
            if (solved) {
                Feedback("Right! ${sentence.sound}", true)
                GameButton("Next") {
                    queue = if (missed) queue.drop(1) + sentence.verb else queue.drop(1)
                    turn++
                }
            } else if (wrong != null) {
                Feedback("${sentence.meaning(wrong)}. Try again.", false)
            }
        }
    }
}

/** A word that follows the finger, and goes back to its place when it is let go. */
@Composable
private fun DragWord(text: String, isOverGap: (Rect) -> Boolean, onOverGap: (Boolean) -> Unit, onChosen: () -> Unit) {
    var moved by remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val currentIsOverGap by rememberUpdatedState(isOverGap)
    val currentOnOverGap by rememberUpdatedState(onOverGap)
    val currentOnChosen by rememberUpdatedState(onChosen)

    fun letGo() {
        dragging = false
        moved = Offset.Zero
        currentOnOverGap(false)
    }

    Box(
        modifier = Modifier
            .zIndex(if (dragging) 1f else 0f)
            .absoluteOffset { IntOffset(moved.x.roundToInt(), moved.y.roundToInt()) }
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        val chosen = currentIsOverGap(bounds)
                        letGo()
                        if (chosen) currentOnChosen()
                    },
                    onDragCancel = { letGo() }
                ) { change, amount ->
                    change.consume()
                    moved += amount
                    currentOnOverGap(currentIsOverGap(bounds))
                }
            }
    ) {
        Card(
            elevation = if (dragging) 8.dp else 2.dp,
            shape = CardShape,
            border = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.5f)),
            backgroundColor = Color(0xFFFFFBF0),
            modifier = Modifier.clickable(onClick = onChosen)
        ) {
            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) { ArabicText(text, 26, center = true) }
        }
    }
}
