package com.alfleyla.zeituna.ui.booking

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.booking.BookingViewModel
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.data.models.formatMoney
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.ui.CardGrid
import com.alfleyla.zeituna.ui.IllustratedPage
import com.alfleyla.zeituna.ui.SectionTitle
import com.alfleyla.zeituna.ui.SoftText
import org.jetbrains.compose.resources.painterResource
import silentspace.shared.generated.resources.Res
import silentspace.shared.generated.resources.style
import silentspace.shared.generated.resources.sub_icon

@Composable
fun BookingScreen(
    viewModel: BookingViewModel,
    onBackToProfile: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToMaterials: () -> Unit,
    onServiceClick: (LessonService, String?) -> Unit
) {
    val services by viewModel.services.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    var promoCodeInput by remember { mutableStateOf("") }
    val activePromo by viewModel.activePromo.collectAsState()
    val promoError by viewModel.promoError.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.fetchServices()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                backgroundColor = TurquoisePrimary,
                contentPadding = PaddingValues(0.dp),
                elevation = 4.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    TextButton(
                        onClick = {
                            viewModel.clearPromo()
                            onBackToProfile()
                        },
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("My lessons", color = Color.White, fontSize = 12.sp)
                    }

                    Image(
                        painter = painterResource(Res.drawable.sub_icon),
                        contentDescription = null,
                        modifier = Modifier.height(40.dp).align(Alignment.Center)
                    )

                    TextButton(
                        onClick = onLogout,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Text("Log out", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            IllustratedPage(art = Res.drawable.style, artScale = ContentScale.Crop, artAlpha = 0.12f) { width ->
                val columns = if (width >= 600.dp) 2 else 1
                val promo = activePromo?.takeIf { it.code == promoCodeInput.trim().uppercase() }

                Text(
                    text = "Choose your course",
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = TurquoiseDark
                )
                Text(
                    text = "Select a course to see the details and choose your first lesson.",
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = SoftText,
                    modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                )

                if (services.isEmpty() && !isLoading) {
                    Text("There are no courses available at the moment.", color = SoftText)
                }
                CardGrid(services, columns) { service, modifier ->
                    val servicePromo = promo?.takeIf { service.isPackage }
                    ServiceCard(service, servicePromo?.discount ?: 0.0, modifier) {
                        onServiceClick(service, servicePromo?.code)
                    }
                }

                SectionTitle("Discounts")
                Text(
                    text = "Promo codes work on packages of lessons, not on trial or single lessons.",
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = SoftText,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                CardGrid(listOf("code", "earn"), columns) { kind, modifier ->
                    if (kind == "code") {
                        PromoCodeCard(
                            code = promoCodeInput,
                            onCodeChange = {
                                promoCodeInput = it.uppercase()
                                if (promoError != null) viewModel.clearPromo()
                            },
                            error = promoError,
                            success = promo?.let { "Code applied: $${formatMoney(it.discount)} off" },
                            enabled = promoCodeInput.isNotBlank() && !isLoading,
                            onApply = { viewModel.validateCode(promoCodeInput) },
                            modifier = modifier
                        )
                    } else {
                        EarnDiscountCard(modifier, onNavigateToMaterials)
                    }
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
expect fun VideoPlayer(url: String, modifier: Modifier)
