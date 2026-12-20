package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.Person
import com.alfleyla.zeituna.data.Phrase
import com.alfleyla.zeituna.data.SituationQuestion
import com.alfleyla.zeituna.data.Verb
import com.alfleyla.zeituna.data.VerbForm
import com.alfleyla.zeituna.data.a1Verbs
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardGrid
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SectionTitle
import com.alfleyla.zeituna.ui.SoftText

internal const val BACK_TO_VERBS = "Back to the verbs"

@Composable
internal fun KindSwitch(kind: ArabicKind, onKind: (ArabicKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
        ArabicKind.entries.forEach { option ->
            val chosen = option == kind
            Button(
                onClick = { onKind(option) },
                elevation = null,
                border = BorderStroke(1.dp, TurquoisePrimary),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = if (chosen) TurquoisePrimary else Color.White,
                    contentColor = if (chosen) Color.White else TurquoisePrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(option.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DoneMark(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TurquoisePrimary, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(start = 6.dp))
    }
}

/** All the verbs, and the games that mix them. */
@Composable
fun VerbTrainerPage(
    width: Dp,
    kind: ArabicKind,
    done: Set<String>,
    onKind: (ArabicKind) -> Unit,
    onVerb: (Verb) -> Unit,
    onBalloons: () -> Unit,
    onDrag: () -> Unit,
    onMatch: () -> Unit,
    onMixed: () -> Unit
) {
    val columns = if (width >= 600.dp) 2 else 1
    Text("${a1Verbs.size} everyday verbs, level A1", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
    Text("Each verb in the present and the past.", fontSize = 16.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))
    KindSwitch(kind, onKind)

    SectionTitle("Games")
    val games = listOf(
        Triple("Pop the balloons", "What is Zeituna doing? Pop the right word.", onBalloons),
        Triple("Complete the sentence", "Drag the missing verb into its place.", onDrag),
        Triple("Find the pairs", "Match six verbs with their meaning.", onMatch),
        Triple("Choose the right form", "Ten questions about all the verbs.", onMixed)
    )
    CardGrid(games, columns) { (title, text, onClick), modifier ->
        Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier.clickable(onClick = onClick)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = SoftText, modifier = Modifier.padding(top = 4.dp))
                Text("Play", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }

    SectionTitle("Verbs")
    CardGrid(a1Verbs, columns) { verb, modifier ->
        val name = verb.table(kind).name
        Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier.clickable { onVerb(verb) }) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                VerbPicture(verb, 60.dp)
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(verb.meaning, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                    SoundText(name.sound)
                    if (verb.practiceId(kind) in done) DoneMark("Practised")
                }
                ArabicText(name.arabic, 26)
            }
        }
    }
}

/** One verb: an example in the present tense, the present and the past. */
@Composable
fun VerbPage(
    verb: Verb,
    width: Dp,
    kind: ArabicKind,
    done: Set<String>,
    onKind: (ArabicKind) -> Unit,
    onPractise: () -> Unit
) {
    val table = verb.table(kind)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(verb.meaning, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            SoundText(table.name.sound)
        }
        ArabicText(table.name.arabic, 34)
    }
    KindSwitch(kind, onKind)
    Spacer(Modifier.height(18.dp))

    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            VerbPicture(verb, if (width >= 600.dp) 170.dp else 112.dp)
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Example in the present", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SoftText)
                ArabicText(table.example.arabic, 24, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp))
                SoundText(table.example.sound)
                Text(table.example.english, fontSize = 15.sp, lineHeight = 21.sp, color = TurquoiseDark)
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    val tenses = listOf("Present" to table.present, "Past" to table.past)
    CardGrid(tenses, if (width >= 600.dp) 2 else 1) { (title, forms), modifier -> TenseCard(title, forms, kind, modifier) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        GameButton("Practise this verb", onClick = onPractise)
        if (verb.practiceId(kind) in done) {
            Box(modifier = Modifier.padding(start = 16.dp, top = 14.dp)) { DoneMark("Practised") }
        }
    }
}

@Composable
private fun TenseCard(title: String, forms: List<VerbForm>, kind: ArabicKind, modifier: Modifier) {
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
            Person.entries.zip(forms).forEach { (person, form) ->
                Divider(color = TurquoisePrimary.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(person.label, fontSize = 15.sp, lineHeight = 20.sp, color = TurquoiseDark)
                        SoundText(form.sound)
                    }
                    ArabicText(form.arabic, 24)
                    Box(modifier = Modifier.width(54.dp), contentAlignment = Alignment.CenterEnd) {
                        ArabicText(person.arabic(kind), 17, color = SoftText)
                    }
                }
            }
        }
    }
}

/** Asks for one form; the wrong answers are other forms of the same verb. */
private fun formQuestion(verb: Verb, kind: ArabicKind, person: Person, past: Boolean): SituationQuestion {
    val table = verb.table(kind)
    fun option(other: Person, inPast: Boolean): Phrase {
        val form = (if (inPast) table.past else table.present)[other.ordinal]
        return Phrase(form.arabic, form.sound, verb.english(other, inPast))
    }

    val answer = option(person, past)
    // One with the other tense, one with another person. Some forms are the same word for two persons.
    val otherTense = Person.entries.shuffled().map { option(it, !past) }
    val otherPerson = Person.entries.shuffled().map { option(it, past) }
    val wrong = (listOf(option(person, !past)) + otherPerson + otherTense)
        .filter { it.arabic != answer.arabic }
        .distinctBy { it.arabic }
        .take(2)
    val tense = if (past) "Past" else "Present"
    return SituationQuestion("$tense: “${verb.english(person, past)}”", listOf(answer) + wrong)
}

@Composable
fun VerbPractice(verb: Verb, kind: ArabicKind, onFinished: () -> Unit, onBack: () -> Unit) {
    val questions = remember {
        Person.entries.flatMap { listOf(it to false, it to true) }.shuffled().take(8)
            .map { (person, past) -> formQuestion(verb, kind, person, past) }
    }
    SituationGame(questions, onFinished, onBack, intro = "Choose the right form.", backLabel = "Back to the verb")
}

@Composable
fun MixedVerbsGame(kind: ArabicKind, onBack: () -> Unit) {
    val questions = remember {
        a1Verbs.shuffled().take(10).map { formQuestion(it, kind, Person.entries.random(), listOf(true, false).random()) }
    }
    SituationGame(questions, {}, onBack, intro = "Choose the right form.", backLabel = BACK_TO_VERBS)
}

@Composable
fun VerbMatchGame(kind: ArabicKind, onBack: () -> Unit) {
    val pairs = remember {
        a1Verbs.shuffled().take(6).map { verb ->
            val name = verb.table(kind).name
            Phrase(name.arabic, name.sound, verb.meaning)
        }
    }
    MatchGame(pairs, {}, onBack, backLabel = BACK_TO_VERBS)
}
