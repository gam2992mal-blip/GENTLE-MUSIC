package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalGentleStrings
import com.example.core.tr
import com.example.data.repository.AuthRepository
import com.example.ui.components.GentleLogoMark
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalViolet
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    onAuthenticated: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenLegal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalGentleStrings.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showEmailInfo by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_banner) else null
        AsyncImage(
            model = R.drawable.img_hero_banner,
            contentDescription = null,
            placeholder = preview,
            error = painterResource(R.drawable.img_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.25f),
                            ObsidianBlack.copy(alpha = 0.88f),
                            ObsidianBlack,
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.testTag("auth_language_toggle"),
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "EN" else "العربية", color = Color.White)
                }
            }

            Spacer(Modifier.height(54.dp))
            GentleLogoMark(size = 86.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "GENTLE MUSIC",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = tr(
                    "موسيقى مرخّصة، شات لحظي، غرف استماع جماعية، وتجربة صوتية فاخرة",
                    "Licensed music, real-time chat, group Jam rooms & refined audio"
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp),
            )

            Spacer(Modifier.height(40.dp))

            val cancelledMsg = tr("تم إلغاء تسجيل الدخول — اضغط للمحاولة مرة أخرى", "Sign-in cancelled — tap to retry")
            val failedMsg = tr("تعذر تسجيل الدخول", "Sign-in failed")

            Button(
                onClick = {
                    isLoading = true
                    errorMsg = null
                    scope.launch {
                        val res = authRepository.signInWithGoogleInteractive(context)
                        isLoading = false
                        res.onSuccess { onAuthenticated() }
                            .onFailure { err ->
                                errorMsg = if (err.javaClass.simpleName.contains("Cancellation")) {
                                    cancelledMsg
                                } else {
                                    err.localizedMessage ?: failedMsg
                                }
                            }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("google_sign_in_button"),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.signInGoogle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onContinueAsGuest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("guest_browse_button"),
                shape = RoundedCornerShape(28.dp),
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.browseGuest)
            }

            Spacer(Modifier.height(12.dp))

            TextButton(onClick = { showEmailInfo = !showEmailInfo }) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    tr(
                        "تسجيل الدخول بالبريد الإلكتروني / استعادة كلمة المرور",
                        "Email Sign-In / Password Reset info"
                    )
                )
            }

            if (showEmailInfo) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Text(
                        text = tr(
                            "في هذا الإصدار السحابي تم تفعيل تسجيل الدخول عبر Google تلقائيًا عبر Credential Manager. لتفعيل التسجيل بالبريد الإلكتروني وكلمة المرور واستعادتها، فعّل مزوّد Email/Password من Firebase Console ثم اربط الشاشة.",
                            "This build provisions Google Sign-In via Credential Manager. To enable Email/Password auth and reset emails, enable the Email/Password provider in Firebase Console."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = tr(
                    "بالمتابعة أنت توافق على بث المحتوى المرخّص فقط واحترام حقوق الملكية الفكرية.",
                    "By continuing, you agree to stream licensed content only and respect copyright."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
            )
            if (onOpenLegal != null) {
                TextButton(
                    onClick = onOpenLegal,
                    modifier = Modifier.testTag("auth_open_legal_button"),
                ) {
                    Text(
                        text = tr("سياسة الخصوصية • شروط الاستخدام • حقوق النشر", "Privacy • Terms • Copyright"),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Text(
                text = "© 2026 GENTLE MUSIC. جميع الحقوق محفوظة.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
