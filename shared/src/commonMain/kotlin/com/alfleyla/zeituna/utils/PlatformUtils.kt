package com.alfleyla.zeituna.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState

expect fun base64Encode(input: ByteArray): String

expect fun hmacMd5(key: ByteArray, data: ByteArray): ByteArray

expect fun platformLog(tag: String, message: String, isError: Boolean = false)

expect fun platformOpenUrl(url: String)

expect fun platformGetCurrentUrl(): String

expect fun platformClearUrlParams()

expect fun platformPutSessionData(key: String, value: String)

expect fun platformGetSessionData(key: String): String?

expect fun platformGetTimeZoneId(): String

/** Shows the website's home page in front of the app. */
expect fun platformShowHome()

/** Tells the home page who is logged in, so its top bar shows the profile or "Log in". */
expect fun platformSetSignedIn(signedIn: Boolean, name: String)

/** Calls [onChange] when the part of the address after # changes, such as #/materials. */
expect fun platformOnAddressChange(onChange: () -> Unit)

/**
 * Opens a platform-specific file picker and returns the file bytes and name.
 */
expect fun platformPickFile(allowedExtensions: List<String>, onResult: (ByteArray?, String?) -> Unit)

/**
 * Lets the user choose a photo and makes it a small JPEG, given as base64 text. Making it new also
 * removes hidden details, such as where it was taken. On a problem gives null and a message.
 */
expect fun platformPickPhoto(onResult: (String?, String?) -> Unit)

/** Shows a lesson page over the website, with a Back button. Its scripts cannot reach the website or the login. */
expect fun platformShowHtml(html: String, title: String)

@Composable
expect fun PlatformVerticalScrollbar(
    modifier: Modifier,
    scrollState: ScrollState
)

@Composable
expect fun PlatformVerticalScrollbar(
    modifier: Modifier,
    lazyListState: LazyListState
)
