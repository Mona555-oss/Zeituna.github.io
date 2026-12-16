package com.alfleyla.zeituna.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.models.AvailabilityWindow
import com.alfleyla.zeituna.profile.AvailabilityViewModel
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.booking.DateSelectionCard
import com.alfleyla.zeituna.utils.DateTimeUtils
import com.alfleyla.zeituna.utils.PlatformVerticalScrollbar
import kotlinx.datetime.*

private val weekdayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** Every 30 minutes from 00:00 to 24:00. */
private val timeOptions: List<String> = (0..48).map { i ->
    val m = i * 30
    "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
}

@Composable
fun AvailabilityScreen(
    viewModel: AvailabilityViewModel,
    teacherTimeZone: String?,
    onBack: () -> Unit
) {
    val weeklyHours by viewModel.weeklyHours.collectAsState()
    val timeOff by viewModel.timeOff.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val message by viewModel.message.collectAsState()

    var addHoursForDay by remember { mutableStateOf<Int?>(null) }
    var showAddDayOff by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val tzLabel = teacherTimeZone?.takeIf { it.isNotBlank() } ?: "Europe/Madrid"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Availability", color = Color.White) },
                backgroundColor = TurquoisePrimary,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scrollState).padding(16.dp)
            ) {
                if (isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = TurquoisePrimary)
                }
                message?.let {
                    Card(
                        backgroundColor = Color(0xFFE0F2F1),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(it, Modifier.weight(1f), color = TurquoiseDark)
                            IconButton(onClick = { viewModel.clearMessage() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TurquoiseDark)
                            }
                        }
                    }
                }

                SectionTitle("Weekly hours")
                Text(
                    "Students can book lessons inside these hours. Times are in your time zone ($tzLabel).",
                    fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 8.dp)
                )

                (1..7).forEach { day ->
                    WeekdayRow(
                        name = weekdayNames[day - 1],
                        windows = weeklyHours.filter { it.weekday == day },
                        onAdd = { addHoursForDay = day },
                        onDelete = { viewModel.deleteWeeklyHours(it) }
                    )
                }

                Spacer(Modifier.height(24.dp))
                SectionTitle("Days off")
                Text(
                    "No lessons can be booked on these days. Lessons already booked are not cancelled.",
                    fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 8.dp)
                )

                if (timeOff.isEmpty()) {
                    Text("No upcoming days off.", color = TurquoiseDark, modifier = Modifier.padding(vertical = 8.dp))
                }
                timeOff.forEach { item ->
                    Card(elevation = 1.dp, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(formatDay(item.day), fontWeight = FontWeight.Bold, color = TurquoiseDark)
                                item.note?.let { Text(it, fontSize = 13.sp, color = Color.Gray) }
                            }
                            IconButton(onClick = { viewModel.deleteTimeOff(item) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove day off", tint = Color.Gray)
                            }
                        }
                    }
                }

                Button(
                    onClick = { showAddDayOff = true },
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Add day off", color = Color.White)
                }
                Spacer(Modifier.height(48.dp))
            }
            PlatformVerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                scrollState = scrollState
            )
        }
    }

    addHoursForDay?.let { day ->
        AddHoursDialog(
            dayName = weekdayNames[day - 1],
            onDismiss = { addHoursForDay = null },
            onSave = { start, end ->
                viewModel.addWeeklyHours(day, start, end)
                addHoursForDay = null
            }
        )
    }

    if (showAddDayOff) {
        AddDayOffDialog(
            onDismiss = { showAddDayOff = false },
            onSave = { day, note ->
                viewModel.addTimeOff(day, note)
                showAddDayOff = false
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun WeekdayRow(
    name: String,
    windows: List<AvailabilityWindow>,
    onAdd: () -> Unit,
    onDelete: (AvailabilityWindow) -> Unit
) {
    Card(elevation = 1.dp, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.width(100.dp))
            Column(Modifier.weight(1f)) {
                if (windows.isEmpty()) {
                    Text("Not available", color = Color.Gray, fontSize = 14.sp)
                }
                windows.forEach { w ->
                    Row(
                        Modifier
                            .padding(vertical = 2.dp)
                            .background(Color(0xFFE0F2F1), RoundedCornerShape(16.dp))
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${AvailabilityViewModel.display(w.start_time)} – ${AvailabilityViewModel.display(w.end_time)}",
                            color = TurquoiseDark, fontSize = 14.sp
                        )
                        IconButton(onClick = { onDelete(w) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Remove hours", tint = Color.Gray, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            TextButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null, tint = TurquoisePrimary)
                Text("Add", color = TurquoisePrimary)
            }
        }
    }
}

@Composable
private fun AddHoursDialog(dayName: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var start by remember { mutableStateOf("09:00") }
    var end by remember { mutableStateOf("13:00") }
    val valid = AvailabilityViewModel.toMinutes(end) > AvailabilityViewModel.toMinutes(start)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add hours on $dayName") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("From", Modifier.width(56.dp))
                    TimeDropdown(start, timeOptions.dropLast(1)) { start = it }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("To", Modifier.width(56.dp))
                    TimeDropdown(end, timeOptions.drop(1)) { end = it }
                }
                if (!valid) {
                    Text("The end time must be after the start time.", color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(start, end) }, enabled = valid) { Text("Save", color = if (valid) TurquoisePrimary else Color.Gray) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Color.Gray) } },
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun TimeDropdown(value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, border = BorderStroke(1.dp, TurquoisePrimary)) {
            Text(value, color = TurquoiseDark)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = TurquoiseDark)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            options.forEach { option ->
                DropdownMenuItem(onClick = {
                    onSelect(option)
                    expanded = false
                }) { Text(option) }
            }
        }
    }
}

@Composable
private fun AddDayOffDialog(onDismiss: () -> Unit, onSave: (String, String?) -> Unit) {
    val localTZ = remember { DateTimeUtils.safeTimeZone(null) }
    val today = remember(localTZ) { Clock.System.now().toLocalDateTime(localTZ).date }
    var selected by remember { mutableStateOf(today) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a day off") },
        text = {
            Column {
                DateSelectionCard(selectedDate = selected, onDateSelected = { selected = it }, localTZ = localTZ)
                Text(
                    "Selected: ${formatDay(selected.toString())}",
                    fontWeight = FontWeight.Bold, color = TurquoiseDark, modifier = Modifier.padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(100) },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected.toString(), note) }) { Text("Save", color = TurquoisePrimary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Color.Gray) } },
        shape = RoundedCornerShape(12.dp)
    )
}

private fun formatDay(day: String): String = try {
    val d = LocalDate.parse(day)
    "${weekdayNames[d.dayOfWeek.isoDayNumber - 1]}, ${d.dayOfMonth} ${d.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${d.year}"
} catch (_: Exception) { day }
