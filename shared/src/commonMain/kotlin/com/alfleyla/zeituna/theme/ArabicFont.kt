package com.alfleyla.zeituna.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.alfleyla.zeituna.utils.platformLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.Font
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.zeituna_arabic_bold
import silentspace.shared.generated.resources.zeituna_arabic_regular

/** Has the Arabic letters and signs like ḥ and ʿ, which the website's normal font does not. */
@Composable
fun arabicFont() = FontFamily(
    Font(Res.font.zeituna_arabic_regular, FontWeight.Normal),
    Font(Res.font.zeituna_arabic_bold, FontWeight.Bold)
)

/**
 * Loads the Arabic font at the start, so Arabic also shows in texts that use the normal font.
 * Gives true when it is ready. Text drawn before that keeps empty boxes instead of Arabic letters,
 * so the app waits for it, but never longer than a few seconds.
 */
@Composable
fun loadArabicFont(): Boolean {
    var ready by remember { mutableStateOf(false) }
    val resolver = LocalFontFamilyResolver.current
    val regular = Font(Res.font.zeituna_arabic_regular, FontWeight.Normal)
    val bold = Font(Res.font.zeituna_arabic_bold, FontWeight.Bold)
    val font = FontFamily(regular, bold)
    // While the files are on their way, the library gives an empty font with this name.
    val arrived = listOf(regular, bold).none { "emptyFont" in it.toString() }
    LaunchedEffect(Unit) {
        delay(4000)
        ready = true
    }
    LaunchedEffect(font) {
        try {
            resolver.preload(font)
            if (arrived) ready = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            platformLog("Font", "Arabic font not loaded: ${e.message}", true)
        }
    }
    return ready
}
