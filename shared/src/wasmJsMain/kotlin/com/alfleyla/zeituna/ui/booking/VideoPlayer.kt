package com.alfleyla.zeituna.ui.booking

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.browser.document
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLIFrameElement
import org.w3c.dom.HTMLVideoElement

@Composable
actual fun VideoPlayer(url: String, modifier: Modifier) {
    val density = LocalDensity.current
    
    // Use a unique ID for the video element to avoid collisions
    val videoId = remember(url) { "video-player-${url.hashCode()}" }

    // A film scene plays in YouTube's own player; an uploaded file in the browser's video player.
    val videoElement: HTMLElement = remember(url) {
        val element: HTMLElement = if (url.startsWith("https://www.youtube-nocookie.com/embed/")) {
            (document.createElement("iframe") as HTMLIFrameElement).apply {
                src = url
                title = "Film scene"
                setAttribute("allow", "encrypted-media; picture-in-picture; fullscreen")
                setAttribute("allowfullscreen", "")
                setAttribute("referrerpolicy", "strict-origin-when-cross-origin")
                style.border = "0"
            }
        } else {
            (document.createElement("video") as HTMLVideoElement).apply {
                src = url
                controls = true
            }
        }
        element.apply {
            id = videoId
            style.position = "absolute"
            style.backgroundColor = "black"
            style.borderRadius = "8px"
            style.display = "none"
            style.zIndex = "100" // Ensure it stays on top of the canvas
        }
    }

    DisposableEffect(url) {
        document.body?.appendChild(videoElement)
        onDispose {
            videoElement.remove()
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                val size = coordinates.size
                val position = coordinates.positionInWindow()
                // The part that is not scrolled out of sight. The rest is cut off,
                // so the player never covers the page around a scrolling window.
                val visible = coordinates.boundsInWindow()

                with(density) {
                    videoElement.style.width = "${size.width.toDp().value}px"
                    videoElement.style.height = "${size.height.toDp().value}px"
                    videoElement.style.left = "${position.x.toDp().value}px"
                    videoElement.style.top = "${position.y.toDp().value}px"
                    if (visible.width <= 0f || visible.height <= 0f) {
                        videoElement.style.display = "none"
                    } else {
                        val top = (visible.top - position.y).coerceAtLeast(0f).toDp().value
                        val left = (visible.left - position.x).coerceAtLeast(0f).toDp().value
                        val bottom = (position.y + size.height - visible.bottom).coerceAtLeast(0f).toDp().value
                        val right = (position.x + size.width - visible.right).coerceAtLeast(0f).toDp().value
                        videoElement.style.setProperty("clip-path", "inset(${top}px ${right}px ${bottom}px ${left}px round 8px)")
                        videoElement.style.display = "block"
                    }
                }
            }
    )
}
