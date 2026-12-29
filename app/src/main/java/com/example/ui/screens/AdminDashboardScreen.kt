package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.importer.ImportPreviewResult
import com.example.data.importer.LinkInspectionResult
import com.example.data.model.AdCampaign
import com.example.data.model.AppConfig
import com.example.data.model.AuditLog
import com.example.data.model.ImportLog
import com.example.data.model.ModerationReport
import com.example.data.model.PaymentOrder
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.data.model.UserAccount
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert

@Composable
fun AdminDashboardScreen(
    users: List<UserAccount>,
    tracks: List<Track>,
    payments: List<PaymentOrder>,
    ads: List<AdCampaign>,
    reports: List<ModerationReport>,
    auditLogs: List<AuditLog>,
    importedPlaylists: List<Playlist> = emptyList(),
    importLogs: List<ImportLog> = emptyList(),
    appConfig: AppConfig,
    statusMessage: String?,
    onBack: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveTrack: (Track) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onBulkImportJson: (String) -> Unit,
    onImportPreview: (
        preview: ImportPreviewResult,
        overrideRights: String,
        overrideLicense: String,
        confirmLicense: Boolean,
        publishNow: Boolean,
        onDone: (Result<Pair<Int, Int>>) -> Unit,
    ) -> Unit = { _, _, _, _, _, cb -> cb(Result.success(0 to 0)) },
    onRefreshPlaylist: (Playlist, String, (Result<Pair<Int, Int>>) -> Unit) -> Unit = { _, _, cb -> cb(Result.success(0 to 0)) },
    onLogBlockedInspection: (LinkInspectionResult) -> Unit = {},
    onToggleSuspend: (UserAccount) -> Unit,
    onTogglePremium: (UserAccount) -> Unit,
    onSetRole: (String, String) -> Unit,
    onVerifyArtist: (String, Boolean) -> Unit,
    onReviewPayment: (PaymentOrder, Boolean, String) -> Unit,
    onSaveAd: (AdCampaign) -> Unit,
    onResolveReport: (String, String) -> Unit,
    onSaveConfig: (AppConfig) -> Unit,
    onSendBroadcast: (String, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableStateOf("stats") }
    var showAddTrack by remember { mutableStateOf(false) }
    var showBulkImport by remember { mutableStateOf(false) }
    var showAddAd by remember { mutableStateOf(false) }
    var showBroadcast by remember { mutableStateOf(false) }

    val confirmedRevenue = remember(payments) {
        payments.filter { it.status == "approved" }.sumOf { it.amountEgp }
    }
    val totalPlays = remember(tracks) { tracks.sumOf { it.playCount } }
    val pendingPayments = remember(payments) { payments.count { it.status == "pending" } }
    val openReports = remember(reports) { reports.count { it.status == "open" } }
    val activeAdsImpressions = remember(ads) { ads.sumOf { it.impressions } }
    val activeAdsClicks = remember(ads) { ads.sumOf { it.clicks } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(tr("لوحة تحكم GENTLE MUSIC", "Admin Control Panel"), style = MaterialTheme.typography.titleLarge)
                Text(tr("صلاحيات المالك والإدارة", "Owner & Admin Console"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { showBroadcast = true }) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Broadcast", tint = MaterialTheme.colorScheme.primary)
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(statusMessage, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        val tabs = listOf(
            "stats" to "الإحصائيات",
            "import" to "استيراد الموسيقى",
            "tracks" to "الأغاني (${tracks.size})",
            "users" to "المستخدمين (${users.size})",
            "payments" to "المدفوعات ($pendingPayments)",
            "ads" to "الإعلانات (${ads.size})",
            "reports" to "البلاغات ($openReports)",
            "settings" to "الإعدادات",
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tabs) { (k, label) ->
                FilterChip(selected = tab == k, onClick = { tab = k }, label = { Text(label) })
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                "stats" -> {
                    item {
                        Button(
                            onClick = onSeedCatalog,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("تهيئة المكتبة المرخّصة الأساسية بنقرة واحدة")
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("المستخدمون", "${users.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            StatCard("الأغاني", "${tracks.size}", Color(0xFF8B5CF6), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("الاستماعات", "$totalPlays", Color(0xFF38BDF8), Modifier.weight(1f))
                            StatCard("الإيرادات المؤكدة", "$confirmedRevenue ج.م", EmeraldLive, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StatCard("طلبات معلقة", "$pendingPayments", GoldPremium, Modifier.weight(1f))
                            StatCard("بلاغات مفتوحة", "$openReports", RoseAlert, Modifier.weight(1f))
                        }
                    }
                    item {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("أداء الحملات الإعلانية", style = MaterialTheme.typography.titleMedium)
                                Text("الظهور: $activeAdsImpressions • الضغطات: $activeAdsClicks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(12.dp))
                                val barValues = listOf(
                                    users.size.coerceAtLeast(1).toFloat(),
                                    tracks.size.coerceAtLeast(1).toFloat(),
                                    (totalPlays / 100L).coerceAtLeast(1L).toFloat(),
                                    payments.size.coerceAtLeast(1).toFloat(),
                                    ads.size.coerceAtLeast(1).toFloat(),
                                )
                                val maxV = barValues.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                                val barColor = MaterialTheme.colorScheme.primary
                                Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                                    val count = barValues.size
                                    val slot = size.width / count
                                    val bw = slot * 0.56f
                                    barValues.forEachIndexed { idx, v ->
                                        val h = (v / maxV) * (size.height - 16f)
                                        val left = idx * slot + (slot - bw) / 2f
                                        drawRoundRect(
                                            color = barColor.copy(alpha = 0.4f + idx * 0.12f),
                                            topLeft = Offset(left, size.height - h),
                                            size = Size(bw, h),
                                            cornerRadius = CornerRadius(12f, 12f),
                                        )
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                    listOf("مستخدمين", "أغاني", "تشغيل×100", "دفع", "إعلانات").forEach {
                                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text("سجل الإجراءات الإدارية (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(auditLogs.take(8), key = { it.id }) { log ->
                        Text("• ${log.action} → ${log.target}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                "import" -> musicImportTabItems(
                    existingTracks = tracks,
                    importedPlaylists = importedPlaylists,
                    importLogs = importLogs,
                    onImportPreview = onImportPreview,
                    onRefreshPlaylist = onRefreshPlaylist,
                    onLogBlockedInspection = onLogBlockedInspection,
                )

                "tracks" -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { showAddTrack = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("إضافة أغنية مرخّصة")
                            }
                            OutlinedButton(onClick = { showBulkImport = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("استيراد JSON")
                            }
                        }
                    }
                    items(tracks, key = { it.id }) { t ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${t.artistName} • ${t.licenseStatus} • ${t.playCount} تشغيل", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("صاحب الحقوق: ${t.rightsHolder}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Switch(
                                    checked = t.published,
                                    enabled = t.published || (t.licenseStatus != "pending" && t.rightsHolder.isNotBlank()),
                                    onCheckedChange = { onSaveTrack(t.copy(published = it)) },
                                )
                                IconButton(onClick = { onDeleteTrack(t.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete track", tint = RoseAlert)
                                }
                            }
                        }
                    }
                }

                "users" -> {
                    items(users, key = { it.userId }) { u ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(u.email.ifBlank { u.userId }, style = MaterialTheme.typography.titleSmall)
                                        Text("الدور: ${u.role} • Premium: ${if (u.premiumActive) "نعم" else "لا"} • ${if (u.suspended) "معلّق" else "نشط"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = u.premiumActive, onClick = { onTogglePremium(u) }, label = { Text("Premium") })
                                    FilterChip(selected = u.suspended, onClick = { onToggleSuspend(u) }, label = { Text(if (u.suspended) "فك التعليق" else "تعليق") })
                                    FilterChip(selected = false, onClick = { onVerifyArtist(u.userId, true) }, label = { Text("توثيق فنان") })
                                    FilterChip(
                                        selected = u.role == "moderator",
                                        onClick = { onSetRole(u.userId, if (u.role == "moderator") "user" else "moderator") },
                                        label = { Text("مشرف") },
                                    )
                                }
                            }
                        }
                    }
                }

                "payments" -> {
                    if (payments.isEmpty()) {
                        item { Text("لا توجد طلبات دفع مسجّلة.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(payments, key = { it.id }) { o ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${o.orderNumber} — ${o.planType} (${o.amountEgp} ج.م)", style = MaterialTheme.typography.titleSmall)
                                Text("${o.userEmail} • ${o.paymentMethod.uppercase()} • مرجع: ${o.referenceNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("الحالة: ${o.status.uppercase()}", style = MaterialTheme.typography.labelMedium, color = if (o.status == "approved") EmeraldLive else if (o.status == "rejected") RoseAlert else GoldPremium)
                                if (o.status == "pending") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onReviewPayment(o, true, "تم التحقق وتفعيل الاشتراك") },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive),
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black)
                                            Spacer(Modifier.width(4.dp))
                                            Text("قبول وتفعيل", color = Color.Black)
                                        }
                                        OutlinedButton(onClick = { onReviewPayment(o, false, "لم يتم العثور على التحويل") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = RoseAlert)
                                            Spacer(Modifier.width(4.dp))
                                            Text("رفض", color = RoseAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "ads" -> {
                    item {
                        Button(onClick = { showAddAd = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("إنشاء حملة إعلانية جديدة")
                        }
                    }
                    items(ads, key = { it.id }) { ad ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ad.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${ad.advertiserName} • ${ad.adType} • ميزانية: ${ad.budgetEgp} ج.م", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("ظهور: ${ad.impressions} • ضغطات: ${ad.clicks}", style = MaterialTheme.typography.labelSmall, color = GoldPremium)
                                }
                                Switch(checked = ad.active, onCheckedChange = { onSaveAd(ad.copy(active = it)) })
                            }
                        }
                    }
                }

                "reports" -> {
                    if (reports.isEmpty()) {
                        item { Text("لا توجد بلاغات حاليًا. يتم الحفاظ على خصوصية محتوى الرسائل.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(reports, key = { it.id }) { r ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val typeLabel = if (r.targetType == "copyright") "بلاغ حقوق ملكية" else "بلاغ على ${r.targetType}"
                                Text("$typeLabel (${r.trackTitle.ifBlank { r.targetId }})", style = MaterialTheme.typography.titleSmall)
                                if (r.rightsOwnerName.isNotBlank()) {
                                    Text("صاحب الحقوق: ${r.rightsOwnerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (r.evidenceUrl.isNotBlank()) {
                                    Text("إثبات: ${r.evidenceUrl}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                                }
                                if (r.contactInfo.isNotBlank()) {
                                    Text("تواصل خاص: ${r.contactInfo}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(r.reason, style = MaterialTheme.typography.bodySmall)
                                Text("الحالة: ${r.status}", style = MaterialTheme.typography.labelSmall, color = if (r.status == "resolved") EmeraldLive else GoldPremium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onResolveReport(r.id, "resolved") }) { Text("تم الحل") }
                                    OutlinedButton(onClick = { onResolveReport(r.id, "dismissed") }) { Text("تجاهل") }
                                }
                            }
                        }
                    }
                }

                "settings" -> {
                    item {
                        var weekly by remember(appConfig) { mutableStateOf(appConfig.weeklyPriceEgp.toString()) }
                        var monthly by remember(appConfig) { mutableStateOf(appConfig.monthlyPriceEgp.toString()) }
                        var yearly by remember(appConfig) { mutableStateOf(appConfig.yearlyPriceEgp.toString()) }
                        var adInterval by remember(appConfig) { mutableStateOf(appConfig.adIntervalSongs.toString()) }
                        var instapay by remember(appConfig) { mutableStateOf(appConfig.instapayHandle) }
                        var banner by remember(appConfig) { mutableStateOf(appConfig.announcementBanner) }
                        var maintenance by remember(appConfig) { mutableStateOf(appConfig.maintenanceMode) }

                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("إعدادات التطبيق والاشتراكات", style = MaterialTheme.typography.titleMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("وضع الصيانة")
                                    Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                                }
                                OutlinedTextField(value = banner, onValueChange = { banner = it }, label = { Text("بانر الإعلان العلوي") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = instapay, onValueChange = { instapay = it }, label = { Text("بيانات استقبال InstaPay اليدوي") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = weekly, onValueChange = { weekly = it }, label = { Text("أسبوعي") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("شهري") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = yearly, onValueChange = { yearly = it }, label = { Text("سنوي") }, modifier = Modifier.weight(1f))
                                }
                                OutlinedTextField(value = adInterval, onValueChange = { adInterval = it }, label = { Text("الفاصل بين الإعلانات (عدد الأغاني)") }, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        onSaveConfig(
                                            appConfig.copy(
                                                maintenanceMode = maintenance,
                                                announcementBanner = banner,
                                                instapayHandle = instapay,
                                                weeklyPriceEgp = weekly.toLongOrNull() ?: 29L,
                                                monthlyPriceEgp = monthly.toLongOrNull() ?: 79L,
                                                yearlyPriceEgp = yearly.toLongOrNull() ?: 699L,
                                                adIntervalSongs = adInterval.toLongOrNull() ?: 3L,
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("حفظ الإعدادات") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTrack) {
        var title by remember { mutableStateOf("") }
        var artist by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("Egypt") }
        var audioUrl by remember { mutableStateOf("https://") }
        var rights by remember { mutableStateOf("") }
        var mediaType by remember { mutableStateOf("song") }
        var licenseStatus by remember { mutableStateOf("licensed") }
        var publishNow by remember { mutableStateOf(false) }
        var licenseConfirmed by remember { mutableStateOf(false) }
        var allowDownload by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddTrack = false },
            title = { Text("إضافة مقطع مرخّص") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الأغنية / المقطع") }, singleLine = true)
                    OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("اسم الفنان") }, singleLine = true)
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("الدولة (Egypt / Arabic / Global)") }, singleLine = true)
                    OutlinedTextField(value = audioUrl, onValueChange = { audioUrl = it }, label = { Text("رابط HTTPS أو local://synth/") }, singleLine = true)
                    OutlinedTextField(value = rights, onValueChange = { rights = it }, label = { Text("صاحب الحقوق / الترخيص *") }, singleLine = true)
                    Text("حالة الترخيص:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("licensed", "creative_commons", "public_domain", "demo_synth", "pending")) { st ->
                            FilterChip(selected = licenseStatus == st, onClick = {
                                licenseStatus = st
                                if (st == "pending") publishNow = false
                            }, label = { Text(st) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("song", "podcast", "book").forEach { m ->
                            FilterChip(selected = mediaType == m, onClick = { mediaType = m }, label = { Text(m) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("السماح بالتنزيل")
                        Switch(checked = allowDownload, onCheckedChange = { allowDownload = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(checked = licenseConfirmed, onCheckedChange = { licenseConfirmed = it })
                        Text("أؤكد امتلاك الترخيص اللازم قبل النشر", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("نشر الآن للجمهور", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = publishNow,
                            enabled = licenseStatus != "pending" && licenseConfirmed,
                            onCheckedChange = { publishNow = it },
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && artist.isNotBlank() && rights.isNotBlank(),
                    onClick = {
                        val safePublish = publishNow && licenseStatus != "pending" && licenseConfirmed
                        onSaveTrack(
                            Track(
                                title = title,
                                artistName = artist,
                                country = country,
                                mediaType = mediaType,
                                audioUrl = audioUrl.ifBlank { "local://synth/${title.lowercase().replace(" ", "_")}" },
                                rightsHolder = rights,
                                licenseStatus = licenseStatus,
                                downloadAllowed = allowDownload,
                                published = safePublish,
                            )
                        )
                        showAddTrack = false
                    },
                ) { Text(if (publishNow) "حفظ ونشر" else "حفظ كمسودة") }
            },
            dismissButton = { TextButton(onClick = { showAddTrack = false }) { Text("إلغاء") } },
        )
    }

    if (showBulkImport) {
        var json by remember {
            mutableStateOf(
                """[{"title":"Track Name","artistName":"Artist","country":"Egypt","audioUrl":"local://synth/demo1","rightsHolder":"Owner","licenseStatus":"licensed","downloadAllowed":true}]"""
            )
        }
        AlertDialog(
            onDismissRequest = { showBulkImport = false },
            title = { Text("استيراد مكتبة مرخّصة (JSON)") },
            text = {
                OutlinedTextField(value = json, onValueChange = { json = it }, label = { Text("مصفوفة JSON للمصادر المرخّصة") }, minLines = 5)
            },
            confirmButton = {
                Button(onClick = { onBulkImportJson(json); showBulkImport = false }) { Text("استيراد") }
            },
            dismissButton = { TextButton(onClick = { showBulkImport = false }) { Text("إلغاء") } },
        )
    }

    if (showAddAd) {
        var title by remember { mutableStateOf("") }
        var advertiser by remember { mutableStateOf("") }
        var adType by remember { mutableStateOf("image") }
        var budget by remember { mutableStateOf("1000") }
        AlertDialog(
            onDismissRequest = { showAddAd = false },
            title = { Text("حملة إعلانية جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("نص الإعلان") })
                    OutlinedTextField(value = advertiser, onValueChange = { advertiser = it }, label = { Text("اسم المعلن") })
                    OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("الميزانية (ج.م)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("audio", "image", "video").forEach { t ->
                            FilterChip(selected = adType == t, onClick = { adType = t }, label = { Text(t) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && advertiser.isNotBlank()) {
                        onSaveAd(AdCampaign(title = title, advertiserName = advertiser, adType = adType, budgetEgp = budget.toLongOrNull() ?: 0L, active = true))
                        showAddAd = false
                    }
                }) { Text("نشر الحملة") }
            },
            dismissButton = { TextButton(onClick = { showAddAd = false }) { Text("إلغاء") } },
        )
    }

    if (showBroadcast) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBroadcast = false },
            title = { Text("إرسال إشعار جماعي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("الرسالة") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        onSendBroadcast(title, body)
                        showBroadcast = false
                    }
                }) { Text("إرسال للجميع") }
            },
            dismissButton = { TextButton(onClick = { showBroadcast = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
