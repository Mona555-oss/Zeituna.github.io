package com.alfleyla.zeituna.ui.materials

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.data.ArabicKind
import com.alfleyla.zeituna.data.CourseLesson
import com.alfleyla.zeituna.data.CourseLevel
import com.alfleyla.zeituna.data.Verb
import com.alfleyla.zeituna.data.cardPicture
import com.alfleyla.zeituna.data.dollars
import com.alfleyla.zeituna.data.formatSceneTime
import com.alfleyla.zeituna.data.isFilmScene
import com.alfleyla.zeituna.data.playUrl
import com.alfleyla.zeituna.data.courseLevel
import com.alfleyla.zeituna.data.of
import com.alfleyla.zeituna.data.suggestedKind
import com.alfleyla.zeituna.data.models.PromoCode
import com.alfleyla.zeituna.profile.ProfileViewModel
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.ui.IllustratedPage
import com.alfleyla.zeituna.ui.booking.VideoPlayer
import com.alfleyla.zeituna.utils.platformLog
import coil3.compose.AsyncImage
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.bg

/** Where the student is inside the materials. */
private sealed interface MaterialsPage {
    val title: String
    val parent: MaterialsPage?

    data object Home : MaterialsPage {
        override val title = "Learning Materials"
        override val parent = null
    }
    data object Course : MaterialsPage {
        override val title = "My path"
        override val parent = Home
    }
    data object MadeForYou : MaterialsPage {
        override val title = "Made for you"
        override val parent = Home
    }
    data object Media : MaterialsPage {
        override val title = "Learn with media"
        override val parent = Home
    }
    data object Verbs : MaterialsPage {
        override val title = "Verb trainer"
        override val parent = Home
    }
    data class VerbDetails(val verb: Verb) : MaterialsPage {
        override val title = "Verb trainer"
        override val parent = Verbs
    }
    data class PractiseVerb(val verb: Verb) : MaterialsPage {
        override val title = "Choose the right form"
        override val parent = VerbDetails(verb)
    }
    data object Balloons : MaterialsPage {
        override val title = "Pop the balloons"
        override val parent = Verbs
    }
    data object DragVerb : MaterialsPage {
        override val title = "Complete the sentence"
        override val parent = Verbs
    }
    data object VerbPairs : MaterialsPage {
        override val title = "Find the pairs"
        override val parent = Verbs
    }
    data object MixedVerbs : MaterialsPage {
        override val title = "Choose the right form"
        override val parent = Verbs
    }
    data class Lessons(val kind: ArabicKind, val level: CourseLevel) : MaterialsPage {
        override val title = "Lessons"
        override val parent = Course
    }
    data class Lesson(val lesson: CourseLesson, override val parent: Lessons) : MaterialsPage {
        override val title = "Lesson ${lesson.number}"
    }
    data class Game(val lesson: CourseLesson, val game: LessonGame, override val parent: Lesson) : MaterialsPage {
        override val title = game.title
    }
}

