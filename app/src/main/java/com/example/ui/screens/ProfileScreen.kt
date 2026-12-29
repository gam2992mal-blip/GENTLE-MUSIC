package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.tr
import com.example.data.model.AppConfig
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.example.ui.components.BadgeChip
import com.example.ui.components.ShareQrSheet
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert

@Composable
fun ProfileScreen(
    account: UserAccount?,
    profile: PublicProfile?,
    appConfig: AppConfig,
    isArabic: Boolean,
    darkMode: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveProfile: (String, String, String, String, String, String, Boolean, Boolean) -> Unit,
    onOpenPremium: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenLegal: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    isAdmin: Boolean = account?.isAdminRole == true,
) {
    var showEdit by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pickedAvatarUri by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri.toString()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val avatarModel = pickedAvatarUri ?: profile?.avatarUrl?.takeIf { it.isNotBlank() }
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarModel != null) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = "Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                (profile?.displayName ?: "G").take(1).uppercase(),
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(profile?.displayName ?: "Guest Listener", style = MaterialTheme.typography.headlineMedium)
                        BadgeChip(verified = profile?.verified == true, premium = account?.premiumActive == true)
                    }
                    Text("@${profile?.username ?: "guest"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    if (!profile?.bio.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(profile?.bio ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (profile != null) {
                            OutlinedButton(onClick = { showEdit = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("تعديل", "Edit"))
                            }
                            OutlinedButton(onClick = { showShare = true }) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("مشاركة", "Share"))
                            }
                        }
                    }
                }
            }
        }

        // Premium & Admin Shortcuts
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GoldPremium.copy(alpha = 0.16f),
                onClick = onOpenPremium,
                modifier = Modifier.fillMaxWidth().testTag("profile_premium_card"),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = GoldPremium, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("GENTLE PREMIUM", style = MaterialTheme.typography.titleMedium, color = GoldPremium)
                        Text(
                            if (account?.premiumActive == true) tr("اشتراكك مفعّل (${account.premiumPlan})", "Active (${account.premiumPlan})")
                            else tr("بدون إعلانات • أعلى جودة • تنزيل مرخّص", "Ad-free • Highest quality • Licensed offline"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    onClick = onOpenAdmin,
                    modifier = Modifier.fillMaxWidth().testTag("profile_admin_card"),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("لوحة تحكم الأدمن", "Admin Dashboard"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("إحصائيات • الأغاني • المدفوعات • الإعلانات • الإعدادات", "Analytics • Tracks • Payments • Ads • Settings"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Settings
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(tr("اللغة: العربية / English", "Language: AR / EN"), style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(onClick = onToggleLanguage) { Text(if (isArabic) "Switch to EN" else "التحويل للعربية") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("الوضع الليلي", "Dark Mode"), style = MaterialTheme.typography.titleSmall)
                        Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
                    }
                }
            }
        }

        // Copyright & Privacy Hub
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = { onOpenLegal("about") },
                modifier = Modifier.fillMaxWidth().testTag("profile_legal_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Copyright, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(tr("حقوق الملكية والخصوصية", "Copyright & Privacy"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                tr("حول التطبيق • سياسة الخصوصية • شروط الاستخدام • مراجعة الصلاحيات", "About • Privacy • Terms • Permissions"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onOpenLegal("privacy") },
                            modifier = Modifier.weight(1f).testTag("profile_privacy_button"),
                        ) {
                            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("الخصوصية", "Privacy"))
                        }
                        OutlinedButton(
                            onClick = { onOpenLegal("report") },
                            modifier = Modifier.weight(1f).testTag("profile_report_copyright_button"),
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = RoseAlert)
                            Spacer(Modifier.width(4.dp))
                            Text(tr("بلاغ انتهاك", "Report"))
                        }
                    }
                    Text(
                        text = "© 2026 GENTLE MUSIC. جميع الحقوق محفوظة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Sign out & Delete
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f).testTag("sign_out_button")) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تسجيل الخروج", "Sign Out"))
                }
                if (account != null) {
                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseAlert),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(tr("حذف الحساب", "Delete"), color = Color.White)
                    }
                }
            }
        }
    }

    if (showEdit && profile != null) {
        var name by remember { mutableStateOf(profile.displayName) }
        var username by remember { mutableStateOf(profile.username) }
        var bio by remember { mutableStateOf(profile.bio) }
        var accountType by remember { mutableStateOf(profile.accountType) }
        var allowMsg by remember { mutableStateOf(profile.allowMessagesFrom) }
        var showOnline by remember { mutableStateOf(profile.showOnlineStatus) }
        var showAct by remember { mutableStateOf(profile.showActivity) }

        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text(tr("تعديل الملف الشخصي", "Edit Profile")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(tr("اختيار صورة من الجهاز (Photo Picker)", "Choose avatar photo")) }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("الاسم", "Display Name")) }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text(tr("اسم المستخدم", "Username")) }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text(tr("نبذة تعريفية", "Bio")) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accountType == "user", onClick = { accountType = "user" }, label = { Text(tr("مستمع", "User")) })
                        FilterChip(selected = accountType == "artist", onClick = { accountType = "artist" }, label = { Text(tr("فنان", "Artist")) })
                    }
                    Text(tr("من يستطيع مراسلتي:", "Who can message me:"), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("everyone", "friends", "nobody").forEach { mode ->
                            FilterChip(selected = allowMsg == mode, onClick = { allowMsg = mode }, label = { Text(mode) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("إظهار حالة الاتصال", "Show online status"), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = showOnline, onCheckedChange = { showOnline = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("مشاركة نشاط الاستماع مع الأصدقاء", "Share listening activity"), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = showAct, onCheckedChange = { showAct = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveProfile(name, username, bio, profile.avatarUrl, accountType, allowMsg, showOnline, showAct)
                    showEdit = false
                }) { Text(tr("حفظ", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }

    if (showShare && profile != null) {
        ShareQrSheet(
            title = "${profile.displayName} (@${profile.username})",
            shareLink = "https://gentlemusic.app/u/${profile.username}",
            onDismiss = { showShare = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(tr("تأكيد حذف الحساب", "Delete Account?")) },
            text = { Text(tr("سيتم حذف ملفك الشخصي وبيانات الحساب نهائيًا.", "Your account and profile data will be permanently deleted.")) },
            confirmButton = {
                Button(onClick = { showDeleteConfirm = false; onDeleteAccount() }, colors = ButtonDefaults.buttonColors(containerColor = RoseAlert)) {
                    Text(tr("حذف نهائي", "Delete"), color = Color.White)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}
