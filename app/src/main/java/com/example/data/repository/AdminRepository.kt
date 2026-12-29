package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.importer.ImportContentType
import com.example.data.importer.ImportPreviewResult
import com.example.data.importer.MusicLinkImporter
import com.example.data.model.AdCampaign
import com.example.data.model.AppConfig
import com.example.data.model.AuditLog
import com.example.data.model.ImportLog
import com.example.data.model.ModerationReport
import com.example.data.model.PaymentOrder
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import java.util.Date
import java.util.UUID

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin sign-in required")

    private fun <T> Flow<T>.logAdminErrors(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            handleFirestoreError(fe ?: error, op, path)
            throw error
        }

    fun observeAllUsers(): Flow<List<UserAccount>> =
        db.collection("users").snapshots()
            .map { it.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAdminErrors(OperationType.LIST, "users")

    fun observeAllTracks(): Flow<List<Track>> =
        db.collection("tracks").snapshots()
            .map { it.toObjects(Track::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAdminErrors(OperationType.LIST, "tracks")

    fun observeAllPayments(): Flow<List<PaymentOrder>> =
        db.collection("payment_orders").snapshots()
            .map { snap ->
                snap.toObjects(PaymentOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAdminErrors(OperationType.LIST, "payment_orders")

    fun observeAllAds(): Flow<List<AdCampaign>> =
        db.collection("ads").snapshots()
            .map { it.toObjects(AdCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAdminErrors(OperationType.LIST, "ads")

    fun observeReports(): Flow<List<ModerationReport>> =
        db.collection("reports").snapshots()
            .map { snap ->
                snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAdminErrors(OperationType.LIST, "reports")

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("audit_logs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAdminErrors(OperationType.LIST, "audit_logs")

    fun observeImportLogs(): Flow<List<ImportLog>> =
        db.collection("import_logs").snapshots()
            .map { snap ->
                snap.toObjects(ImportLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAdminErrors(OperationType.LIST, "import_logs")

    suspend fun recordImportLog(
        sourceUrl: String,
        sourcePlatform: String,
        contentType: String,
        title: String,
        addedCount: Int,
        skippedDuplicates: Int,
        status: String,
        message: String,
    ) {
        try {
            val uid = requireUid()
            val id = "imp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            db.collection("import_logs").document(id).set(
                mapOf(
                    "adminId" to uid,
                    "sourceUrl" to sourceUrl.take(800),
                    "sourcePlatform" to sourcePlatform.take(40),
                    "contentType" to contentType.take(20),
                    "title" to title.take(160),
                    "addedCount" to addedCount.coerceAtLeast(0),
                    "skippedDuplicates" to skippedDuplicates.coerceAtLeast(0),
                    "status" to status,
                    "message" to message.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun importPreviewToLibrary(
        preview: ImportPreviewResult,
        existingTracks: List<Track>,
        overrideRightsHolder: String,
        overrideLicense: String,
        confirmLicense: Boolean,
        publishNow: Boolean,
    ): Result<Pair<Int, Int>> = try {
        val uid = requireUid()
        val allowedLicenses = setOf("licensed", "creative_commons", "public_domain", "demo_synth")

        val existingExtIds = existingTracks.mapNotNull { it.externalId.lowercase().takeIf(String::isNotBlank) }.toMutableSet()
        val existingUrls = existingTracks.mapNotNull { it.sourceUrl.trim().lowercase().takeIf(String::isNotBlank) }.toMutableSet()
        val existingKeys = existingTracks.map { "${it.title.trim().lowercase()}|${it.artistName.trim().lowercase()}" }.toMutableSet()

        val batch = db.batch()
        val newTrackIds = mutableListOf<String>()
        var addedCount = 0
        var skippedDuplicates = 0

        val albumId = if (preview.inspection.contentType == ImportContentType.ALBUM) {
            "alb_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        } else ""
        val artistId = if (preview.inspection.contentType == ImportContentType.ARTIST) {
            "art_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        } else ""

        if (albumId.isNotBlank()) {
            batch.set(
                db.collection("albums").document(albumId),
                mapOf(
                    "title" to preview.collectionTitle.ifBlank { "Imported Album" }.take(120),
                    "artistName" to preview.collectionArtist.ifBlank { "Artist" }.take(100),
                    "coverUrl" to preview.coverUrl.take(600),
                    "coverKey" to "midnight",
                    "country" to (preview.tracks.firstOrNull()?.country ?: "Global").take(60),
                    "genre" to (preview.tracks.firstOrNull()?.genre ?: "Music").take(60),
                    "releaseYear" to 2026L,
                    "published" to (publishNow && confirmLicense && preview.canStreamInApp && overrideLicense in allowedLicenses),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        if (artistId.isNotBlank()) {
            batch.set(
                db.collection("artists").document(artistId),
                mapOf(
                    "name" to preview.collectionTitle.ifBlank { preview.collectionArtist }.take(100),
                    "country" to "Global",
                    "genre" to (preview.tracks.firstOrNull()?.genre ?: "Music").take(60),
                    "avatarUrl" to preview.coverUrl.take(600),
                    "coverKey" to "midnight",
                    "verified" to false,
                    "followersCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        for (tp in preview.tracks.take(100)) {
            val extKey = tp.externalId.lowercase()
            val urlKey = tp.sourceUrl.trim().lowercase()
            val titleKey = "${tp.title.trim().lowercase()}|${tp.artistName.trim().lowercase()}"

            if ((extKey.isNotBlank() && extKey in existingExtIds) ||
                (urlKey.isNotBlank() && urlKey in existingUrls) ||
                titleKey in existingKeys
            ) {
                skippedDuplicates++
                continue
            }

            val tid = "lnk_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val safeAudioUrl = if (tp.audioUrl.startsWith("https://") || tp.audioUrl.startsWith("local://synth/")) {
                tp.audioUrl
            } else {
                preview.inspection.normalizedUrl
            }
            val effectiveRights = overrideRightsHolder.trim().ifBlank { tp.rightsHolder.ifBlank { preview.collectionArtist.ifBlank { "Rights Holder" } } }.take(120)
            val chosenLicense = if (tp.playbackAllowed) {
                overrideLicense.ifBlank { tp.detectedLicense }
            } else {
                "pending"
            }
            val finalLicense = if (chosenLicense in allowedLicenses) chosenLicense else "pending"
            val canPublish = publishNow && confirmLicense && tp.playbackAllowed && finalLicense in allowedLicenses

            val payload = mutableMapOf<String, Any>(
                "title" to tp.title.ifBlank { "Untitled Track" }.take(120),
                "artistName" to tp.artistName.ifBlank { "Artist" }.take(100),
                "artistId" to artistId,
                "albumId" to albumId,
                "albumTitle" to tp.albumTitle.ifBlank { preview.collectionTitle }.take(120),
                "country" to tp.country.ifBlank { "Global" }.take(60),
                "genre" to tp.genre.ifBlank { "Music" }.take(60),
                "mood" to "Chill",
                "mediaType" to "song",
                "durationSec" to tp.durationSec.coerceIn(0L, 86400L),
                "coverUrl" to tp.coverUrl.ifBlank { preview.coverUrl }.take(600),
                "coverKey" to "midnight",
                "audioUrl" to safeAudioUrl.take(800),
                "rightsHolder" to effectiveRights,
                "licenseStatus" to finalLicense,
                "downloadAllowed" to (canPublish && tp.sourcePlatform == "archive_org"),
                "published" to canPublish,
                "playCount" to 0L,
                "trendScore" to 0L,
                "accentHex" to "#A855F7",
                "releaseYear" to 2026L,
                "lyricsText" to "",
                "createdBy" to uid,
                "sourcePlatform" to tp.sourcePlatform.ifBlank { preview.inspection.platform }.take(40),
                "sourceUrl" to tp.sourceUrl.ifBlank { preview.inspection.normalizedUrl }.take(800),
                "externalId" to tp.externalId.take(160),
                "playbackAllowed" to (tp.playbackAllowed && finalLicense in allowedLicenses),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(db.collection("tracks").document(tid), payload)
            newTrackIds.add(tid)
            if (extKey.isNotBlank()) existingExtIds.add(extKey)
            if (urlKey.isNotBlank()) existingUrls.add(urlKey)
            existingKeys.add(titleKey)
            addedCount++
        }

        if (preview.inspection.contentType == ImportContentType.PLAYLIST && newTrackIds.isNotEmpty()) {
            val plId = "pl_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            batch.set(
                db.collection("playlists").document(plId),
                mapOf(
                    "title" to preview.collectionTitle.ifBlank { "قائمة مستوردة" }.take(100),
                    "description" to "مستوردة من ${preview.inspection.platformLabelAr}".take(300),
                    "ownerId" to uid,
                    "ownerName" to "Gentle Music",
                    "memberUids" to listOf(uid),
                    "official" to true,
                    "collaborative" to false,
                    "mood" to "Mix",
                    "coverKey" to "midnight",
                    "trackIds" to newTrackIds.take(200),
                    "sourceUrl" to preview.inspection.normalizedUrl.take(800),
                    "sourcePlatform" to preview.inspection.platform.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        if (addedCount > 0 || albumId.isNotBlank() || artistId.isNotBlank()) {
            batch.commit().await()
        }
        val status = when {
            addedCount > 0 && skippedDuplicates > 0 -> "partial"
            addedCount > 0 -> "success"
            else -> "partial"
        }
        val msg = if (addedCount > 0) {
            "تمت إضافة $addedCount مقطع وتخطّي $skippedDuplicates مكرر."
        } else {
            "لم تُضف مقاطع جديدة (تم تخطّي $skippedDuplicates مكرر)."
        }
        recordImportLog(
            sourceUrl = preview.inspection.normalizedUrl,
            sourcePlatform = preview.inspection.platform,
            contentType = preview.inspection.contentType.key,
            title = preview.collectionTitle,
            addedCount = addedCount,
            skippedDuplicates = skippedDuplicates,
            status = status,
            message = msg,
        )
        writeAudit("import_link_${preview.inspection.platform}", preview.collectionTitle.take(100))
        Result.success(addedCount to skippedDuplicates)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        recordImportLog(
            sourceUrl = preview.inspection.normalizedUrl,
            sourcePlatform = preview.inspection.platform,
            contentType = preview.inspection.contentType.key,
            title = preview.collectionTitle,
            addedCount = 0,
            skippedDuplicates = 0,
            status = "failed",
            message = e.localizedMessage ?: "فشلت عملية الاستيراد",
        )
        handleFirestoreError(e, OperationType.WRITE, "tracks/import")
        Result.failure(e)
    }

    suspend fun refreshImportedPlaylist(
        playlist: Playlist,
        existingTracks: List<Track>,
        spotifyBearerToken: String = "",
    ): Result<Pair<Int, Int>> = try {
        require(playlist.sourceUrl.startsWith("https://")) { "هذه القائمة لا تحتوي على رابط مصدر قابل للتحديث." }
        val preview = MusicLinkImporter.fetchPreview(playlist.sourceUrl, spotifyBearerToken).getOrThrow()
        val existingExtIds = existingTracks.mapNotNull { it.externalId.lowercase().takeIf(String::isNotBlank) }.toSet()
        val existingUrls = existingTracks.mapNotNull { it.sourceUrl.trim().lowercase().takeIf(String::isNotBlank) }.toSet()
        val existingKeys = existingTracks.map { "${it.title.trim().lowercase()}|${it.artistName.trim().lowercase()}" }.toSet()
        val uid = requireUid()
        val allowedLicenses = setOf("licensed", "creative_commons", "public_domain", "demo_synth")

        val batch = db.batch()
        val mergedTrackIds = playlist.trackIds.toMutableList()
        var added = 0
        var skipped = 0

        for (tp in preview.tracks.take(100)) {
            val extKey = tp.externalId.lowercase()
            val urlKey = tp.sourceUrl.trim().lowercase()
            val titleKey = "${tp.title.trim().lowercase()}|${tp.artistName.trim().lowercase()}"
            if ((extKey.isNotBlank() && extKey in existingExtIds) ||
                (urlKey.isNotBlank() && urlKey in existingUrls) ||
                titleKey in existingKeys
            ) {
                skipped++
                continue
            }
            val tid = "lnk_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val safeAudioUrl = if (tp.audioUrl.startsWith("https://")) tp.audioUrl else playlist.sourceUrl
            val lic = if (tp.playbackAllowed && tp.detectedLicense in allowedLicenses) tp.detectedLicense else "pending"
            batch.set(
                db.collection("tracks").document(tid),
                mapOf(
                    "title" to tp.title.take(120),
                    "artistName" to tp.artistName.take(100),
                    "albumTitle" to tp.albumTitle.ifBlank { playlist.title }.take(120),
                    "country" to tp.country.take(60),
                    "genre" to tp.genre.take(60),
                    "mood" to playlist.mood,
                    "mediaType" to "song",
                    "durationSec" to tp.durationSec.coerceIn(0L, 86400L),
                    "coverUrl" to tp.coverUrl.take(600),
                    "coverKey" to playlist.coverKey,
                    "audioUrl" to safeAudioUrl.take(800),
                    "rightsHolder" to tp.rightsHolder.ifBlank { "Rights Holder" }.take(120),
                    "licenseStatus" to lic,
                    "downloadAllowed" to false,
                    "published" to false,
                    "playCount" to 0L,
                    "trendScore" to 0L,
                    "accentHex" to "#A855F7",
                    "releaseYear" to 2026L,
                    "lyricsText" to "",
                    "createdBy" to uid,
                    "sourcePlatform" to playlist.sourcePlatform,
                    "sourceUrl" to tp.sourceUrl.ifBlank { playlist.sourceUrl }.take(800),
                    "externalId" to tp.externalId.take(160),
                    "playbackAllowed" to (tp.playbackAllowed && lic in allowedLicenses),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            mergedTrackIds.add(tid)
            added++
        }

        if (added > 0) {
            batch.update(
                db.collection("playlists").document(playlist.id),
                mapOf(
                    "trackIds" to mergedTrackIds.distinct().take(200),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }
        recordImportLog(
            sourceUrl = playlist.sourceUrl,
            sourcePlatform = playlist.sourcePlatform,
            contentType = "playlist",
            title = "تحديث: ${playlist.title}",
            addedCount = added,
            skippedDuplicates = skipped,
            status = "success",
            message = "تحديث القائمة: +$added جديد، $skipped موجود مسبقًا.",
        )
        Result.success(added to skipped)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "playlists/${playlist.id}/refresh")
        Result.failure(e)
    }

    private suspend fun writeAudit(action: String, target: String) {
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        db.collection("audit_logs").document(id).set(
            mapOf(
                "adminId" to requireUid(),
                "action" to action.take(120),
                "target" to target.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun seedStarterCatalog(): Result<Unit> = try {
        val uid = requireUid()
        val batch = db.batch()
        CatalogSeedData.starterArtists.forEach { artist ->
            batch.set(
                db.collection("artists").document(artist.id),
                mapOf(
                    "name" to artist.name,
                    "bio" to artist.bio,
                    "country" to artist.country,
                    "genre" to artist.genre,
                    "coverKey" to artist.coverKey,
                    "verified" to artist.verified,
                    "followersCount" to artist.followersCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        CatalogSeedData.starterAlbums.forEach { album ->
            batch.set(
                db.collection("albums").document(album.id),
                mapOf(
                    "title" to album.title,
                    "artistId" to album.artistId,
                    "artistName" to album.artistName,
                    "coverKey" to album.coverKey,
                    "country" to album.country,
                    "genre" to album.genre,
                    "releaseYear" to album.releaseYear,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        CatalogSeedData.starterTracks.forEach { t ->
            batch.set(
                db.collection("tracks").document(t.id),
                mapOf(
                    "title" to t.title,
                    "artistId" to t.artistId,
                    "artistName" to t.artistName,
                    "albumId" to t.albumId,
                    "albumTitle" to t.albumTitle,
                    "country" to t.country,
                    "genre" to t.genre,
                    "mood" to t.mood,
                    "mediaType" to t.mediaType,
                    "durationSec" to t.durationSec,
                    "coverKey" to t.coverKey,
                    "audioUrl" to t.audioUrl,
                    "rightsHolder" to t.rightsHolder,
                    "licenseStatus" to t.licenseStatus,
                    "downloadAllowed" to t.downloadAllowed,
                    "published" to true,
                    "playCount" to t.playCount,
                    "trendScore" to t.trendScore,
                    "accentHex" to t.accentHex,
                    "releaseYear" to t.releaseYear,
                    "lyricsText" to t.lyricsText,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        CatalogSeedData.starterPlaylists.forEach { pl ->
            batch.set(
                db.collection("playlists").document(pl.id),
                mapOf(
                    "title" to pl.title,
                    "description" to pl.description,
                    "ownerId" to uid,
                    "ownerName" to "Gentle Music",
                    "memberUids" to listOf(uid),
                    "official" to true,
                    "collaborative" to false,
                    "mood" to pl.mood,
                    "coverKey" to pl.coverKey,
                    "trackIds" to pl.trackIds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        val ad = CatalogSeedData.starterAd
        batch.set(
            db.collection("ads").document(ad.id),
            mapOf(
                "title" to ad.title,
                "advertiserName" to ad.advertiserName,
                "adType" to ad.adType,
                "mediaUrl" to ad.mediaUrl,
                "targetUrl" to ad.targetUrl,
                "budgetEgp" to ad.budgetEgp,
                "startDate" to ad.startDate,
                "endDate" to ad.endDate,
                "impressions" to ad.impressions,
                "clicks" to ad.clicks,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("app_config").document("settings"),
            mapOf(
                "maintenanceMode" to false,
                "adIntervalSongs" to 3L,
                "weeklyPriceEgp" to 29L,
                "monthlyPriceEgp" to 79L,
                "yearlyPriceEgp" to 699L,
                "instapayHandle" to "gentlemusic@instapay (يُعدّل من لوحة الأدمن)",
                "cashInstructions" to "تواصل مع الإدارة لتأكيد الدفع النقدي واستلام رقم العملية.",
                "announcementBanner" to "أهلاً بك في GENTLE MUSIC — استمع للمحتوى المرخّص بجودة عالية.",
                "primaryColorHex" to "#A855F7",
                "appVersion" to "1.0.0",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        writeAudit("seed_starter_catalog", "catalog")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seed")
        Result.failure(e)
    }

    suspend fun saveTrack(track: Track): Result<Unit> = try {
        val uid = requireUid()
        val allowedLicenses = setOf("licensed", "creative_commons", "public_domain", "demo_synth")
        val cleanUrl = track.audioUrl.trim().take(800)
        val cleanRights = track.rightsHolder.trim().take(120)
        require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("local://synth/")) {
            "رابط الصوت يجب أن يكون HTTPS مرخّصًا أو local://synth/"
        }
        require(cleanRights.isNotEmpty()) {
            "يجب إدخال صاحب الحقوق / جهة الترخيص قبل الحفظ"
        }
        if (track.published) {
            require(track.licenseStatus in allowedLicenses) {
                "لا يمكن نشر أي أغنية قبل الحصول على ترخيص معتمد (licensed / creative_commons / public_domain / demo_synth)"
            }
        }
        val id = track.id.ifBlank { "trk_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
        val payload = mutableMapOf<String, Any>(
            "title" to track.title.trim().take(120),
            "artistName" to track.artistName.trim().take(100),
            "albumTitle" to track.albumTitle.trim().take(120),
            "country" to track.country.trim().take(60),
            "genre" to track.genre.trim().take(60),
            "mood" to track.mood.trim().take(40),
            "mediaType" to track.mediaType,
            "durationSec" to track.durationSec.coerceIn(1L, 86400L),
            "coverUrl" to track.coverUrl.trim().take(600),
            "coverKey" to track.coverKey.ifBlank { "midnight" },
            "audioUrl" to cleanUrl,
            "rightsHolder" to cleanRights,
            "licenseStatus" to track.licenseStatus,
            "downloadAllowed" to track.downloadAllowed,
            "published" to track.published,
            "playCount" to track.playCount.coerceAtLeast(0L),
            "trendScore" to track.trendScore.coerceAtLeast(0L),
            "accentHex" to track.accentHex.ifBlank { "#A855F7" },
            "releaseYear" to track.releaseYear.coerceIn(1900L, 2100L),
            "lyricsText" to track.lyricsText.take(12000),
            "createdBy" to uid,
            "createdAt" to (track.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("tracks").document(id).set(payload).await()
        writeAudit("save_track", id)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "tracks/${track.id}")
        Result.failure(e)
    }

    suspend fun deleteTrack(trackId: String): Result<Unit> = try {
        requireUid()
        db.collection("tracks").document(trackId).delete().await()
        writeAudit("delete_track", trackId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "tracks/$trackId")
        Result.failure(e)
    }

    suspend fun bulkImportLicensedTracksJson(jsonText: String): Result<Int> = try {
        val uid = requireUid()
        val array = JSONArray(jsonText)
        val batch = db.batch()
        var imported = 0
        val allowedLicenses = setOf("licensed", "creative_commons", "public_domain", "demo_synth")
        for (i in 0 until minOf(array.length(), 100)) {
            val obj = array.getJSONObject(i)
            val title = obj.optString("title").trim()
            val artist = obj.optString("artistName").trim()
            val audioUrl = obj.optString("audioUrl").trim()
            val rightsHolder = obj.optString("rightsHolder").trim()
            val licenseStatus = obj.optString("licenseStatus", "pending").trim()
            val safeUrl = audioUrl.startsWith("https://") || audioUrl.startsWith("local://synth/")
            if (title.isEmpty() || artist.isEmpty() || !safeUrl || rightsHolder.isEmpty()) continue
            val canPublish = obj.optBoolean("published", false) && licenseStatus in allowedLicenses
            val id = "imp_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            batch.set(
                db.collection("tracks").document(id),
                mapOf(
                    "title" to title.take(120),
                    "artistName" to artist.take(100),
                    "albumTitle" to obj.optString("albumTitle").take(120),
                    "country" to obj.optString("country", "Egypt").take(60),
                    "genre" to obj.optString("genre", "Pop").take(60),
                    "mood" to obj.optString("mood", "Chill").take(40),
                    "mediaType" to obj.optString("mediaType", "song"),
                    "durationSec" to obj.optLong("durationSec", 180L),
                    "coverKey" to obj.optString("coverKey", "egypt"),
                    "coverUrl" to obj.optString("coverUrl", ""),
                    "audioUrl" to audioUrl.take(800),
                    "rightsHolder" to rightsHolder.take(120),
                    "licenseStatus" to if (licenseStatus in allowedLicenses) licenseStatus else "pending",
                    "downloadAllowed" to obj.optBoolean("downloadAllowed", false),
                    "published" to canPublish,
                    "playCount" to 0L,
                    "trendScore" to 0L,
                    "accentHex" to obj.optString("accentHex", "#A855F7"),
                    "releaseYear" to obj.optLong("releaseYear", 2026L),
                    "lyricsText" to obj.optString("lyricsText", ""),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            imported++
        }
        if (imported > 0) {
            batch.commit().await()
            writeAudit("bulk_import_tracks", "$imported tracks")
        }
        Result.success(imported)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "tracks/bulk")
        Result.failure(e)
    }

    suspend fun reviewPaymentOrder(
        order: PaymentOrder,
        approve: Boolean,
        adminNote: String,
    ): Result<Unit> = try {
        requireUid()
        val status = if (approve) "approved" else "rejected"
        val batch = db.batch()
        batch.update(
            db.collection("payment_orders").document(order.id),
            mapOf(
                "status" to status,
                "adminNote" to adminNote.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (approve) {
            val days = when (order.planType) {
                "weekly" -> 7L
                "yearly" -> 365L
                else -> 30L
            }
            val expiry = Timestamp(Date(System.currentTimeMillis() + days * 86_400_000L))
            batch.update(
                db.collection("users").document(order.userId),
                mapOf(
                    "premiumActive" to true,
                    "premiumPlan" to order.planType,
                    "premiumExpiresAt" to expiry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("public_profiles").document(order.userId),
                mapOf(
                    "premiumBadge" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        batch.set(
            db.collection("users").document(order.userId).collection("notifications").document(notifId),
            mapOf(
                "title" to if (approve) "تم تفعيل GENTLE PREMIUM!" else "تحديث طلب الدفع ${order.orderNumber}",
                "body" to if (approve) "تم تأكيد عملية الدفع (${order.orderNumber}) وتفعيل خطة ${order.planType}."
                else "تعذر قبول طلب الدفع (${order.orderNumber}): ${adminNote.ifBlank { "يرجى مراجعة رقم العملية." }}",
                "category" to "payment",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        writeAudit("payment_$status", order.orderNumber)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payment_orders/${order.id}")
        Result.failure(e)
    }

    suspend fun toggleUserSuspend(user: UserAccount): Result<Unit> = try {
        requireUid()
        db.collection("users").document(user.userId).update(
            mapOf("suspended" to !user.suspended, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(if (!user.suspended) "suspend_user" else "unsuspend_user", user.userId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
        Result.failure(e)
    }

    suspend fun toggleUserPremium(user: UserAccount): Result<Unit> = try {
        requireUid()
        val next = !user.premiumActive
        val batch = db.batch()
        batch.update(
            db.collection("users").document(user.userId),
            mapOf(
                "premiumActive" to next,
                "premiumPlan" to if (next) "monthly" else "free",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.update(
            db.collection("public_profiles").document(user.userId),
            mapOf("premiumBadge" to next, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        writeAudit(if (next) "grant_premium" else "revoke_premium", user.userId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
        Result.failure(e)
    }

    suspend fun setUserVerifiedArtist(uid: String, verified: Boolean): Result<Unit> = try {
        requireUid()
        db.collection("public_profiles").document(uid).update(
            mapOf(
                "accountType" to if (verified) "artist" else "user",
                "verified" to verified,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAudit(if (verified) "verify_artist" else "unverify_artist", uid)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
        Result.failure(e)
    }

    suspend fun setUserRole(uid: String, role: String): Result<Unit> = try {
        requireUid()
        db.collection("users").document(uid).update(
            mapOf("role" to role, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        if (role == "admin" || role == "moderator") {
            db.collection("admins").document(uid).set(
                mapOf("role" to role, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        } else if (role == "user") {
            try { db.collection("admins").document(uid).delete().await() } catch (_: Exception) {}
        }
        writeAudit("set_role_$role", uid)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    suspend fun saveAdCampaign(ad: AdCampaign): Result<Unit> = try {
        requireUid()
        val id = ad.id.ifBlank { "ad_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
        db.collection("ads").document(id).set(
            mapOf(
                "title" to ad.title.trim().take(100),
                "advertiserName" to ad.advertiserName.trim().take(100),
                "adType" to ad.adType,
                "mediaUrl" to ad.mediaUrl.trim().take(800),
                "targetUrl" to ad.targetUrl.trim().take(600),
                "budgetEgp" to ad.budgetEgp.coerceAtLeast(0L),
                "startDate" to ad.startDate.take(30),
                "endDate" to ad.endDate.take(30),
                "impressions" to ad.impressions.coerceAtLeast(0L),
                "clicks" to ad.clicks.coerceAtLeast(0L),
                "active" to ad.active,
                "createdAt" to (ad.createdAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAudit("save_ad", id)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "ads/${ad.id}")
        Result.failure(e)
    }

    suspend fun resolveReport(reportId: String, status: String): Result<Unit> = try {
        requireUid()
        db.collection("reports").document(reportId).update(
            mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit("report_$status", reportId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
        Result.failure(e)
    }

    suspend fun saveAppConfig(config: AppConfig): Result<Unit> = try {
        requireUid()
        db.collection("app_config").document("settings").set(
            mapOf(
                "maintenanceMode" to config.maintenanceMode,
                "adIntervalSongs" to config.adIntervalSongs.coerceIn(1L, 50L),
                "weeklyPriceEgp" to config.weeklyPriceEgp.coerceAtLeast(1L),
                "monthlyPriceEgp" to config.monthlyPriceEgp.coerceAtLeast(1L),
                "yearlyPriceEgp" to config.yearlyPriceEgp.coerceAtLeast(1L),
                "instapayHandle" to config.instapayHandle.take(200),
                "cashInstructions" to config.cashInstructions.take(500),
                "announcementBanner" to config.announcementBanner.take(400),
                "primaryColorHex" to config.primaryColorHex.take(20),
                "privacyPolicyAr" to config.privacyPolicyAr.take(2000),
                "termsAr" to config.termsAr.take(2000),
                "appVersion" to config.appVersion.take(30),
                "homeSectionOrder" to config.homeSectionOrder,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAudit("update_app_config", "settings")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "app_config/settings")
        Result.failure(e)
    }

    suspend fun sendBroadcastNotification(users: List<UserAccount>, title: String, body: String): Result<Int> = try {
        requireUid()
        var count = 0
        val batch = db.batch()
        users.take(100).forEach { user ->
            val nid = "bc_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            batch.set(
                db.collection("users").document(user.userId).collection("notifications").document(nid),
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(500),
                    "category" to "broadcast",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            count++
        }
        batch.commit().await()
        writeAudit("broadcast_notification", "$count users")
        Result.success(count)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "notifications/broadcast")
        Result.failure(e)
    }
}