@Composable
fun MaterialsScreen(
    viewModel: ProfileViewModel,
    onPackages: () -> Unit,
    onBack: () -> Unit
) {
    val profile by viewModel.profile.collectAsState()
    val practiceDone by viewModel.practiceDone.collectAsState()
    val done = practiceDone + (profile?.solved_quizzes ?: emptyList())
    var page by remember { mutableStateOf<MaterialsPage>(MaterialsPage.Home) }
    val progress by viewModel.progress.collectAsState()
    val activePackages by viewModel.activePackages.collectAsState()
    val library by viewModel.library.collectAsState()
    val lessonsState by viewModel.lessonsState.collectAsState()
    val personalLessons by viewModel.personalLessons.collectAsState()
    val personalFailed by viewModel.personalFailed.collectAsState()
    val personalMessage by viewModel.personalMessage.collectAsState()
    var chosenKind by remember { mutableStateOf<ArabicKind?>(null) }
    val arabicKind = chosenKind ?: suggestedKind(progress, activePackages)

    LaunchedEffect(Unit) {
        viewModel.fetchMaterials()
        viewModel.loadCourseLessons()
        viewModel.loadPersonalLessons()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(page.title, color = Color.White) },
                backgroundColor = TurquoisePrimary,
                navigationIcon = {
                    IconButton(onClick = { page.parent?.let { page = it } ?: onBack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Every page starts at its own top
            key(page) {
                val current = page
                if (current == MaterialsPage.Media) {
                    MediaPage(viewModel)
                } else {
                    IllustratedPage(art = Res.drawable.bg, artScale = ContentScale.Fit, artAlpha = 0.16f) { width ->
                        when (current) {
                            MaterialsPage.Home -> MaterialsHome(
                                width = width,
                                kind = arabicKind,
                                level = progress.of(arabicKind)?.courseLevel() ?: CourseLevel.A1,
                                personalLessons = if (profile?.role == "teacher") null else personalLessons ?: emptyList(),
                                onMadeForYou = { page = MaterialsPage.MadeForYou },
                                onCourse = { page = MaterialsPage.Course },
                                onMedia = { page = MaterialsPage.Media },
                                onVerbs = { page = MaterialsPage.Verbs }
                            )
                            MaterialsPage.Course -> PathPage(
                                kind = arabicKind,
                                progress = progress.of(arabicKind),
                                isTeacher = profile?.role == "teacher",
                                lessonsOf = { library.lessonsFor(arabicKind, it) },
                                done = done,
                                width = width,
                                onKind = { chosenKind = it },
                                onLessons = { page = MaterialsPage.Lessons(arabicKind, it) }
                            )
                            is MaterialsPage.Lessons -> CourseLessonsPage(
                                kind = current.kind,
                                level = current.level,
                                lessons = library.lessonsFor(current.kind, current.level),
                                state = lessonsState,
                                done = done,
                                onLesson = { page = MaterialsPage.Lesson(it, current) },
                                onPackages = onPackages,
                                onRetry = { viewModel.loadCourseLessons() }
                            )
                            MaterialsPage.Verbs -> VerbTrainerPage(
                                width = width,
                                kind = arabicKind,
                                done = done,
                                onKind = { chosenKind = it },
                                onVerb = { page = MaterialsPage.VerbDetails(it) },
                                onBalloons = { page = MaterialsPage.Balloons },
                                onDrag = { page = MaterialsPage.DragVerb },
                                onMatch = { page = MaterialsPage.VerbPairs },
                                onMixed = { page = MaterialsPage.MixedVerbs }
                            )
                            is MaterialsPage.VerbDetails -> VerbPage(
                                verb = current.verb,
                                width = width,
                                kind = arabicKind,
                                done = done,
                                onKind = { chosenKind = it },
                                onPractise = { page = MaterialsPage.PractiseVerb(current.verb) }
                            )
                            is MaterialsPage.PractiseVerb -> VerbPractice(
                                verb = current.verb,
                                kind = arabicKind,
                                onFinished = { viewModel.setPracticeDone(current.verb.practiceId(arabicKind), true) },
                                onBack = { page = current.parent }
                            )
                            MaterialsPage.Balloons -> BalloonGame(arabicKind, width) { page = MaterialsPage.Verbs }
                            MaterialsPage.DragVerb -> DragVerbGame(arabicKind) { page = MaterialsPage.Verbs }
                            MaterialsPage.VerbPairs -> VerbMatchGame(arabicKind) { page = MaterialsPage.Verbs }
                            MaterialsPage.MixedVerbs -> MixedVerbsGame(arabicKind) { page = MaterialsPage.Verbs }
                            MaterialsPage.Media -> {}
                            MaterialsPage.MadeForYou -> MadeForYouPage(
                                lessons = personalLessons,
                                failed = personalFailed,
                                message = personalMessage,
                                onOpen = { viewModel.openPersonalLesson(it) },
                                onPackages = onPackages,
                                onRetry = { viewModel.loadPersonalLessons() }
                            )
                            is MaterialsPage.Lesson -> LessonPage(
                                lesson = current.lesson,
                                width = width,
                                done = done,
                                showPackageHint = library.hasLockedLessons,
                                onPackages = onPackages,
                                onGame = { page = MaterialsPage.Game(current.lesson, it, current) },
                                onHomework = { task, isDone -> viewModel.setPracticeDone(task.id, isDone) }
                            )
                            is MaterialsPage.Game -> {
                                val lesson = current.lesson
                                val finished = { viewModel.setPracticeDone(current.game.idIn(lesson), true) }
                                val back = { page = current.parent }
                                when (current.game) {
                                    LessonGame.Match -> MatchGame(lesson.pairs, finished, back)
                                    LessonGame.Situations -> SituationGame(lesson.situations, finished, back)
                                    LessonGame.WordOrder -> WordOrderGame(lesson.wordOrder, finished, back)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The videos with a quiz, by language. */
@Composable
private fun MediaPage(viewModel: ProfileViewModel) {
    val materials by viewModel.materials.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val profile by viewModel.profile.collectAsState()

    var selectedPromo by remember { mutableStateOf<PromoCode?>(null) }
    var promoToDelete by remember { mutableStateOf<PromoCode?>(null) }

    val isTeacher = profile?.role == "teacher"
    val lazyListState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TurquoisePrimary)
            }
        } else if (materials.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No materials available yet.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize().padding(16.dp)
            ) {
                materials.forEach { (language, list) ->
                    item {
                        Text(
                            text = language,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TurquoiseDark,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                        )
                    }
                    items(list) { promo ->
                        val isSolved = profile?.solved_quizzes?.contains(promo.id.toString()) == true
                        MaterialCard(
                            promo = promo,
                            isUsed = isSolved,
                            isTeacher = isTeacher,
                            onClick = { selectedPromo = promo },
                            onDelete = { promoToDelete = promo }
                        )
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }

            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(lazyListState)
            )
        }
    }

    selectedPromo?.let { promo ->
        val isSolved = profile?.solved_quizzes?.contains(promo.id.toString()) == true
        PromoQuizDialog(
            promo = promo,
            isAlreadyUsed = isSolved,
            onDismiss = { selectedPromo = null },
            onClaimed = {
                promo.id?.let { viewModel.markQuizAsSolved(it) }
            }
        )
    }

    promoToDelete?.let { promo ->
        AlertDialog(
            onDismissRequest = { promoToDelete = null },
            title = { Text("Delete Material?") },
            text = { Text("Are you sure you want to permanently delete \"${promo.subject ?: ""}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        promo.id?.let { viewModel.deleteMaterial(it) }
                        promoToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color.Red)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { promoToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun MaterialCard(
    promo: PromoCode, 
    isUsed: Boolean, 
    isTeacher: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        elevation = 3.dp,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact Square Video Preview Area on the left
            Box(
                modifier = Modifier
                    .size(100.dp) 
                    .background(if (isUsed) Color.Gray.copy(alpha = 0.2f) else TurquoisePrimary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                if (promo.cardPicture != null) {
                    var isImageLoading by remember { mutableStateOf(true) }
                    var isImageError by remember { mutableStateOf(false) }

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AsyncImage(
                            model = promo.cardPicture,
                            contentDescription = "Thumbnail",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            onState = { state ->
                                when (state) {
                                    is coil3.compose.AsyncImagePainter.State.Loading -> {
                                        isImageLoading = true
                                        isImageError = false
                                    }
                                    is coil3.compose.AsyncImagePainter.State.Success -> {
                                        isImageLoading = false
                                        isImageError = false
                                    }
                                    is coil3.compose.AsyncImagePainter.State.Error -> {
                                        isImageLoading = false
                                        isImageError = true
                                    }
                                    else -> {}
                                }
                            }
                        )

                        if (isImageLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TurquoisePrimary, strokeWidth = 2.dp)
                        }
                        if (isImageError) {
                            Icon(Icons.Default.Warning, null, modifier = Modifier.size(32.dp), tint = Color.LightGray)
                        }
                    }
                } else {
                    Icon(
                        imageVector = if (isUsed) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = if (isUsed) Color.Gray else TurquoisePrimary
                    )
                }
                
                // Discount Badge Overlay
                if (!isUsed) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        color = TurquoisePrimary,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = promo.offText.replace(".00", "").uppercase(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                
                // Teacher Delete Overlay
                if (isTeacher) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                            .size(24.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Info Area taking remaining space
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = promo.subject ?: "Untitled",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isUsed) Color.Gray else Color.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                filmLine(promo)?.let {
                    Text(it, fontSize = 13.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
                if (isUsed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = Color.Gray, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Quiz solved", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun PromoQuizDialog(
    promo: PromoCode,
    isAlreadyUsed: Boolean,
    onDismiss: () -> Unit,
    onClaimed: () -> Unit
) {
    val validIndices = remember(promo.questions) {
        promo.questions?.mapIndexedNotNull { index, q ->
            if (q.isNotBlank()) index else null
        } ?: emptyList()
    }

    val questions = remember(validIndices, promo.questions) {
        validIndices.map { promo.questions!![it] }
    }
    val answers = remember(validIndices, promo.answers) {
        validIndices.map { promo.answers?.getOrNull(it) ?: "" }
    }
    val allChunkedOptions = remember(promo.options) {
        promo.options?.chunked(3) ?: emptyList()
    }
    val optionsForDisplayedQuestions = remember(validIndices, allChunkedOptions) {
        validIndices.map { allChunkedOptions.getOrNull(it) ?: emptyList() }
    }

    val selections = remember(questions) {
        mutableStateListOf<String?>().apply { repeat(questions.size) { add(null) } }
    }
    
    var isCorrect by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 16.dp)
        ) {
            Box {
                Column(
                    modifier = Modifier.padding(20.dp).verticalScroll(scrollState),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = promo.subject ?: "",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoiseDark,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    VideoPlayer(url = promo.playUrl, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)))
                    if (promo.isFilmScene) {
                        Text(
                            "The film plays from its owner's YouTube channel.",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    AboutTheFilm(promo)
                    SceneLines(promo)

                    if (isCorrect) {
                        Text(
                            text = "Correct! 🎉\n\nUse code: ${promo.code ?: ""}\nto get ${promo.offText.replace(".00", "")}!",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = Color(0xFF4CAF50),
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else if (isAlreadyUsed) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                        Text(
                            text = "You have already solved the quiz for this video.\n\nCode: ${promo.code ?: ""}",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 16.dp),
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        questions.forEachIndexed { index, question ->
                            QuizOptionGroup(
                                question = question,
                                options = optionsForDisplayedQuestions.getOrNull(index) ?: emptyList(),
                                selectedOption = selections[index],
                                onOptionSelected = { 
                                    showError = false
                                    selections[index] = it 
                                }
                            )
                        }

                        if (showError) {
                            Text(
                                "Some answers are incorrect. Please check again.",
                                color = Color.Red,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                val allCorrect = questions.indices.all { i ->
                                    val userSelectionText = selections[i]
                                    val currentQuestionOptions = optionsForDisplayedQuestions.getOrNull(i) ?: emptyList()
                                    
                                    val selectedIndexInOptions = currentQuestionOptions.indexOf(userSelectionText)
                                    val selectedLetter = when (selectedIndexInOptions) {
                                        0 -> "A"
                                        1 -> "B"
                                        2 -> "C"
                                        else -> ""
                                    }
                                    
                                    val correctLetter = answers.getOrNull(i)?.trim() ?: ""
                                    platformLog("Quiz", "Q${i+1}: Selected $selectedLetter ('$userSelectionText'), Expected $correctLetter")
                                    
                                    selectedLetter.equals(correctLetter, ignoreCase = true)
                                }

                                if (allCorrect) {
                                    isCorrect = true
                                    onClaimed()
                                } else {
                                    showError = true
                                }
                            },
                            enabled = selections.all { it != null } && questions.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Verify Answers", color = Color.White)
                        }
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Close", color = Color.Gray)
                    }
                }

                VerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 12.dp),
                    adapter = rememberScrollbarAdapter(scrollState)
                )
            }
        }
    }
}

@Composable
fun QuizOptionGroup(
    question: String,
    options: List<String>,
    selectedOption: String?,
    onOptionSelected: (String) -> Unit
) {
    val validOptions = remember(options) { options.filter { it.isNotBlank() } }
    if (validOptions.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(text = question, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(bottom = 8.dp))
        validOptions.forEach { option ->
            val isSelected = (option == selectedOption)
            Card(
                elevation = 0.dp,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (isSelected) TurquoisePrimary else Color.LightGray),
                backgroundColor = if (isSelected) TurquoisePrimary.copy(alpha = 0.05f) else Color.Transparent,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onOptionSelected(option) }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = isSelected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = TurquoisePrimary))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = option, fontSize = 14.sp, color = if (isSelected) TurquoiseDark else Color.Black)
                }
            }
        }
    }
}

/** "Bab el-Hadid (1958) · scene 1:20–2:30" under the title of a film scene. */
private fun filmLine(promo: PromoCode): String? {
    if (!promo.isFilmScene) return null
    val film = listOfNotNull(
        promo.film_title?.takeIf { it.isNotBlank() },
        promo.film_year?.let { "($it)" }
    ).joinToString(" ")
    val start = promo.start_seconds
    val end = promo.end_seconds
    val scene = if (start != null && end != null) "scene ${formatSceneTime(start)}–${formatSceneTime(end)}" else null
    return listOf(film, scene.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }
}

/** The title, year, director and actors of the film, and why it matters. */
@Composable
private fun AboutTheFilm(promo: PromoCode) {
    val title = promo.film_title?.takeIf { it.isNotBlank() } ?: return
    Card(
        elevation = 0.dp,
        backgroundColor = TurquoisePrimary.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("About the film", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
            Text(
                listOfNotNull(title, promo.film_year?.let { "($it)" }).joinToString(" "),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TurquoiseDark,
                modifier = Modifier.padding(top = 2.dp)
            )
            promo.film_director?.takeIf { it.isNotBlank() }?.let {
                Text("Director: $it", fontSize = 14.sp, color = Color.DarkGray, modifier = Modifier.padding(top = 6.dp))
            }
            promo.film_stars?.takeIf { it.isNotBlank() }?.let {
                Text("Starring: $it", fontSize = 14.sp, color = Color.DarkGray, modifier = Modifier.padding(top = 2.dp))
            }
            promo.film_about?.takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 14.sp, lineHeight = 21.sp, color = Color.DarkGray, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** What the people in the scene say, in Arabic, with the English under a button. */
@Composable
private fun SceneLines(promo: PromoCode) {
    val lines = promo.scene_lines.orEmpty().filter { it.arabic.isNotBlank() }
    if (lines.isEmpty()) return
    var showEnglish by remember(promo.id) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("In the scene", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.weight(1f))
            TextButton(onClick = { showEnglish = !showEnglish }) {
                Text(if (showEnglish) "Hide English" else "Show English", color = TurquoisePrimary)
            }
        }
        SelectionContainer {
            Column {
                lines.forEach { line ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(line.arabic, fontSize = 18.sp, lineHeight = 28.sp, color = Color.Black, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                        if (showEnglish && line.english.isNotBlank()) {
                            Text(line.english, fontSize = 14.sp, lineHeight = 20.sp, color = Color.Gray, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
