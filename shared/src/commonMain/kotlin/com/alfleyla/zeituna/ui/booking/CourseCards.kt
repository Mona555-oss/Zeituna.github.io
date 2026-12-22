package com.alfleyla.zeituna.ui.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alfleyla.zeituna.data.models.LessonService
import com.alfleyla.zeituna.data.models.formatMoney
import com.alfleyla.zeituna.theme.TurquoiseDark
import com.alfleyla.zeituna.theme.TurquoisePrimary
import com.alfleyla.zeituna.ui.CardBorder
import com.alfleyla.zeituna.ui.CardShape
import com.alfleyla.zeituna.ui.SoftText

@Composable
fun ServiceCard(service: LessonService, discount: Double, modifier: Modifier, onClick: () -> Unit) {
    val finalPrice = (service.price - discount).coerceAtLeast(0.0)
    Card(
        elevation = 2.dp,
        shape = CardShape,
        border = CardBorder,
        modifier = modifier.clip(CardShape).clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = service.course_name,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TurquoiseDark
            )
            Text(
                text = listOfNotNull(
                    if (service.count == 1) "1 lesson" else "${service.count} lessons",
                    "${service.duration} minutes",
                    service.validity_days?.let { "valid for $it days" }
                ).joinToString("  |  "),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TurquoisePrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (service.count > 1 && !service.is_trial) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(50))
                        .background(TurquoisePrimary.copy(alpha = 0.1f)).padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null, tint = TurquoisePrimary, modifier = Modifier.size(14.dp))
                    Text(
                        "Personal lessons included", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TurquoisePrimary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
            service.description?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    text = it,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = SoftText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (discount > 0) {
                        Text(
                            text = "$${formatMoney(service.price)}",
                            fontSize = 14.sp,
                            color = SoftText,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                    Text(
                        text = "$${formatMoney(finalPrice)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TurquoisePrimary
                    )
                    if (service.count > 1) {
                        Text("$${formatMoney(finalPrice / service.count)} per lesson", fontSize = 13.sp, color = SoftText)
                    }
                }
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("View course", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun PromoCodeCard(
    code: String,
    onCodeChange: (String) -> Unit,
    error: String?,
    success: String?,
    enabled: Boolean,
    onApply: () -> Unit,
    modifier: Modifier
) {
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Enter a promo code", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    label = { Text("Promo code") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = error != null,
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = TurquoisePrimary,
                        focusedLabelColor = TurquoisePrimary
                    )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onApply,
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(backgroundColor = TurquoisePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Apply", color = Color.White)
                }
            }
            (error ?: success)?.let {
                Text(
                    text = it,
                    color = if (error != null) MaterialTheme.colors.error else TurquoisePrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
fun EarnDiscountCard(modifier: Modifier, onClick: () -> Unit) {
    Card(elevation = 2.dp, shape = CardShape, border = CardBorder, modifier = modifier) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Get a discount", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TurquoiseDark)
            Text(
                text = "Watch a short film scene and answer three questions to get a discount code.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = SoftText,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = onClick,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TurquoisePrimary)
            ) {
                Text("Go to materials", color = TurquoisePrimary)
            }
        }
    }
}
