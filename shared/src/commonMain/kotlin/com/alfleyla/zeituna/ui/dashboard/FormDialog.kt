package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.utils.PlatformVerticalScrollbar

/**
 * A window with a form. Only the fields scroll: the message and the buttons are always in view, also on
 * small screens. When something was [changed], a click outside does nothing and Cancel asks first.
 */
@Composable
fun FormDialog(
    title: String,
    changed: Boolean,
    busy: Boolean,
    error: String?,
    saveLabel: String,
    busyLabel: String,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit
) {
    var askDiscard by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    Dialog(onDismissRequest = { if (!busy && !changed) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp), color = Color.White,
            modifier = Modifier.padding(vertical = 12.dp).widthIn(max = 560.dp).fillMaxWidth()
        ) {
            Column {
                Text(
                    title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
                )
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    Column(modifier = Modifier.verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, bottom = 12.dp), content = fields)
                    Box(modifier = Modifier.matchParentSize()) {
                        PlatformVerticalScrollbar(Modifier.align(Alignment.CenterEnd).fillMaxHeight(), scroll)
                    }
                }
                Divider()
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    error?.let {
                        Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFFB3261E), modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { if (changed && !askDiscard) askDiscard = true else onDismiss() }, enabled = !busy) {
                            if (askDiscard && changed) Text("Discard my changes", fontSize = 16.sp, color = Color(0xFFB3261E))
                            else Text("Cancel", fontSize = 16.sp, color = TurquoisePrimary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { askDiscard = false; onSave() }, enabled = !busy,
                            colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text(if (busy) busyLabel else saveLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
