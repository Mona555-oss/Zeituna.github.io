package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.data.TeacherProfile
import com.alfleyla.zeituna.data.TeacherProfileRepository
import com.alfleyla.zeituna.data.youTubeId
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText
import com.alfleyla.zeituna.utils.platformPickPhoto
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private val ErrorRed = Color(0xFFB3261E)

@OptIn(ExperimentalEncodingApi::class, ExperimentalResourceApi::class)
private fun photoOf(base64: String?): ImageBitmap? = try {
    base64?.let { Base64.decode(it).decodeToImageBitmap() }
} catch (e: Exception) {
    null
}

@Composable
private fun ProfilePhoto(base64: String?, modifier: Modifier = Modifier) {
    val picture = remember(base64) { photoOf(base64) } ?: return
    Image(picture, contentDescription = "Your photo", contentScale = ContentScale.Crop, modifier = modifier.size(110.dp).clip(RoundedCornerShape(14.dp)))
}

/** On the teacher's page: how they introduce themselves on the home page. */
@Composable
fun TeacherProfileSection() {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<TeacherProfile?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    suspend fun load() {
        loadFailed = false
        try {
            profile = TeacherProfileRepository.mine()
            loaded = true
        } catch (e: Exception) {
            loadFailed = true
        }
    }
    LaunchedEffect(Unit) { load() }

    CollapsibleSection(title = "My public profile", initiallyExpanded = true) {
        val current = profile
        when {
            loadFailed -> TextButton(onClick = { scope.launch { load() } }) { Text("Could not load your profile. Try again", color = TurquoisePrimary) }
            !loaded -> Text("Loading...", color = SoftText, modifier = Modifier.padding(vertical = 8.dp))
            else -> Card(elevation = 1.dp, shape = CardShape, border = CardBorder, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (current == null) {
                        Text(
                            "Introduce yourself to new students on the home page, with a text, a photo and a video.",
                            fontSize = 16.sp, lineHeight = 23.sp, color = SoftText
                        )
                    } else {
                        ProfilePhoto(current.photo, Modifier.padding(bottom = 10.dp))
                        Text(current.shown_name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
                        Text(
                            current.intro, fontSize = 16.sp, lineHeight = 23.sp, color = Color.Black,
                            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                        if (current.highlights.isNotBlank()) {
                            Text(current.highlights, fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary, modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(
                            (if (current.is_shown) "On the website" else "Hidden: only you see it") +
                                if (current.youtube_id != null) ". With a video." else ". No video yet.",
                            fontSize = 14.sp, color = SoftText, modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    Button(
                        onClick = { editing = true },
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 12.dp)
                    ) { Text(if (current == null) "Write my profile" else "Edit my profile", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (editing) {
        EditProfileDialog(
            old = profile ?: TeacherProfile(),
            onDismiss = { editing = false },
            onSaved = { profile = it; editing = false }
        )
    }
}

@Composable
private fun EditProfileDialog(old: TeacherProfile, onDismiss: () -> Unit, onSaved: (TeacherProfile) -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(old.shown_name) }
    var intro by remember { mutableStateOf(old.intro) }
    var highlights by remember { mutableStateOf(old.highlights) }
    var video by remember { mutableStateOf(old.youtube_id?.let { "https://youtu.be/$it" } ?: "") }
    var photo by remember { mutableStateOf(old.photo) }
    var show by remember { mutableStateOf(old.is_shown) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val lines = highlights.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val videoId = if (video.isBlank()) null else youTubeId(video)
        error = when {
            name.isBlank() -> "Please write the name to show."
            intro.isBlank() -> "Please write an introduction."
            lines.size > TeacherProfileRepository.MAX_HIGHLIGHTS -> "Please write up to ${TeacherProfileRepository.MAX_HIGHLIGHTS} highlights, one on each line."
            lines.any { it.length > TeacherProfileRepository.MAX_HIGHLIGHT } -> "Each highlight can be up to ${TeacherProfileRepository.MAX_HIGHLIGHT} characters."
            video.isNotBlank() && videoId == null -> "This is not a YouTube link. Open your video on YouTube, choose Share and copy the link."
            else -> null
        }
        if (error != null) return
        val profile = TeacherProfile(name.trim(), intro.trim(), lines.joinToString("\n"), videoId, photo, show)
        busy = true
        scope.launch {
            TeacherProfileRepository.save(profile).onSuccess { onSaved(profile) }.onFailure { error = it.message }
            busy = false
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                val fieldColors = TextFieldDefaults.outlinedTextFieldColors(focusedBorderColor = TurquoisePrimary, focusedLabelColor = TurquoisePrimary)
                val textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content)
                Text("My public profile", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    if (photo != null) {
                        ProfilePhoto(photo)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        OutlinedButton(
                            onClick = {
                                platformPickPhoto { picked, problem ->
                                    if (picked != null) { photo = picked; error = null } else if (problem != null) error = problem
                                }
                            },
                            enabled = !busy, shape = RoundedCornerShape(10.dp)
                        ) { Text(if (photo == null) "Choose a photo" else "Change photo", color = TurquoisePrimary) }
                        if (photo != null) {
                            TextButton(onClick = { photo = null }, enabled = !busy) { Text("Remove photo", color = SoftText) }
                        }
                    }
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(TeacherProfileRepository.MAX_NAME); error = null },
                    label = { Text("Name to show") }, singleLine = true, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                )
                OutlinedTextField(
                    value = intro, onValueChange = { intro = it.take(TeacherProfileRepository.MAX_INTRO); error = null },
                    label = { Text("About me") }, colors = fieldColors, textStyle = textStyle,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 160.dp)
                )
                Text("${intro.length} of ${TeacherProfileRepository.MAX_INTRO}", fontSize = 13.sp, color = SoftText, modifier = Modifier.align(Alignment.End))
                OutlinedTextField(
                    value = highlights, onValueChange = { highlights = it.take(400); error = null },
                    label = { Text("Highlights, one on each line (optional)") }, colors = fieldColors, textStyle = textStyle,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 100.dp)
                )
                Text("Up to ${TeacherProfileRepository.MAX_HIGHLIGHTS}, for example: 10+ years teaching Arabic", fontSize = 13.sp, color = SoftText)
                OutlinedTextField(
                    value = video, onValueChange = { video = it.take(200); error = null },
                    label = { Text("YouTube link of my video (optional)") }, singleLine = true, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text("An Unlisted video works too. A Private one does not.", fontSize = 13.sp, color = SoftText)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { show = !show }
                ) {
                    Switch(checked = show, onCheckedChange = { show = it }, colors = SwitchDefaults.colors(checkedThumbColor = TurquoisePrimary))
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text("Show on website", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        Text("Everyone can see your name, text, photo and video on the home page.", fontSize = 14.sp, lineHeight = 20.sp, color = SoftText)
                    }
                }
                error?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = ErrorRed, modifier = Modifier.padding(top = 8.dp)) }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel", fontSize = 16.sp, color = TurquoisePrimary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { save() }, enabled = !busy,
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(if (busy) "Saving..." else "Save", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
