package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PaymentOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val orderNumber: String = "",
    val planType: String = "monthly", // weekly | monthly | yearly
    val amountEgp: Long = 79L,
    val paymentMethod: String = "instapay", // cash | instapay
    val referenceNumber: String = "",
    val note: String = "",
    val status: String = "pending", // pending | approved | rejected
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdCampaign(
    @DocumentId val id: String = "",
    val title: String = "",
    val advertiserName: String = "",
    val adType: String = "image", // audio | image | video
    val mediaUrl: String = "",
    val targetUrl: String = "",
    val budgetEgp: Long = 500L,
    val startDate: String = "2026-12-01",
    val endDate: String = "2027-01-31",
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "message", // user | message | group | post | track | copyright
    val targetId: String = "",
    val reason: String = "",
    val trackTitle: String = "",
    val rightsOwnerName: String = "",
    val evidenceUrl: String = "",
    val contactInfo: String = "",
    val goodFaithConfirmed: Boolean = false,
    val status: String = "open", // open | resolved | dismissed
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "settings",
    val maintenanceMode: Boolean = false,
    val adIntervalSongs: Long = 3L,
    val weeklyPriceEgp: Long = 29L,
    val monthlyPriceEgp: Long = 79L,
    val yearlyPriceEgp: Long = 699L,
    val instapayHandle: String = "gentlemusic@instapay (يُعدّل من لوحة الأدمن)",
    val cashInstructions: String = "تواصل مع الإدارة لتأكيد الدفع النقدي واستلام رقم العملية.",
    val announcementBanner: String = "أهلاً بك في GENTLE MUSIC — استمع للمحتوى المرخّص بجودة عالية.",
    val primaryColorHex: String = "#A855F7",
    val privacyPolicyAr: String = "يلتزم تطبيق GENTLE MUSIC بحماية خصوصيتك وجمع الحد الأدنى فقط من البيانات اللازمة لتشغيل الحساب والميزات المختارة. لا نعرض كلمات المرور أو البريد الإلكتروني في الملفات العامة، ولا نتيح بياناتك أو محادثاتك الخاصة للمستخدمين الآخرين دون موافقتك، ولا نبيع بياناتك لأي طرف ثالث. يمكنك تعديل إعدادات الظهور أو حذف حسابك نهائيًا في أي وقت.",
    val termsAr: String = "يقتصر النشر والبث في GENTLE MUSIC على المحتوى المملوك أو المرخّص قانونيًا فقط. يُمنع نشر أو مشاركة أو إعادة توزيع أي أغنية أو مادة محمية دون ترخيص مسبق من صاحب الحقوق. تُراجع بلاغات انتهاك حقوق الملكية بسرعة ويتم تعليق المحتوى المخالف فور التحقق.",
    val appVersion: String = "1.0",
    val homeSectionOrder: List<String> = listOf(
        "continue", "latest", "egypt", "arabic_global", "trending",
        "most_played", "albums", "artists", "recommended", "daily"
    ),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val action: String = "",
    val target: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ImportLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val sourceUrl: String = "",
    val sourcePlatform: String = "",
    val contentType: String = "track", // track | album | playlist | artist
    val title: String = "",
    val addedCount: Long = 0L,
    val skippedDuplicates: Long = 0L,
    val status: String = "success", // success | partial | blocked | failed
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

