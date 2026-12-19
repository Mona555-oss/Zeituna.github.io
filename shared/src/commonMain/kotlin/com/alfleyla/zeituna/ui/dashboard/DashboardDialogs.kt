package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.models.CancelTerms
import com.alfleyla.zeituna.data.models.formatMoney
import com.alfleyla.zeituna.theme.TurquoisePrimary

@Composable
fun UnscheduleReasonDialog(
    terms: CancelTerms?,
    isTeacher: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val isEnabled = reason.length >= 5

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Cancel this lesson?",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        },
        text = {
            Column {
                Text(
                    text = whatComesBack(terms, isTeacher),
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Please provide a reason (min 5 chars)") },
                    placeholder = { Text("e.g., Conflict with other activity") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp),
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = TurquoisePrimary,
                        focusedLabelColor = TurquoisePrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                enabled = isEnabled,
                colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text("Cancel the lesson", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                Text("Keep the lesson", color = TurquoisePrimary)
            }
        }
    )
}

private fun whatComesBack(terms: CancelTerms?, isTeacher: Boolean): String = when {
    isTeacher -> "The lesson will be returned to the student's course and can be scheduled again."
    terms == null || terms.result == "full" ->
        "The lesson will be returned to your course and can be scheduled again."
    terms.result == "half" && terms.credits > 0 ->
        "This lesson begins in less than 24 hours. If you cancel it, you will receive half of its price as credits: ${formatMoney(terms.credits)} credits, worth $${formatMoney(terms.credits)} towards your next purchase."
    terms.result == "half" ->
        "This lesson begins in less than 24 hours and cannot be returned to your course. As it was free of charge, no credits will be issued."
    else ->
        "This lesson begins in less than 5 hours. If you cancel it, it will be considered completed and no credits will be issued. Your teacher will be informed that you are unable to attend."
}
