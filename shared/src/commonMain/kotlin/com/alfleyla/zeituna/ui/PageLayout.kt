package com.alfleyla.zeituna.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.utils.PlatformVerticalScrollbar
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

val CardShape = RoundedCornerShape(14.dp)
val CardBorder = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.18f))
val SoftText = Color(0xFF5B6157)

/** A scrolling page: a faint drawing behind, and content that stays a comfortable width on big screens. */
@Composable
fun IllustratedPage(
    art: DrawableResource,
    artScale: ContentScale,
    artAlpha: Float,
    content: @Composable ColumnScope.(width: Dp) -> Unit
) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colors.background)) {
        val side = if (maxWidth < 600.dp) 16.dp else 32.dp
        val contentWidth = minOf(maxWidth - side * 2, 960.dp)
        Image(
            painter = painterResource(art),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().alpha(artAlpha),
            contentScale = artScale
        )
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.width(contentWidth).padding(top = 24.dp, bottom = 56.dp)) {
                content(contentWidth)
            }
        }
        PlatformVerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            scrollState = scrollState
        )
    }
}

/** Puts cards side by side, all cards in a row equally tall. */
@Composable
fun <T> CardGrid(items: List<T>, columns: Int, card: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                row.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = TurquoiseDark,
        modifier = Modifier.padding(top = 32.dp, bottom = 12.dp)
    )
}
