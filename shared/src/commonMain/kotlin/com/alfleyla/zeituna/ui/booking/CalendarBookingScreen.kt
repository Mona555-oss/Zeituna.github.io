package com.alfleyla.zeituna.ui.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.booking.BookingViewModel
import com.alfleyla.zeituna.booking.CalendarBookingViewModel
import com.alfleyla.zeituna.data.models.TimeSlot
import com.alfleyla.zeituna.data.PaymentRepository
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.data.models.formatMoney
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.utils.*
import kotlinx.datetime.*
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.bg
import silentspace.shared.generated.resources.style
@Composable
fun CalendarBookingScreen(
    viewModel: CalendarBookingViewModel,
    promoViewModel: BookingViewModel,
    service: LessonService,
    existingBookingId: String? = null,
    promoCode: String? = null,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val slots by viewModel.slots.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val bookingStatus by viewModel.bookingStatus.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val freshServiceDetails by viewModel.serviceDetails.collectAsState()
    
    val localTZ = remember { DateTimeUtils.safeTimeZone(null) }
    val isPrepaid = existingBookingId != null

    val safeNowDate = remember(localTZ) {
        try {
            Clock.System.now().toLocalDateTime(localTZ).date
        } catch (t: Throwable) {
            Clock.System.now().toLocalDateTime(TimeZone.UTC).date
        }
    }
    
    var selectedDate by remember { mutableStateOf(safeNowDate) }
    var selectedTime by remember { mutableStateOf<String?>(null) }
    var agreedToTerms by remember { mutableStateOf(false) }
    var showMarginDialog by remember { mutableStateOf(false) }

    // Students agree to the terms with their first purchase; later ones only show a reminder.
    val hasBoughtBefore by viewModel.hasPreviousPurchases.collectAsState()
    val showTermsSection = !isPrepaid && hasBoughtBefore == false

    val creditBalance by viewModel.creditBalance.collectAsState()
    var useCredits by remember { mutableStateOf(true) }

    // The code may come from the courses page, or be typed here before paying.
    var promoCodeInput by remember { mutableStateOf(promoCode ?: "") }
    val activePromo by promoViewModel.activePromo.collectAsState()
    val promoError by promoViewModel.promoError.collectAsState()
    val promo = activePromo?.takeIf { !isPrepaid && it.code == promoCodeInput.trim().uppercase() }
    // A code that was typed but not applied: nobody should pay the full price by mistake.
    val promoWaiting = !isPrepaid && promoCodeInput.isNotBlank() && promo == null && promoError == null
    LaunchedEffect(Unit) {
        if (promoCode == null) promoViewModel.clearPromo()
    }

    val price = (service.price - (promo?.discount ?: 0.0)).coerceAtLeast(0.0)
    val creditsToUse = if (!isPrepaid && useCredits) minOf(creditBalance, price).coerceAtLeast(0.0) else 0.0
    val leftToPay = price - creditsToUse
    val nothingToPay = formatMoney(leftToPay) == "0.00"
    LaunchedEffect(Unit) {
        if (!isPrepaid) {
            viewModel.refreshCredits()
            viewModel.refreshPurchaseHistory()
        }
    }

    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        val currentUrl = platformGetCurrentUrl()
        if (currentUrl.contains("payment=success")) {
            val savedDate = platformGetSessionData("pending_date")
            val savedTime = platformGetSessionData("pending_time")
            val orderId = PaymentRepository.orderIdFromReturnUrl(currentUrl)

            if (!savedDate.isNullOrBlank() && !savedTime.isNullOrBlank() && orderId != null) {
                platformPutSessionData("pending_date", "")
                platformPutSessionData("pending_time", "")
                platformClearUrlParams()

                selectedDate = LocalDate.parse(savedDate)
                selectedTime = savedTime

                viewModel.completeCheckout(paypalOrderId = orderId, date = savedDate, time = savedTime)
            }
        }
    }

    LaunchedEffect(selectedDate) {
        service.id?.let { sId ->
            viewModel.fetchAvailability(sId, selectedDate.toString())
        }
    }

    if (bookingStatus?.isSuccess == true) {
        BookingSuccessScreen(onGoToProfile = {
            viewModel.clearBookingStatus()
            onSuccess()
        })
        return
    }

    if (showMarginDialog) {
        AlertDialog(
            onDismissRequest = { showMarginDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red)
                    Spacer(Modifier.width(8.dp))
                    Text("Scheduling Rule")
                }
            },
            text = {
                Column {
                    Text("Lessons have to be booked in 20 hours or more in advance. Please choose a later time slot.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Read our terms of service to know more.",
                        color = TurquoisePrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            platformOpenUrl("https://zeitun-a.com/terms_of_service.html")
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showMarginDialog = false }) {
                    Text("OK", color = TurquoisePrimary)
                }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFFBF0))) {
        val isStyle = service.course_name.contains("MSA", ignoreCase = true)
        val bgResource = if (isStyle) Res.drawable.style else Res.drawable.bg
        
        Image(
            painter = painterResource(bgResource),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .then(if (isStyle) Modifier else Modifier.padding(40.dp))
                .alpha(0.12f),
            contentScale = if (isStyle) ContentScale.Crop else ContentScale.Fit
        )

        Scaffold(
            backgroundColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(if (isPrepaid) "Schedule Lesson" else "Select Date and Time", color = Color.White) },
                    backgroundColor = TurquoisePrimary,
                    navigationIcon = {
                        IconButton(onClick = {
                            viewModel.clearBookingStatus()
                            onBack()
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    },
                    elevation = 4.dp
                )
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent)
                        .verticalScroll(scrollState)
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Choose a Date",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoiseDark,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    DateSelectionCard(
                        selectedDate = selectedDate,
                        onDateSelected = { 
                            selectedDate = it
                            selectedTime = null
                        },
                        localTZ = localTZ
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Available Slots",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoiseDark,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = TurquoisePrimary)
                        }
                    } else if (slots.isEmpty()) {
                        Text(
                            text = "No available slots for this date.",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            color = TurquoiseDark
                        )
                    } else {
                        TimeSlotGrid(
                            slots = slots,
                            selectedTime = selectedTime,
                            selectedDate = selectedDate,
                            onTimeSelected = { selectedTime = it }
                        )
                    }

                    if (startsWithin24Hours(selectedDate, selectedTime, slots)) {
                        Text(
                            text = "Please note: this lesson begins in less than 24 hours. If it is cancelled, it can no longer be returned to your course in full.",
                            fontSize = 14.sp,
                            color = TurquoiseDark,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }

                    if (!isPrepaid && service.isPackage && service.price > 0) {
                        Spacer(modifier = Modifier.height(24.dp))
                        PromoCodeCard(
                            code = promoCodeInput,
                            onCodeChange = {
                                promoCodeInput = it.uppercase()
                                if (promoError != null) promoViewModel.clearPromo()
                            },
                            error = promoError,
                            success = when {
                                promo != null -> "Code applied: $${formatMoney(promo.discount)} off"
                                promoWaiting -> "Press Apply to use your code, or empty the field."
                                else -> null
                            },
                            enabled = promoCodeInput.isNotBlank() && promo == null && !isLoading,
                            onApply = { promoViewModel.validateCode(promoCodeInput) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!isPrepaid && creditBalance > 0 && price > 0) {
                        Spacer(modifier = Modifier.height(24.dp))
                        CreditsSection(creditBalance, price, creditsToUse, useCredits) { useCredits = it }
                    }

                    if (showTermsSection) {
                        Spacer(modifier = Modifier.height(24.dp))
                        TermsSection(
                            agreed = agreedToTerms,
                            onAgreedChange = { agreedToTerms = it }
                        )
                    } else if (!isPrepaid && hasBoughtBefore == true) {
                        Text(
                            text = "By completing this purchase, you accept our terms of service.",
                            fontSize = 13.sp,
                            color = TurquoiseDark,
                            modifier = Modifier.padding(top = 24.dp)
                        )
                        TermsLink()
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = {
                            val sId = service.id
                            val time = selectedTime
                            val teacherTz = slots.firstOrNull { it.start == time }?.teacherTimeZone

                            if (sId != null && time != null) {
                                val marginCheck = viewModel.validateSchedulingMargin(selectedDate.toString(), time, teacherTz)
                                if (marginCheck.isFailure) {
                                    showMarginDialog = true
                                    return@Button
                                }

                                if (isPrepaid) {
                                    viewModel.schedulePackageLesson(
                                        bookingId = existingBookingId!!,
                                        date = selectedDate.toString(),
                                        time = time
                                    )
                                } else {
                                    if (showTermsSection && agreedToTerms) {
                                        viewModel.updatePurchaseAgreement()
                                    }
                                    
                                    platformPutSessionData("pending_date", selectedDate.toString())
                                    platformPutSessionData("pending_time", time)
                                    platformPutSessionData("pending_sid", sId)

                                    // The server decides the price; we only say which course and promo code.
                                    val baseUrl = platformGetCurrentUrl().substringBefore("?").substringBefore("#")
                                    viewModel.startCheckout(
                                        serviceId = sId,
                                        promoCode = promo?.code,
                                        date = selectedDate.toString(),
                                        time = time,
                                        returnBase = baseUrl,
                                        useCredits = creditsToUse > 0
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        enabled = selectedTime != null && (isPrepaid || hasBoughtBefore != null) &&
                            (!showTermsSection || agreedToTerms) && !promoWaiting && !isLoading,
                        colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                isPrepaid -> "Confirm Schedule"
                                nothingToPay && creditsToUse > 0 -> "Pay with credits"
                                nothingToPay -> "Confirm"
                                else -> "Pay $${formatMoney(leftToPay)} with PayPal"
                            },
                            color = Color.White,
                            fontSize = 18.sp
                        )
                    }

                    if (bookingStatus?.isFailure == true) {
                        val errorMsg = bookingStatus?.exceptionOrNull()?.message ?: "Booking failed"
                        Text(
                            text = errorMsg,
                            color = Color.Red,
                            modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(64.dp))
                }

                PlatformVerticalScrollbar(
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    scrollState = scrollState
                )
            }
        }
    }
}

@Composable
fun DateSelectionCard(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    localTZ: TimeZone
) {
    val isWeb = remember { platformGetCurrentUrl().startsWith("http") }

    val today = remember(localTZ) {
        try {
            Clock.System.now().toLocalDateTime(localTZ).date
        } catch (t: Throwable) {
            Clock.System.now().toLocalDateTime(TimeZone.UTC).date
        }
    }

    if (!isWeb) {
        Card(
            elevation = 2.dp,
            shape = RoundedCornerShape(12.dp),
            backgroundColor = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.fillMaxWidth()
        ) {
            val dates = (0..20).map { today.plus(it, DateTimeUnit.DAY) }

            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(180.dp).padding(8.dp),
                userScrollEnabled = false
            ) {
                items(dates) { date ->
                    val isSelected = date == selectedDate
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .background(
                                color = if (isSelected) TurquoisePrimary else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onDateSelected(date) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else Color.Black
                            )
                            Text(
                                text = date.month.name.take(3),
                                fontSize = 9.sp,
                                color = if (isSelected) Color.White else Color.Gray
                            )
                        }
                    }
                }
            }
        }
    } else {
        var weekOffset by remember { mutableStateOf(0) }
        val dates = remember(today, weekOffset) {
            val start = today.plus(weekOffset * 7, DateTimeUnit.DAY)
            (0..20).map { start.plus(it, DateTimeUnit.DAY) }
        }

        Card(
            elevation = 2.dp,
            shape = RoundedCornerShape(12.dp),
            backgroundColor = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (weekOffset > 0) weekOffset-- },
                        enabled = weekOffset > 0
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowLeft,
                            contentDescription = "Previous Week",
                            tint = if (weekOffset > 0) TurquoisePrimary else Color.Gray
                        )
                    }

                    Text(
                        text = "${dates.first().month.name} ${dates.first().year}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TurquoiseDark
                    )

                    IconButton(
                        onClick = { if (weekOffset < 25) weekOffset++ },
                        enabled = weekOffset < 25
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = "Next Week",
                            tint = if (weekOffset < 25) TurquoisePrimary else Color.Gray
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier.height(188.dp).padding(8.dp),
                    userScrollEnabled = false
                ) {
                    items(dates) { date ->
                        val isSelected = date == selectedDate
                        Box(
                            modifier = Modifier
                                .height(56.dp)   // fixed, so the text fits however narrow the screen is
                                .padding(2.dp)
                                .background(
                                    color = if (isSelected) TurquoisePrimary else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onDateSelected(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = date.dayOfWeek.name.take(3),
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    color = if (isSelected) Color.White else Color.Gray
                                )
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color.Black
                                )
                                Text(
                                    text = date.month.name.take(3),
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    color = if (isSelected) Color.White else Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeSlotGrid(
    slots: List<TimeSlot>,
    selectedTime: String?,
    selectedDate: LocalDate? = null,
    onTimeSelected: (String) -> Unit
) {
    val localTZ = remember { DateTimeUtils.safeTimeZone(null) }
    val dateStr = selectedDate?.toString() ?: ""

    Column {
        val chunkedSlots = slots.chunked(3)
        chunkedSlots.forEach { rowSlots ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowSlots.forEach { slot ->
                    val rawTime = slot.start.take(5)
                    val localDT = remember(dateStr, rawTime, localTZ) {
                        if (dateStr.isNotEmpty()) {
                            DateTimeUtils.convertTeacherToLocal(dateStr, rawTime, slot.teacherTimeZone, localTZ)
                        } else null
                    }
                    val displayTime = localDT?.time?.toString()?.take(5) ?: rawTime
                    val isSelected = rawTime == selectedTime

                    Card(
                        elevation = 1.dp,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TurquoisePrimary),
                        backgroundColor = if (isSelected) TurquoisePrimary else Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .weight(1f)
                            .padding(4.dp)
                            .clickable { onTimeSelected(rawTime) }
                    ) {
                        Text(
                            text = displayTime,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center,
                            color = if (isSelected) Color.White else TurquoiseDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                repeat(3 - rowSlots.size) {
                    Spacer(modifier = Modifier.weight(1f).padding(4.dp))
                }
            }
        }
    }
}

private fun startsWithin24Hours(date: LocalDate, time: String?, slots: List<TimeSlot>): Boolean {
    val slot = slots.firstOrNull { it.start == time } ?: return false
    return try {
        val start = LocalDateTime(date, LocalTime.parse(slot.start.padStart(5, '0').take(5)))
            .toInstant(DateTimeUtils.safeTimeZone(slot.teacherTimeZone, preferMadrid = true))
        (start - Clock.System.now()).inWholeMinutes < 24 * 60
    } catch (e: Throwable) {
        false
    }
}

@Composable
private fun CreditsSection(
    balance: Double,
    price: Double,
    used: Double,
    useCredits: Boolean,
    onUseCreditsChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { onUseCreditsChange(!useCredits) }
        ) {
            Checkbox(
                checked = useCredits,
                onCheckedChange = onUseCreditsChange,
                colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary)
            )
            Text(
                text = "Use my credits (${formatMoney(balance)} available)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
        PriceLine("Price", "$${formatMoney(price)}")
        if (used > 0) PriceLine("Credits", "-$${formatMoney(used)}")
        PriceLine("Left to pay", "$${formatMoney(price - used)}", bold = true)
    }
}

@Composable
private fun PriceLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val weight = if (bold) FontWeight.Bold else FontWeight.Normal
        Text(label, fontSize = 14.sp, fontWeight = weight, color = Color.Black)
        Text(value, fontSize = 14.sp, fontWeight = weight, color = Color.Black)
    }
}

@Composable
private fun TermsRow(condition: String, result: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(condition, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Text(result, fontSize = 14.sp, lineHeight = 19.sp, color = Color.Black)
    }
}

@Composable
private fun TermsLink() {
    Text(
        text = "Read the full terms of service",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TurquoisePrimary,
        modifier = Modifier.padding(top = 6.dp).clickable {
            platformOpenUrl("https://zeitun-a.com/terms_of_service.html")
        }
    )
}

@Composable
fun TermsSection(agreed: Boolean, onAgreedChange: (Boolean) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Purchase terms",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TurquoiseDark
        )
        Text(
            text = "Payments are non-refundable. Lessons may be cancelled under the following conditions:",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = Color.Black,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        TermsRow("More than 24 hours in advance", "The lesson is returned to your course.")
        TermsRow("Between 24 and 5 hours in advance", "Half of the lesson price is issued as credits.")
        TermsRow("Less than 5 hours in advance, or absence", "The lesson is considered completed.")
        TermsRow("Cancellation by the teacher", "The lesson is always returned to your course.")
        TermsLink()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Checkbox(
                checked = agreed,
                onCheckedChange = onAgreedChange,
                colors = CheckboxDefaults.colors(checkedColor = TurquoisePrimary)
            )
            Text(
                text = "I have read and accept the purchase terms and the terms of service.",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    }
}

@Composable
fun BookingSuccessScreen(onGoToProfile: () -> Unit) {
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFFFBF0))
                .verticalScroll(scrollState)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(100.dp),
                tint = TurquoisePrimary
            )
            Text(
                text = "Booking Confirmed!",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TurquoiseDark,
                modifier = Modifier.padding(top = 24.dp)
            )
            Text(
                text = "Your lesson has been successfully scheduled and added to your profile.",
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
                color = Color.Black
            )
            Button(
                onClick = onGoToProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp)
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Go to My Profile", color = Color.White)
            }
        }
        PlatformVerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            scrollState = scrollState
        )
    }
}
