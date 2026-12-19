package com.alfleyla.zeituna.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.alfleyla.zeituna.utils.platformLog
import kotlinx.coroutines.CancellationException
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

/** Loads the Arabic font at the start, so Arabic also shows in texts that use the normal font. */
@Composable
fun LoadArabicFont() {
    val resolver = LocalFontFamilyResolver.current
    val font = arabicFont()
    LaunchedEffect(font) {
        try {
            resolver.preload(font)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            platformLog("Font", "Arabic font not loaded: ${e.message}", true)
        }
    }
}
