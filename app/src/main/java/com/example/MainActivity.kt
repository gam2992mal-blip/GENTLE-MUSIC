package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ArabicStrings
import com.example.core.EnglishStrings
import com.example.core.GentlePreferences
import com.example.core.GentleSettings
import com.example.core.LocalGentleStrings
import com.example.core.NetworkMonitor
import com.example.data.model.AppConfig
import com.example.data.model.Conversation
import com.example.data.model.Track
import com.example.data.repository.AdminRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CatalogSeedData
import com.example.data.repository.ChatRepository
import com.example.data.repository.MusicRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.authStateFlow
import com.example.player.GentlePlayerController
import com.example.player.OfflineDownloadManager
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.OfflineStatusStrip
import com.example.ui.components.ShareQrSheet
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CopyrightPrivacyScreen
import com.example.ui.screens.FullPlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SmartFeaturesScreen
import com.example.ui.screens.SocialFeedScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.GentleMusicTheme
import com.example.ui.theme.GentleThemePreset
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GentleMusicRoot()
        }
    }
}

@Composable
private fun GentleMusicRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { GentlePreferences(context) }
    val networkMonitor = remember { NetworkMonitor(context) }
    val authRepository = remember { AuthRepository(context) }

    val settings by prefs.settingsFlow.collectAsState(initial = GentleSettings())
    val isOnline by networkMonitor.isOnline.collectAsState(initial = true)
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var showSplash by remember { mutableStateOf(true) }
    var guestMode by remember { mutableStateOf(false) }
    var showPreAuthLegal by remember { mutableStateOf(false) }

    val isArabic = settings.language == "ar"
    val preset = GentleThemePreset.fromId(settings.themePreset)
    val strings = if (isArabic) ArabicStrings else EnglishStrings

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            authRepository.attemptAutoSignIn(context)
        }
    }

    CompositionLocalProvider(LocalGentleStrings provides strings) {
        GentleMusicTheme(
            darkTheme = settings.darkMode,
            preset = preset,
            isArabic = isArabic,
        ) {
            when {
                showSplash -> SplashScreen(onFinished = { showSplash = false })
                showPreAuthLegal -> CopyrightPrivacyScreen(
                    appConfig = AppConfig(),
                    isSignedIn = false,
                    myReports = emptyList(),
                    initialTab = "privacy",
                    onBack = { showPreAuthLegal = false },
                    onRequestSignIn = { showPreAuthLegal = false },
                    onSubmitCopyrightReport = { _, _, _, _, _, _, _, cb ->
                        cb(Result.failure(IllegalStateException("يرجى تسجيل الدخول لإرسال البلاغ")))
                    },
                )
                currentUser == null && !guestMode -> AuthScreen(
                    authRepository = authRepository,
                    onAuthenticated = { guestMode = false },
                    onContinueAsGuest = { guestMode = true },
                    onToggleLanguage = {
                        scope.launch { prefs.setLanguage(if (isArabic) "en" else "ar") }
                    },
                    onOpenLegal = { showPreAuthLegal = true },
                )
                else -> {
                    val uidKey = currentUser?.uid ?: "guest_local"
                    key(uidKey) {
                        GentleAppShell(
                            uid = currentUser?.uid,
                            isGuest = currentUser == null,
                            isOnline = isOnline,
                            settings = settings,
                            prefs = prefs,
                            authRepository = authRepository,
                            onRequestSignIn = { guestMode = false },
                            onSignedOut = { guestMode = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GentleAppShell(
    uid: String?,
    isGuest: Boolean,
    isOnline: Boolean,
    settings: GentleSettings,
    prefs: GentlePreferences,
    authRepository: AuthRepository,
    onRequestSignIn: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalGentleStrings.current

    val musicRepo = remember(uid) { if (uid != null) MusicRepository(context) else null }
    // Read-only catalog repository is also available in guest mode.
    val publicCatalogRepo = remember { MusicRepository(context) }
    val socialRepo = remember(uid) { if (uid != null) SocialRepository(context) else null }
    val chatRepo = remember(uid) { if (uid != null) ChatRepository(context) else null }
    val adminRepo = remember(uid) { if (uid != null) AdminRepository(context) else null }
    val downloader = remember { OfflineDownloadManager(context) }

    val playerController = remember {
        GentlePlayerController(
            context = context,
            onTrackStarted = { track ->
                if (uid != null && musicRepo != null) {
                    scope.launch {
                        musicRepo.recordHistory(track, 0L)
                        musicRepo.incrementPlayCount(track.id)
                    }
                }
            },
            onPositionSnapshot = { trackId, posMs ->
                scope.launch { prefs.saveLastPlayback(trackId, posMs) }
            },
            onAdShown = { ad ->
                if (uid != null && musicRepo != null) {
                    scope.launch { musicRepo.submitAdMetric(ad.id, clicked = false) }
                }
            },
        )
    }
    DisposableEffect(Unit) { onDispose { playerController.release() } }

    val playerState by playerController.state.collectAsStateWithLifecycle()

    // Live Firestore streams (ONLY attached when authenticated!)
    val account by remember(uid) {
        authRepository.let { repo -> if (uid != null) repo.observeAccount(uid).catch { emit(null) } else null }
    }?.collectAsStateWithLifecycle(initialValue = null) ?: remember { mutableStateOf(null) }

    val profile by remember(uid) {
        authRepository.let { repo -> if (uid != null) repo.observePublicProfile(uid).catch { emit(null) } else null }
    }?.collectAsStateWithLifecycle(initialValue = null) ?: remember { mutableStateOf(null) }

    val remoteTracks by publicCatalogRepo.observePublishedTracks()
        .catch { emit(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val remoteAlbums by remember(uid) {
        musicRepo?.observePublishedAlbums()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val remoteArtists by remember(uid) {
        musicRepo?.observeArtists()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val playlists by remember(uid) {
        if (uid != null) musicRepo?.observePlaylistsForUser(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(CatalogSeedData.starterPlaylists) }

    val favorites by remember(uid) {
        if (uid != null) musicRepo?.observeFavorites(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val history by remember(uid) {
        if (uid != null) musicRepo?.observeHistory(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val downloads by remember(uid) {
        if (uid != null) musicRepo?.observeDownloads(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val ads by remember(uid) {
        musicRepo?.observeActiveAds()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(listOf(CatalogSeedData.starterAd)) }

    val appConfig by remember(uid) {
        musicRepo?.observeAppConfig()?.catch { emit(AppConfig()) }
    }?.collectAsStateWithLifecycle(initialValue = AppConfig()) ?: remember { mutableStateOf(AppConfig()) }

    val paymentOrders by remember(uid) {
        if (uid != null) musicRepo?.observeUserPayments(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val publicProfiles by remember(uid) {
        socialRepo?.observePublicProfiles()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val posts by remember(uid) {
        socialRepo?.observePosts()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val jamRooms by remember(uid) {
        socialRepo?.observeJamRooms()?.catch { emit(emptyList()) }
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val notifications by remember(uid) {
        if (uid != null) socialRepo?.observeNotifications(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val blockedIds by remember(uid) {
        if (uid != null) socialRepo?.observeBlockedIds(uid)?.catch { emit(emptySet()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptySet()) ?: remember { mutableStateOf(emptySet()) }

    val followingIds by remember(uid) {
        if (uid != null) socialRepo?.observeFollowingIds(uid)?.catch { emit(emptySet()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptySet()) ?: remember { mutableStateOf(emptySet()) }

    val conversations by remember(uid) {
        if (uid != null) chatRepo?.observeConversations(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    val myReports by remember(uid) {
        if (uid != null) socialRepo?.observeMyReports(uid)?.catch { emit(emptyList()) } else null
    }?.collectAsStateWithLifecycle(initialValue = emptyList()) ?: remember { mutableStateOf(emptyList()) }

    // Effective catalog (falls back gracefully to royalty-free local starter audio when offline/guest/before first admin seed)
    val effectiveTracks = remoteTracks.ifEmpty { CatalogSeedData.starterTracks }
    val effectiveAlbums = remoteAlbums.ifEmpty { CatalogSeedData.starterAlbums }
    val effectiveArtists = remoteArtists.ifEmpty { CatalogSeedData.starterArtists }
    val effectivePlaylists = playlists.ifEmpty { CatalogSeedData.starterPlaylists }
    val effectiveAds = ads.ifEmpty { listOf(CatalogSeedData.starterAd) }

    var serverIsAdmin by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(uid) {
        serverIsAdmin = if (uid != null) authRepository.verifyServerAdminAccess(uid) else false
    }
    val isAdminUser = (account?.isAdminRole == true) || serverIsAdmin
    val canDownloadOffline = (account?.premiumActive == true) || isAdminUser

    var localDownloadedIds by remember(downloads) { mutableStateOf(downloader.getAllLocalIds()) }
    var downloadingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val allDownloadedIds = remember(downloads, localDownloadedIds) {
        downloads.map { it.trackId }.toSet() + localDownloadedIds
    }

    LaunchedEffect(account?.premiumActive, appConfig.adIntervalSongs, effectiveAds) {
        playerController.updateAdConfig(
            isPremium = account?.premiumActive == true,
            intervalSongs = appConfig.adIntervalSongs.toInt(),
            ads = effectiveAds,
        )
    }

    LaunchedEffect(settings.crossfadeEnabled, settings.audioQuality) {
        playerController.setCrossfade(settings.crossfadeEnabled)
        playerController.setQuality(settings.audioQuality)
    }

    var currentTab by remember { mutableStateOf("home") } // home | library | smart | chat | social | profile
    var activeOverlay by remember { mutableStateOf<String?>(null) } // player | premium | admin | legal | chat_thread
    var legalInitialTab by remember { mutableStateOf("about") }
    var legalTrackId by remember { mutableStateOf("") }
    var legalTrackTitle by remember { mutableStateOf("") }
    var activeConversation by remember { mutableStateOf<Conversation?>(null) }
    var shareTrackSheet by remember { mutableStateOf<Track?>(null) }
    var adminStatusMsg by remember { mutableStateOf<String?>(null) }

    fun toast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val handleDownloadTrack: (Track) -> Unit = { t ->
        if (!canDownloadOffline) {
            toast("ميزة تنزيل الأغاني للاستماع بدون إنترنت متاحة لمشتركي Gentle Premium")
            activeOverlay = "premium"
        } else if (!t.downloadAllowed || !t.playbackAllowed || t.licenseStatus == "pending") {
            toast("هذا المقطع غير مصرح بتنزيله وفق شروط الترخيص")
        } else if (t.id in allDownloadedIds) {
            downloader.deleteDownload(t.id)
            localDownloadedIds = localDownloadedIds - t.id
            scope.launch { musicRepo?.deleteDownloadRecord(t.id) }
            toast("تم حذف التنزيل المحلي للمقطع")
        } else if (t.id !in downloadingIds) {
            downloadingIds = downloadingIds + t.id
            scope.launch {
                val res = downloader.downloadTrack(t)
                downloadingIds = downloadingIds - t.id
                res.onSuccess { path ->
                    localDownloadedIds = localDownloadedIds + t.id
                    musicRepo?.saveDownloadRecord(t, path)
                    toast("تم تنزيل «${t.title}» للاستماع بدون إنترنت")
                }.onFailure { toast(it.localizedMessage ?: "تعذر تنزيل المقطع") }
            }
        }
    }

    val handleDeleteDownload: (Track) -> Unit = { t ->
        downloader.deleteDownload(t.id)
        localDownloadedIds = localDownloadedIds - t.id
        scope.launch { musicRepo?.deleteDownloadRecord(t.id) }
        toast("تمت إزالة «${t.title}» من التنزيلات")
    }

    // Active full-screen overlays
    when (activeOverlay) {
        "player" -> {
            FullPlayerScreen(
                state = playerState,
                isFavorite = favorites.any { it.trackId == playerState.currentTrack?.id },
                isDownloaded = playerState.currentTrack?.id in allDownloadedIds,
                isPremium = canDownloadOffline,
                isDownloading = playerState.currentTrack?.id in downloadingIds,
                onClose = { activeOverlay = null },
                onTogglePlay = { playerController.togglePlayPause() },
                onNext = { playerController.skipNext() },
                onPrev = { playerController.skipPrevious() },
                onSeek = { playerController.seekTo(it) },
                onSeekRelative = { playerController.seekRelative(it) },
                onToggleShuffle = { playerController.toggleShuffle() },
                onCycleRepeat = { playerController.cycleRepeat() },
                onToggleFavorite = { t ->
                    if (musicRepo == null) { onRequestSignIn(); return@FullPlayerScreen }
                    scope.launch {
                        val isFav = favorites.any { it.trackId == t.id }
                        musicRepo.toggleFavorite(t, isFav)
                        toast(if (isFav) "تمت الإزالة من المفضلة" else "تمت الإضافة للمفضلة")
                    }
                },
                onDownload = handleDownloadTrack,
                onPlayFromQueue = { playerController.playTrack(it) },
                onRemoveFromQueue = { playerController.removeFromQueue(it) },
                onSetSleepTimer = { playerController.startSleepTimer(it) },
                onSetQuality = { q -> scope.launch { prefs.setAudioQuality(q) } },
                onToggleEq = { playerController.toggleEq(it) },
                onSetEqBand = { idx, lv -> playerController.setEqBand(idx, lv) },
                onDismissAd = { playerController.dismissAd() },
                onAdClick = { adId ->
                    scope.launch { musicRepo?.submitAdMetric(adId, clicked = true) }
                    activeOverlay = "premium"
                },
                onReportCopyright = { t ->
                    legalInitialTab = "report"
                    legalTrackId = t.id
                    legalTrackTitle = t.title
                    activeOverlay = "legal"
                },
            )
            return
        }
        "legal" -> {
            CopyrightPrivacyScreen(
                appConfig = appConfig,
                isSignedIn = uid != null,
                myReports = myReports,
                initialTab = legalInitialTab,
                prefillTrackId = legalTrackId,
                prefillTrackTitle = legalTrackTitle,
                onBack = { activeOverlay = null },
                onRequestSignIn = onRequestSignIn,
                onSubmitCopyrightReport = { tid, title, owner, reason, evidence, contact, confirmed, cb ->
                    val repo = socialRepo
                    if (repo == null) {
                        cb(Result.failure(IllegalStateException("يرجى تسجيل الدخول لإرسال البلاغ")))
                    } else {
                        scope.launch {
                            val result = repo.submitCopyrightReport(
                                trackIdOrRef = tid,
                                trackTitle = title,
                                rightsOwnerName = owner,
                                reason = reason,
                                evidenceUrl = evidence,
                                contactInfo = contact,
                                goodFaithConfirmed = confirmed,
                            )
                            cb(result)
                        }
                    }
                },
            )
            return
        }
        "premium" -> {
            PremiumScreen(
                isPremium = account?.premiumActive == true,
                appConfig = appConfig,
                orders = paymentOrders,
                onSubmitPayment = { plan, amt, method, ref, note ->
                    if (musicRepo == null) { onRequestSignIn(); return@PremiumScreen }
                    scope.launch {
                        musicRepo.submitPaymentOrder(
                            userEmail = account?.email ?: "",
                            planType = plan,
                            amountEgp = amt,
                            paymentMethod = method,
                            referenceNumber = ref,
                            note = note,
                        ).onSuccess { ord -> toast("تم إرسال الطلب $ord للمراجعة") }
                            .onFailure { toast(it.localizedMessage ?: "تعذر إرسال الطلب") }
                    }
                },
                onBack = { activeOverlay = null },
            )
            return
        }
        "admin" -> if (isAdminUser && adminRepo != null) {
            val allUsers by adminRepo.observeAllUsers().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val allTracks by adminRepo.observeAllTracks().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val allPayments by adminRepo.observeAllPayments().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val allAds by adminRepo.observeAllAds().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val allReports by adminRepo.observeReports().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val auditLogs by adminRepo.observeAuditLogs().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val importLogs by adminRepo.observeImportLogs().catch { emit(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
            val importedPlaylists = remember(playlists) { playlists.filter { it.sourceUrl.isNotBlank() } }

            AdminDashboardScreen(
                users = allUsers,
                tracks = allTracks,
                payments = allPayments,
                ads = allAds,
                reports = allReports,
                auditLogs = auditLogs,
                importedPlaylists = importedPlaylists,
                importLogs = importLogs,
                appConfig = appConfig,
                statusMessage = adminStatusMsg,
                onBack = { activeOverlay = null; adminStatusMsg = null },
                onSeedCatalog = {
                    scope.launch {
                        adminRepo.seedStarterCatalog()
                            .onSuccess { adminStatusMsg = "تمت تهيئة المكتبة المرخّصة الأساسية بنجاح!" }
                            .onFailure { adminStatusMsg = "خطأ: ${it.localizedMessage}" }
                    }
                },
                onSaveTrack = { t ->
                    scope.launch {
                        adminRepo.saveTrack(t)
                            .onSuccess { adminStatusMsg = "تم حفظ المقطع: ${t.title}" }
                            .onFailure { adminStatusMsg = it.localizedMessage }
                    }
                },
                onDeleteTrack = { id ->
                    scope.launch {
                        adminRepo.deleteTrack(id).onSuccess { adminStatusMsg = "تم حذف المقطع" }
                    }
                },
                onBulkImportJson = { json ->
                    scope.launch {
                        adminRepo.bulkImportLicensedTracksJson(json)
                            .onSuccess { cnt -> adminStatusMsg = "تم استيراد $cnt مقاطع مرخّصة!" }
                            .onFailure { adminStatusMsg = "صيغة JSON غير صحيحة: ${it.localizedMessage}" }
                    }
                },
                onImportPreview = { prev, rights, lic, confirmed, pub, cb ->
                    scope.launch {
                        val res = adminRepo.importPreviewToLibrary(
                            preview = prev,
                            existingTracks = allTracks,
                            overrideRightsHolder = rights,
                            overrideLicense = lic,
                            confirmLicense = confirmed,
                            publishNow = pub,
                        )
                        res.onSuccess { (add, skip) ->
                            adminStatusMsg = "استيراد الرابط: تمت إضافة $add مقطع وتخطّي $skip مكرر"
                        }.onFailure { err ->
                            adminStatusMsg = err.localizedMessage
                        }
                        cb(res)
                    }
                },
                onRefreshPlaylist = { pl, token, cb ->
                    scope.launch {
                        val res = adminRepo.refreshImportedPlaylist(pl, allTracks, token)
                        res.onSuccess { (add, skip) ->
                            adminStatusMsg = "تحديث ${pl.title}: +$add جديد / $skip مكرر"
                        }
                        cb(res)
                    }
                },
                onLogBlockedInspection = { info ->
                    scope.launch {
                        adminRepo.recordImportLog(
                            sourceUrl = info.normalizedUrl,
                            sourcePlatform = info.platform,
                            contentType = info.contentType.key,
                            title = info.platformLabelAr,
                            addedCount = 0,
                            skippedDuplicates = 0,
                            status = "blocked",
                            message = info.messageAr,
                        )
                    }
                },
                onToggleSuspend = { u -> scope.launch { adminRepo.toggleUserSuspend(u); adminStatusMsg = "تم تحديث حالة الحساب" } },
                onTogglePremium = { u -> scope.launch { adminRepo.toggleUserPremium(u); adminStatusMsg = "تم تحديث حالة Premium" } },
                onSetRole = { targetUid, role -> scope.launch { adminRepo.setUserRole(targetUid, role); adminStatusMsg = "تم تغيير الدور إلى $role" } },
                onVerifyArtist = { targetUid, verified -> scope.launch { adminRepo.setUserVerifiedArtist(targetUid, verified); adminStatusMsg = "تم توثيق الفنان" } },
                onReviewPayment = { order, approve, note ->
                    scope.launch {
                        adminRepo.reviewPaymentOrder(order, approve, note)
                            .onSuccess { adminStatusMsg = if (approve) "تم قبول الطلب وتفعيل Premium!" else "تم رفض الطلب" }
                            .onFailure { adminStatusMsg = it.localizedMessage }
                    }
                },
                onSaveAd = { ad -> scope.launch { adminRepo.saveAdCampaign(ad); adminStatusMsg = "تم حفظ الحملة الإعلانية" } },
                onResolveReport = { rid, st -> scope.launch { adminRepo.resolveReport(rid, st); adminStatusMsg = "تم تحديث حالة البلاغ" } },
                onSaveConfig = { cfg -> scope.launch { adminRepo.saveAppConfig(cfg); adminStatusMsg = "تم حفظ إعدادات التطبيق" } },
                onSendBroadcast = { t, b ->
                    scope.launch {
                        adminRepo.sendBroadcastNotification(allUsers, t, b)
                            .onSuccess { cnt -> adminStatusMsg = "تم إرسال الإشعار إلى $cnt مستخدم" }
                    }
                },
            )
            return
        }
        "chat_thread" -> {
            val conv = activeConversation
            if (conv != null && uid != null && chatRepo != null) {
                val messages by remember(conv.id, uid) {
                    chatRepo.observeMessages(conv.id, uid).catch { emit(emptyList()) }
                }.collectAsStateWithLifecycle(initialValue = emptyList())
                LaunchedEffect(messages.size) {
                    chatRepo.markMessagesRead(conv.id, messages)
                }
                ChatThreadScreen(
                    myUid = uid,
                    conversation = conv,
                    messages = messages,
                    tracks = effectiveTracks,
                    onBack = { activeOverlay = null; activeConversation = null },
                    onSendMessage = { text, track, reply, fwd ->
                        scope.launch {
                            chatRepo.sendMessage(
                                conv = conv,
                                senderName = profile?.displayName ?: "Gentle User",
                                text = text,
                                sharedTrack = track,
                                replyTo = reply,
                                forwarded = fwd,
                            )
                        }
                    },
                    onEditMessage = { mid, txt -> scope.launch { chatRepo.editMessage(conv.id, mid, txt) } },
                    onDeleteMessage = { mid -> scope.launch { chatRepo.deleteMessage(conv.id, mid) } },
                    onPinMessage = { msg -> scope.launch { chatRepo.pinMessage(conv.id, msg) } },
                    onReact = { msg, em -> scope.launch { chatRepo.reactToMessage(conv.id, msg, em) } },
                    onAcceptRequest = { scope.launch { chatRepo.updateRequestStatus(conv.id, "accepted") } },
                    onDeclineRequest = { scope.launch { chatRepo.updateRequestStatus(conv.id, "declined"); activeOverlay = null } },
                    onPlayTrackId = { tid ->
                        effectiveTracks.find { it.id == tid }?.let {
                            playerController.playTrack(it, effectiveTracks)
                            activeOverlay = "player"
                        }
                    },
                    onReport = { type, id -> scope.launch { socialRepo?.submitReport(type, id, "إبلاغ من المحادثة"); toast("تم إرسال البلاغ للإدارة") } },
                    onBlockOther = { targetUid -> scope.launch { socialRepo?.toggleBlock(targetUid, true); toast("تم حظر المستخدم"); activeOverlay = null } },
                )
                return
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                AnimatedVisibility(visible = playerState.currentTrack != null) {
                    MiniPlayerBar(
                        state = playerState,
                        onOpenFullPlayer = { activeOverlay = "player" },
                        onTogglePlay = { playerController.togglePlayPause() },
                        onNext = { playerController.skipNext() },
                    )
                }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                ) {
                    val items = listOf(
                        Triple("home", strings.navHome, Icons.Rounded.Home),
                        Triple("library", strings.navLibrary, Icons.Rounded.LibraryMusic),
                        Triple("smart", strings.navSmart, Icons.Rounded.AutoAwesome),
                        Triple("chat", strings.navChat, Icons.Rounded.ChatBubble),
                        Triple("profile", strings.navProfile, Icons.Rounded.Person),
                    )
                    items.forEach { (key, label, icon) ->
                        NavigationBarItem(
                            selected = currentTab == key,
                            onClick = { currentTab = key },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            ),
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Column(Modifier.fillMaxSize()) {
                if (!isOnline) {
                    OfflineStatusStrip(strings.offlineBanner)
                }
                when (currentTab) {
                    "home" -> HomeScreen(
                        displayName = profile?.displayName ?: "Gentle Listener",
                        isPremium = account?.premiumActive == true,
                        isAdmin = isAdminUser,
                        isGuest = isGuest,
                        tracks = effectiveTracks,
                        albums = effectiveAlbums,
                        artists = effectiveArtists,
                        playlists = effectivePlaylists,
                        history = history,
                        ads = effectiveAds,
                        appConfig = appConfig,
                        currentTrackId = playerState.currentTrack?.id,
                        onPlayTrack = { t, q, pos -> playerController.playTrack(t, q, pos) },
                        onOpenPremium = { activeOverlay = "premium" },
                        onOpenAdmin = { activeOverlay = "admin" },
                        onOpenLibrary = { currentTab = "library" },
                        onOpenSocial = { currentTab = "social" },
                        onAdClick = { ad ->
                            scope.launch { musicRepo?.submitAdMetric(ad.id, clicked = true) }
                            activeOverlay = "premium"
                        },
                        onSignInRequested = onRequestSignIn,
                    )
                    "library" -> LibraryScreen(
                        tracks = effectiveTracks,
                        albums = effectiveAlbums,
                        artists = effectiveArtists,
                        playlists = effectivePlaylists,
                        favoriteIds = favorites.map { it.trackId }.toSet(),
                        currentTrackId = playerState.currentTrack?.id,
                        onPlayTrack = { t, q -> playerController.playTrack(t, q) },
                        onCreatePlaylist = { title, desc, collab ->
                            if (musicRepo == null) { onRequestSignIn(); return@LibraryScreen }
                            scope.launch {
                                musicRepo.createPlaylist(title, desc, profile?.displayName ?: "User", collaborative = collab)
                                    .onSuccess { toast("تم إنشاء قائمة التشغيل") }
                            }
                        },
                        onOpenShareTrack = { shareTrackSheet = it },
                        downloadedIds = allDownloadedIds,
                        downloadingIds = downloadingIds,
                        isPremium = canDownloadOffline,
                        onDownloadTrack = handleDownloadTrack,
                        onDeleteDownload = handleDeleteDownload,
                        onOpenPremium = { activeOverlay = "premium" },
                    )
                    "smart" -> SmartFeaturesScreen(
                        tracks = effectiveTracks,
                        favorites = favorites,
                        history = history,
                        crossfadeEnabled = settings.crossfadeEnabled,
                        darkMode = settings.darkMode,
                        activePresetId = settings.themePreset,
                        onPlayTrack = { t, q -> playerController.playTrack(t, q) },
                        onToggleCrossfade = { en -> scope.launch { prefs.setCrossfade(en) } },
                        onToggleDarkMode = { en -> scope.launch { prefs.setDarkMode(en) } },
                        onSelectPreset = { p -> scope.launch { prefs.setThemePreset(p.id) } },
                        onOpenSleepTimer = { mins ->
                            playerController.startSleepTimer(mins)
                            toast("تم ضبط مؤقت النوم على $mins دقيقة")
                        },
                        onOpenJamRooms = { currentTab = "social" },
                        onCreateBlendPlaylist = {
                            if (musicRepo == null) { onRequestSignIn(); return@SmartFeaturesScreen }
                            scope.launch {
                                musicRepo.createPlaylist(
                                    title = "Gentle Blend",
                                    description = "قائمة مشتركة حسب ذوق الأصدقاء",
                                    ownerName = profile?.displayName ?: "Gentle",
                                    trackIds = effectiveTracks.shuffled().take(5).map { it.id },
                                    collaborative = true,
                                    mood = "Blend",
                                ).onSuccess { toast("تم إنشاء قائمة Gentle Blend المشتركة!") }
                            }
                        },
                    )
                    "chat" -> {
                        if (uid == null || chatRepo == null) {
                            AuthScreen(
                                authRepository = authRepository,
                                onAuthenticated = onRequestSignIn,
                                onContinueAsGuest = { currentTab = "home" },
                                onToggleLanguage = {
                                    scope.launch { prefs.setLanguage(if (settings.language == "ar") "en" else "ar") }
                                },
                            )
                        } else {
                            ChatListScreen(
                                myUid = uid,
                                conversations = conversations,
                                profiles = publicProfiles,
                                blockedIds = blockedIds,
                                onOpenConversation = {
                                    activeConversation = it
                                    activeOverlay = "chat_thread"
                                },
                                onStartDirectChat = { other ->
                                    val me = profile ?: return@ChatListScreen
                                    scope.launch {
                                        chatRepo.createOrGetDirectConversation(me, other)
                                            .onSuccess { cid ->
                                                activeConversation = conversations.find { it.id == cid }
                                                    ?: Conversation(
                                                        id = cid,
                                                        memberUids = listOf(uid, other.userId).sorted(),
                                                        memberNames = mapOf(uid to me.displayName, other.userId to other.displayName),
                                                        createdBy = uid,
                                                        requestStatus = "pending",
                                                    )
                                                activeOverlay = "chat_thread"
                                            }
                                            .onFailure { toast(it.localizedMessage ?: "تعذر بدء المحادثة") }
                                    }
                                },
                                onCreateGroupChat = { title, members ->
                                    val me = profile ?: return@ChatListScreen
                                    scope.launch {
                                        chatRepo.createGroupConversation(me, title, members)
                                            .onSuccess { toast("تم إنشاء الجروب بنجاح!") }
                                    }
                                },
                            )
                        }
                    }
                    "social" -> SocialFeedScreen(
                        posts = posts,
                        jamRooms = jamRooms,
                        notifications = notifications,
                        tracks = effectiveTracks,
                        followingIds = followingIds,
                        onCreatePost = { text, track ->
                            val me = profile ?: run { onRequestSignIn(); return@SocialFeedScreen }
                            scope.launch { socialRepo?.createPost(me, text, track) }
                        },
                        onToggleLike = { p -> scope.launch { socialRepo?.toggleLike(p) } },
                        onAddComment = { p, txt -> scope.launch { socialRepo?.addComment(p, profile?.displayName ?: "User", txt) } },
                        onFollowAuthor = { id, cur -> scope.launch { socialRepo?.toggleFollow(id, "user", cur) } },
                        onPlayTrackId = { tid ->
                            effectiveTracks.find { it.id == tid }?.let { playerController.playTrack(it, effectiveTracks) }
                        },
                        onCreateJamRoom = { title, track ->
                            scope.launch {
                                socialRepo?.createJamRoom(profile?.displayName ?: "Host", title, track)
                                    ?.onSuccess { toast("بدأت غرفة Gentle Jam!") }
                            }
                        },
                        onJoinJamRoom = { room ->
                            scope.launch {
                                socialRepo?.joinJamRoom(room)
                                effectiveTracks.find { it.id == room.currentTrackId }?.let {
                                    playerController.playTrack(it, effectiveTracks, room.positionMs)
                                }
                                toast("انضممت إلى ${room.title}")
                            }
                        },
                        onReportPost = { pid, reason -> scope.launch { socialRepo?.submitReport("post", pid, reason); toast("تم إرسال البلاغ") } },
                        onMarkNotificationRead = { nid ->
                            if (uid != null) scope.launch { socialRepo?.markNotificationRead(uid, nid) }
                        },
                    )
                    "profile" -> ProfileScreen(
                        account = account,
                        profile = profile,
                        appConfig = appConfig,
                        isArabic = settings.language == "ar",
                        darkMode = settings.darkMode,
                        onToggleLanguage = {
                            scope.launch { prefs.setLanguage(if (settings.language == "ar") "en" else "ar") }
                        },
                        onToggleDarkMode = { en -> scope.launch { prefs.setDarkMode(en) } },
                        onSaveProfile = { name, user, bio, av, type, allow, online, act ->
                            if (uid != null) {
                                scope.launch {
                                    authRepository.updatePublicProfile(uid, name, user, bio, av, type, allow, online, act)
                                        .onSuccess { toast("تم حفظ الملف الشخصي") }
                                        .onFailure { toast(it.localizedMessage ?: "تعذر الحفظ") }
                                }
                            }
                        },
                        onOpenPremium = { activeOverlay = "premium" },
                        onOpenAdmin = { activeOverlay = "admin" },
                        isAdmin = isAdminUser,
                        onOpenLegal = { tab ->
                            legalInitialTab = tab
                            legalTrackId = ""
                            legalTrackTitle = ""
                            activeOverlay = "legal"
                        },
                        onSignOut = {
                            scope.launch {
                                authRepository.signOut(context)
                                onSignedOut()
                            }
                        },
                        onDeleteAccount = {
                            scope.launch {
                                authRepository.deleteAccount(context)
                                    .onSuccess { onSignedOut() }
                                    .onFailure { toast(it.localizedMessage ?: "أعد تسجيل الدخول قبل حذف الحساب") }
                            }
                        },
                    )
                }
            }
        }
    }

    shareTrackSheet?.let { track ->
        ShareQrSheet(
            title = "${track.title} — ${track.artistName}",
            shareLink = track.sourceUrl.ifBlank { "https://gentlemusic.app/track/${track.id}" },
            onDismiss = { shareTrackSheet = null },
        )
    }
}
