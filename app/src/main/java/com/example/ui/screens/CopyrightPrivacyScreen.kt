package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.tr
import com.example.data.model.AppConfig
import com.example.data.model.ModerationReport
import com.example.ui.components.GentleLogoMark
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert

private const val COPYRIGHT_NOTICE_AR =
    "© 2026 GENTLE MUSIC. جميع الحقوق محفوظة.\n\n" +
        "تصميم التطبيق وهويته البصرية والمحتوى الأصلي الخاص به مملوكة لأصحاب المشروع. لا يجوز نسخها أو إعادة نشرها دون إذن مسبق.\n\n" +
        "جميع الأغاني والصور والعلامات التجارية التابعة لأطراف أخرى مملوكة لأصحاب حقوقها، وتُستخدم وفق التراخيص الممنوحة."

@Composable
fun CopyrightPrivacyScreen(
    appConfig: AppConfig,
    isSignedIn: Boolean,
    myReports: List<ModerationReport>,
    initialTab: String = "about", // about | privacy | terms | report | permissions
    prefillTrackId: String = "",
    prefillTrackTitle: String = "",
    onBack: () -> Unit,
    onRequestSignIn: () -> Unit,
    onSubmitCopyrightReport: (
        trackIdOrRef: String,
        trackTitle: String,
        rightsOwnerName: String,
        reason: String,
        evidenceUrl: String,
        contactInfo: String,
        goodFaithConfirmed: Boolean,
        onDone: (Result<String>) -> Unit,
    ) -> Unit,
) {
    BackHandler(onBack = onBack)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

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
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("copyright_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("رجوع", "Back"))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("حقوق الملكية والخصوصية", "Copyright & Privacy"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("السياسات القانونية • حول التطبيق • الإبلاغ عن انتهاك", "Legal policies • About • Copyright claims"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 12.dp),
            )
        }

        // Section tabs
        val tabs = listOf(
            "about" to tr("حول التطبيق", "About"),
            "privacy" to tr("سياسة الخصوصية", "Privacy Policy"),
            "terms" to tr("شروط الاستخدام", "Terms"),
            "report" to tr("بلاغ حقوق ملكية", "Report Violation"),
            "permissions" to tr("مراجعة الصلاحيات", "Permissions"),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tabs) { (key, label) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("legal_tab_$key"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                "about" -> {
                    item { AboutHeaderCard(versionName = BuildConfig.VERSION_NAME.ifBlank { appConfig.appVersion }) }
                    item { CopyrightNoticeCard() }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Security,
                            title = tr("التزاماتنا الأساسية في الأمان والملكية", "Core Security & Licensing Commitments"),
                            body = tr(
                                "• لا يتم نشر أي أغنية إلا بعد التحقق من وجود ترخيص معتمد واسم صاحب الحقوق.\n" +
                                    "• يتم فصل الملفات العامة عن البيانات الخاصة، ولا تُعرض كلمات المرور أو البريد الإلكتروني للآخرين.\n" +
                                    "• لوحة الإدارة وبياناتها مقصورة على الحسابات المصرّح لها فقط عبر قواعد أمان الخادم.\n" +
                                    "• لا يحتوي ملف APK على أي مفاتيح سرية أو بيانات اعتماد إدارية.\n" +
                                    "• لا يجمع التطبيق أي بيانات شخصية غير ضرورية.",
                                "• Tracks cannot be published without a verified license status and rights holder.\n" +
                                    "• Public profiles are separated from private accounts; passwords and emails are never public.\n" +
                                    "• Admin dashboard access is strictly enforced server-side for authorized accounts only.\n" +
                                    "• No secret keys or admin credentials are embedded in the APK.\n" +
                                    "• Only minimal data required for app functionality is collected."
                            ),
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { activeTab = "privacy" },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(tr("سياسة الخصوصية", "Privacy"))
                            }
                            Button(
                                onClick = { activeTab = "report" },
                                modifier = Modifier.weight(1f).testTag("open_copyright_report_button"),
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("إبلاغ عن انتهاك", "Report"))
                            }
                        }
                    }
                }

                "privacy" -> {
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.PrivacyTip,
                            title = tr("سياسة الخصوصية — GENTLE MUSIC", "Privacy Policy — GENTLE MUSIC"),
                            body = appConfig.privacyPolicyAr,
                        )
                    }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Lock,
                            title = tr("1. جمع الحد الأدنى من البيانات فقط", "1. Data Minimization"),
                            body = "نجمع فقط البيانات الضرورية لتشغيل حسابك والميزات التي تختار استخدامها:\n" +
                                "• بيانات تسجيل الدخول عبر Google (الاسم الظاهر، المعرّف الفريد، البريد الإلكتروني في سجلك الخاص فقط).\n" +
                                "• تفضيلات الاستماع والتصميم (اللغة، الوضع الليلي، جودة الصوت، المفضلة، سجل الاستماع الخاص بك).\n" +
                                "• لا نطلب أو نجمع موقعك الجغرافي أو جهات الاتصال أو سجل المكالمات أو ملفات جهازك.",
                        )
                    }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.VerifiedUser,
                            title = tr("2. حماية الملفات العامة والمحادثات", "2. Public Profiles & Private Chats"),
                            body = "• لا تُعرض كلمات المرور أو البريد الإلكتروني أو بيانات الدفع داخل الملفات العامة مطلقًا.\n" +
                                "• المحادثات الخاصة متاحة فقط لأطراف المحادثة المشاركين فيها، ولا تُتاح للمستخدمين الآخرين أو للعرض العام.\n" +
                                "• يمكنك التحكم في من يستطيع مراسلتك وإخفاء حالة الاتصال ونشاط الاستماع من إعدادات الملف الشخصي.",
                        )
                    }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Info,
                            title = tr("3. أمان لوحة الإدارة والتحكم في بياناتك", "3. Admin Isolation & User Rights"),
                            body = "• الوصول إلى لوحة تحكم الأدمن وبيانات الإدارة مقصور على الأشخاص المصرّح لهم فقط عبر قواعد أمان Cloud Firestore.\n" +
                                "• لا يتم تضمين مفاتيح سرية أو بيانات إدارة داخل ملف APK.\n" +
                                "• لك كامل الحق في تعديل بيانات ملفك الشخصي أو حذف حسابك وبياناتك نهائيًا في أي وقت من شاشة الحساب.",
                        )
                    }
                }

                "terms" -> {
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Gavel,
                            title = tr("شروط الاستخدام — GENTLE MUSIC", "Terms of Use — GENTLE MUSIC"),
                            body = appConfig.termsAr,
                        )
                    }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Copyright,
                            title = tr("1. التراخيص وحقوق النشر", "1. Licensing & Copyright"),
                            body = "• لا يجوز نشر أي أغنية أو بودكاست أو كتاب صوتي داخل التطبيق إلا بعد توثيق صاحب الحقوق والحصول على الترخيص اللازم (licensed / creative_commons / public_domain / demo_synth).\n" +
                                "• ترفض قواعد قاعدة البيانات تلقائيًا نشر أي مقطع بحالة ترخيص معلّقة (pending) أو بروابط بث غير آمنة.\n" +
                                "• تُستخدم المقاطع والأغلفة والعلامات التجارية لأصحابها وفق التراخيص الممنوحة فقط.",
                        )
                    }
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Description,
                            title = tr("2. السلوك المقبول وإزالة المحتوى المخالف", "2. Acceptable Use & Takedowns"),
                            body = "• يُحظر نسخ أو استخراج أو إعادة توزيع التصميم الأصلي للتطبيق أو محتواه المرخّص دون إذن كتابي مسبق.\n" +
                                "• يُحظر استخدام الشات أو المنشورات للإساءة أو انتحال الشخصية أو مشاركة روابط مخالفة لحقوق الملكية.\n" +
                                "• تحتفظ الإدارة بحق إخفاء أو إزالة أي محتوى يُثبت انتهاكه لحقوق الملكية الفكرية فور مراجعة البلاغ.",
                        )
                    }
                    item { CopyrightNoticeCard() }
                }

                "report" -> {
                    item {
                        CopyrightReportSection(
                            isSignedIn = isSignedIn,
                            prefillTrackId = prefillTrackId,
                            prefillTrackTitle = prefillTrackTitle,
                            onRequestSignIn = onRequestSignIn,
                            onSubmitCopyrightReport = onSubmitCopyrightReport,
                        )
                    }
                    if (isSignedIn) {
                        item {
                            Text(
                                text = tr("بلاغاتك السابقة (${myReports.size})", "Your Submitted Reports (${myReports.size})"),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        if (myReports.isEmpty()) {
                            item {
                                Text(
                                    text = tr("لم ترسل أي بلاغات بعد.", "No reports submitted yet."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(myReports, key = { it.id }) { report ->
                                val statusColor = when (report.status) {
                                    "resolved" -> EmeraldLive
                                    "dismissed" -> RoseAlert
                                    else -> GoldPremium
                                }
                                val statusLabel = when (report.status) {
                                    "resolved" -> tr("تمت المعالجة", "Resolved")
                                    "dismissed" -> tr("مرفوض", "Dismissed")
                                    else -> tr("قيد المراجعة", "Open")
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = report.trackTitle.ifBlank { "${report.targetType}: ${report.targetId}" },
                                                style = MaterialTheme.typography.titleSmall,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = statusColor.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        if (report.rightsOwnerName.isNotBlank()) {
                                            Text(
                                                text = tr("صاحب الحقوق: ${report.rightsOwnerName}", "Rights owner: ${report.rightsOwnerName}"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = report.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "permissions" -> {
                    item {
                        PolicyCard(
                            icon = Icons.Rounded.Security,
                            title = tr("مراجعة الخصوصية والصلاحيات قبل النشر", "Pre-Publish Privacy & Permissions Review"),
                            body = tr(
                                "يعتمد التطبيق مبدأ الحد الأدنى من الصلاحيات (Least Privilege). لا يطلب التطبيق أي صلاحيات خطرة للوصول إلى الصور أو الملفات أو الموقع أو الكاميرا أو الميكروفون أو جهات الاتصال.",
                                "This app follows strict least-privilege permissions. No dangerous storage, location, camera, microphone, or contacts permissions are requested."
                            ),
                        )
                    }
                    item {
                        PermissionAuditListCard()
                    }
                    item {
                        SafeguardChecklistCard()
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutHeaderCard(versionName: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(24.dp)),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surfaceContainer,
                        )
                    )
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GentleLogoMark(size = 76.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "GENTLE MUSIC — جنتل ميوزك",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            ) {
                Text(
                    text = tr("الإصدار $versionName", "Version $versionName"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr(
                    "منصة موسيقى وتواصل اجتماعي تلتزم بالبث المرخّص وحماية خصوصية المستخدمين.",
                    "A licensed music streaming & social platform built with privacy by design."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CopyrightNoticeCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Copyright, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = tr("إشعار حقوق النشر والملكية الفكرية", "Copyright & IP Notice"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            Text(
                text = COPYRIGHT_NOTICE_AR,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PolicyCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CopyrightReportSection(
    isSignedIn: Boolean,
    prefillTrackId: String,
    prefillTrackTitle: String,
    onRequestSignIn: () -> Unit,
    onSubmitCopyrightReport: (
        trackIdOrRef: String,
        trackTitle: String,
        rightsOwnerName: String,
        reason: String,
        evidenceUrl: String,
        contactInfo: String,
        goodFaithConfirmed: Boolean,
        onDone: (Result<String>) -> Unit,
    ) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = RoseAlert)
                Text(
                    text = tr("الإبلاغ عن انتهاك حقوق الملكية", "Report Copyright Infringement"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = tr(
                    "إذا كنت صاحب حقوق أو ممثلًا قانونيًا ووجدت محتوى منشورًا دون ترخيص، أرسل بلاغًا ليراجعه فريق الإدارة ويُعلّق المحتوى فور التحقق. بيانات التواصل الخاصة بك لا تظهر للمستخدمين الآخرين.",
                    "If you own the rights to content published without permission, submit a claim for immediate admin review. Contact info stays private to you and admins."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isSignedIn) {
                Button(
                    onClick = onRequestSignIn,
                    modifier = Modifier.fillMaxWidth().testTag("copyright_signin_prompt"),
                ) {
                    Text(tr("سجّل الدخول لإرسال البلاغ ومتابعة حالته", "Sign in to submit & track report"))
                }
                return@Column
            }

            var trackRef by remember(prefillTrackId) { mutableStateOf(prefillTrackId) }
            var trackTitle by remember(prefillTrackTitle) { mutableStateOf(prefillTrackTitle) }
            var rightsOwner by remember { mutableStateOf("") }
            var evidenceUrl by remember { mutableStateOf("") }
            var contactInfo by remember { mutableStateOf("") }
            var reason by remember { mutableStateOf("") }
            var goodFaith by remember { mutableStateOf(false) }
            var submitting by remember { mutableStateOf(false) }
            var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

            OutlinedTextField(
                value = trackTitle,
                onValueChange = { trackTitle = it },
                label = { Text(tr("اسم الأغنية / المحتوى *", "Track / content title *")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("copyright_track_title_input"),
            )
            OutlinedTextField(
                value = trackRef,
                onValueChange = { trackRef = it },
                label = { Text(tr("معرّف المقطع (اختياري)", "Track ID / reference (optional)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = rightsOwner,
                onValueChange = { rightsOwner = it },
                label = { Text(tr("اسم صاحب الحقوق / الشركة *", "Rights holder name *")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("copyright_owner_input"),
            )
            OutlinedTextField(
                value = evidenceUrl,
                onValueChange = { evidenceUrl = it },
                label = { Text(tr("رابط إثبات الملكية (HTTPS، اختياري)", "Proof URL (https://, optional)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = contactInfo,
                onValueChange = { contactInfo = it },
                label = { Text(tr("وسيلة التواصل (سرية للإدارة فقط، اختياري)", "Private contact email/phone (optional)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(tr("تفاصيل الانتهاك *", "Infringement details *")) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("copyright_reason_input"),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = goodFaith,
                    onCheckedChange = { goodFaith = it },
                    modifier = Modifier.testTag("copyright_good_faith_checkbox"),
                )
                Text(
                    text = tr(
                        "أؤكد بحسن نية أن المعلومات صحيحة وأنني صاحب الحقوق أو مفوّض بالإنابة عنه.",
                        "I confirm in good faith that this claim is accurate and I am authorized to submit it."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (feedback != null) {
                val (ok, msg) = feedback!!
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (ok) EmeraldLive else RoseAlert).copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) EmeraldLive else RoseAlert,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            val successPrefix = tr("تم استلام بلاغ حقوق الملكية بنجاح (رقم: ", "Copyright report received (ID: ")
            val successSuffix = tr("). ستقوم الإدارة بمراجعته قريبًا.", "). Our team will review it promptly.")
            val failedFallback = tr("تعذر إرسال البلاغ", "Failed to submit report")

            Button(
                onClick = {
                    submitting = true
                    feedback = null
                    onSubmitCopyrightReport(
                        trackRef,
                        trackTitle,
                        rightsOwner,
                        reason,
                        evidenceUrl,
                        contactInfo,
                        goodFaith,
                    ) { result ->
                        submitting = false
                        result.onSuccess { id ->
                            feedback = true to "$successPrefix$id$successSuffix"
                            trackTitle = ""
                            trackRef = ""
                            rightsOwner = ""
                            evidenceUrl = ""
                            contactInfo = ""
                            reason = ""
                            goodFaith = false
                        }.onFailure { err ->
                            feedback = false to (err.localizedMessage ?: failedFallback)
                        }
                    }
                },
                enabled = !submitting && trackTitle.isNotBlank() && rightsOwner.isNotBlank() && reason.trim().length >= 10 && goodFaith,
                modifier = Modifier.fillMaxWidth().testTag("copyright_submit_button"),
            ) {
                Text(if (submitting) tr("جاري الإرسال...", "Submitting...") else tr("إرسال بلاغ حقوق الملكية", "Submit Copyright Report"))
            }
        }
    }
}

@Composable
private fun PermissionAuditListCard() {
    val permissions = listOf(
        "INTERNET" to tr("تشغيل البث المرخّص ومزامنة الحساب والشات.", "Stream licensed audio and sync account/chat."),
        "ACCESS_NETWORK_STATE" to tr("عرض تنبيه حالة عدم الاتصال تلقائيًا.", "Detect offline mode status."),
        "WAKE_LOCK" to tr("استمرار تشغيل الصوت بسلاسة أثناء قفل الشاشة.", "Keep audio playing smoothly while screen is off."),
        "FOREGROUND_SERVICE_MEDIA_PLAYBACK" to tr("تشغيل Media3 في الخلفية وإظهار عناصر التحكم.", "Background Media3 playback controls."),
        "POST_NOTIFICATIONS" to tr("إشعارات اختيارية للمشغّل والتنبيهات المهمة.", "Optional media & account notifications."),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("الصلاحيات المصرّح بها داخل التطبيق", "Declared App Permissions"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            permissions.forEach { (perm, purpose) ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                    Column {
                        Text(perm, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Text(
                text = tr(
                    "صلاحيات غير مطلوبة نهائيًا: لا يطلب التطبيق أذونات قراءة التخزين أو الصور (يُستخدم Android Photo Picker بدون إذن)، ولا الموقع الجغرافي، ولا الكاميرا، ولا الميكروفون، ولا جهات الاتصال.",
                    "Not requested: No broad storage/media permissions (zero-permission Photo Picker is used), no location, no camera, no microphone, and no contacts."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldLive,
            )
        }
    }
}

@Composable
private fun SafeguardChecklistCard() {
    val checks = listOf(
        tr("بيانات الحساب الخاصة معزولة عن الملفات العامة.", "Private account fields isolated from public profiles."),
        tr("لا توجد كلمات مرور أو بريد إلكتروني في الملفات العامة.", "No passwords or emails exposed publicly."),
        tr("لوحة الأدمن مقصورة على الحسابات المصرّح لها على الخادم.", "Admin dashboard restricted server-side."),
        tr("لا توجد مفاتيح سرية أو بيانات إدارة مدمجة في APK.", "No secret keys or admin credentials in APK."),
        tr("لا تُنشر أي أغنية إلا بعد تحديد الترخيص وصاحب الحقوق.", "No track publishes without a valid license."),
        tr("المحادثات الخاصة غير متاحة لغير أعضائها.", "Private chats strictly isolated to members."),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("ملخص فحص الخصوصية والأمان", "Privacy & Security Safeguards"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            checks.forEach { text ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).background(EmeraldLive, RoundedCornerShape(4.dp)))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
