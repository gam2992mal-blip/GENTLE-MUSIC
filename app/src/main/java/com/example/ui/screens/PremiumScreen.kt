package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.AppConfig
import com.example.data.model.PaymentOrder
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert

@Composable
fun PremiumScreen(
    isPremium: Boolean,
    appConfig: AppConfig,
    orders: List<PaymentOrder>,
    onSubmitPayment: (String, Long, String, String, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedPlan by remember { mutableStateOf("monthly") }
    var paymentMethod by remember { mutableStateOf("instapay") }
    var referenceNumber by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val plans = listOf(
        Triple("weekly", tr("أسبوعي", "Weekly"), appConfig.weeklyPriceEgp),
        Triple("monthly", tr("شهري", "Monthly"), appConfig.monthlyPriceEgp),
        Triple("yearly", tr("سنوي (أفضل توفير)", "Yearly (Best Value)"), appConfig.yearlyPriceEgp),
    )
    val selectedPrice = plans.firstOrNull { it.first == selectedPlan }?.third ?: appConfig.monthlyPriceEgp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("GENTLE PREMIUM", style = MaterialTheme.typography.headlineMedium, color = GoldPremium)
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GoldPremium.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GoldPremium.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = GoldPremium)
                        Text(
                            if (isPremium) tr("حسابك مفعّل على GENTLE PREMIUM!", "Your GENTLE PREMIUM is Active!")
                            else tr("مزايا GENTLE PREMIUM", "GENTLE PREMIUM Perks"),
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldPremium,
                        )
                    }
                    listOf(
                        tr("✓ إزالة جميع الإعلانات الصوتية والمرئية", "✓ Zero audio, image, or video ads"),
                        tr("✓ جودة صوت أعلى Studio Lossless عند توفرها", "✓ Higher Studio audio quality"),
                        tr("✓ تنزيل المحتوى المصرح به للاستماع بدون إنترنت", "✓ Offline downloads for licensed tracks"),
                        tr("✓ تخصيص المشغل وشارة Premium", "✓ Custom player themes & PRO badge"),
                    ).forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Text(tr("اختر الخطة (بالجنيه المصري)", "Select Plan (EGP)"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                plans.forEach { (key, label, price) ->
                    val selected = selectedPlan == key
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { selectedPlan = key },
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.5.dp,
                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("$price ج.م", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = GoldPremium)
                        }
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("طريقة الدفع اليدوي", "Manual Payment Method"), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = paymentMethod == "instapay", onClick = { paymentMethod = "instapay" }, label = { Text("InstaPay (يدوي)") })
                        FilterChip(selected = paymentMethod == "cash", onClick = { paymentMethod = "cash" }, label = { Text(tr("كاش", "Cash")) })
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (paymentMethod == "instapay") {
                                "حساب الاستقبال (InstaPay): ${appConfig.instapayHandle}\nالمبلغ المطلوب: $selectedPrice جنيه مصري."
                            } else {
                                "${appConfig.cashInstructions}\nالمبلغ المطلوب: $selectedPrice جنيه مصري."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    OutlinedTextField(
                        value = referenceNumber,
                        onValueChange = { referenceNumber = it },
                        label = { Text(tr("رقم العملية / المرجع (لا يتكرر)", "Transaction reference number")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(tr("ملاحظة اختيارية", "Optional note")) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldLive)
                        Text(
                            tr(
                                "أمان: لا يوجد ربط رسمي مع InstaPay — يتم التحقق يدويًا بواسطة الإدارة. لن نطلب منك أبدًا كلمة مرور أو كود OTP.",
                                "Safety: Manual verification only (no official InstaPay link). We never ask for passwords or OTP codes."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            if (referenceNumber.trim().length >= 4) {
                                onSubmitPayment(selectedPlan, selectedPrice, paymentMethod, referenceNumber, note)
                                referenceNumber = ""
                                note = ""
                            }
                        },
                        enabled = referenceNumber.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPremium),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.Black)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("إرسال طلب الدفع للمراجعة", "Submit Payment Order"), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(tr("سجل طلبات الدفع", "Payment History"), style = MaterialTheme.typography.titleMedium)
        }
        if (orders.isEmpty()) {
            item {
                Text(tr("لا توجد طلبات دفع سابقة.", "No payment orders yet."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(orders, key = { it.id }) { o ->
                val statusColor = when (o.status) {
                    "approved" -> EmeraldLive
                    "rejected" -> RoseAlert
                    else -> GoldPremium
                }
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${o.orderNumber} • ${o.planType} (${o.amountEgp} ج.م)", style = MaterialTheme.typography.titleSmall)
                            Text("${o.paymentMethod.uppercase()} • ${o.referenceNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (o.adminNote.isNotBlank()) Text(o.adminNote, style = MaterialTheme.typography.labelSmall, color = statusColor)
                        }
                        Text(o.status.uppercase(), style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
