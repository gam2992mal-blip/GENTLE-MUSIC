package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdCampaign
import com.example.data.model.Album
import com.example.data.model.AppConfig
import com.example.data.model.Artist
import com.example.data.model.DownloadEntry
import com.example.data.model.FavoriteEntry
import com.example.data.model.HistoryEntry
import com.example.data.model.PaymentOrder
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MusicRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Sign in with Google required")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            handleFirestoreError(fe ?: error, op, path)
            throw error
        }

    fun observePublishedTracks(): Flow<List<Track>> {
        val publishedFlow = db.collection("tracks")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap -> snap.toObjects(Track::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        // Public preview of pending drafts is metadata-only: no audio URL is exposed.
        val pendingPreviewFlow = db.collection("tracks")
            .whereEqualTo("published", false)
            .whereEqualTo("licenseStatus", "pending")
            .whereEqualTo("audioUrl", "")
            .snapshots()
            .map { snap -> snap.toObjects(Track::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        return combine(publishedFlow, pendingPreviewFlow) { published, drafts ->
            (published + drafts).distinctBy { it.id }
        }.logFirestoreErrors(OperationType.LIST, "tracks")
    }

    fun observePublishedAlbums(): Flow<List<Album>> =
        db.collection("albums")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap -> snap.toObjects(Album::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "albums")

    fun observeArtists(): Flow<List<Artist>> =
        db.collection("artists")
            .snapshots()
            .map { snap -> snap.toObjects(Artist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "artists")

    fun observePlaylistsForUser(uid: String): Flow<List<Playlist>> {
        val officialFlow = db.collection("playlists")
            .whereEqualTo("official", true)
            .snapshots()
            .map { it.toObjects(Playlist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val userFlow = db.collection("playlists")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { it.toObjects(Playlist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        return combine(officialFlow, userFlow) { official, mine ->
            (official + mine).distinctBy { it.id }
        }.logFirestoreErrors(OperationType.LIST, "playlists")
    }

    fun observeFavorites(uid: String): Flow<List<FavoriteEntry>> =
        db.collection("users").document(uid).collection("favorites")
            .snapshots()
            .map { it.toObjects(FavoriteEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/favorites")

    fun observeHistory(uid: String): Flow<List<HistoryEntry>> =
        db.collection("users").document(uid).collection("history")
            .snapshots()
            .map { snap ->
                snap.toObjects(HistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.playedAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/history")

    fun observeDownloads(uid: String): Flow<List<DownloadEntry>> =
        db.collection("users").document(uid).collection("downloads")
            .snapshots()
            .map { it.toObjects(DownloadEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "users/$uid/downloads")

    fun observeActiveAds(): Flow<List<AdCampaign>> =
        db.collection("ads")
            .whereEqualTo("active", true)
            .snapshots()
            .map { it.toObjects(AdCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "ads")

    fun observeAppConfig(): Flow<AppConfig> =
        db.collection("app_config").document("settings")
            .snapshots()
            .map { snap ->
                snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppConfig()
            }
            .logFirestoreErrors(OperationType.GET, "app_config/settings")

    fun observeUserPayments(uid: String): Flow<List<PaymentOrder>> =
        db.collection("payment_orders")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "payment_orders")

    suspend fun toggleFavorite(track: Track, isCurrentlyFav: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("favorites").document(track.id)
        if (isCurrentlyFav) {
            ref.delete().await()
        } else {
            ref.set(
                mapOf(
                    "trackId" to track.id,
                    "title" to track.title.take(120),
                    "artistName" to track.artistName.take(100),
                    "coverKey" to track.coverKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "favorites/${track.id}")
        Result.failure(e)
    }

    suspend fun recordHistory(track: Track, positionMs: Long = 0L): Result<Unit> = try {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("history").document(track.id)
        ref.set(
            mapOf(
                "trackId" to track.id,
                "title" to track.title.take(120),
                "artistName" to track.artistName.take(100),
                "coverKey" to track.coverKey,
                "lastPositionMs" to positionMs.coerceAtLeast(0L),
                "playedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "history/${track.id}")
        Result.failure(e)
    }

    suspend fun incrementPlayCount(trackId: String): Result<Unit> = try {
        requireUid()
        val ref = db.collection("tracks").document(trackId)
        val snap = ref.get().await()
        if (snap.exists()) {
            val plays = (snap.getLong("playCount") ?: 0L) + 1L
            val trend = (snap.getLong("trendScore") ?: 0L) + 1L
            ref.update(
                mapOf(
                    "playCount" to plays,
                    "trendScore" to trend,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tracks/$trackId")
        Result.failure(e)
    }

    suspend fun saveDownloadRecord(track: Track, localPath: String): Result<Unit> = try {
        val uid = requireUid()
        db.collection("users").document(uid).collection("downloads").document(track.id)
            .set(
                mapOf(
                    "trackId" to track.id,
                    "title" to track.title.take(120),
                    "artistName" to track.artistName.take(100),
                    "localPath" to localPath,
                    "coverKey" to track.coverKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "downloads/${track.id}")
        Result.failure(e)
    }

    suspend fun deleteDownloadRecord(trackId: String): Result<Unit> = try {
        val uid = requireUid()
        db.collection("users").document(uid).collection("downloads").document(trackId)
            .delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "downloads/$trackId")
        Result.failure(e)
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        ownerName: String,
        trackIds: List<String> = emptyList(),
        collaborative: Boolean = false,
        mood: String = "Mix",
        extraMemberUids: List<String> = emptyList(),
    ): Result<String> = try {
        val uid = requireUid()
        val id = "pl_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val members = (listOf(uid) + extraMemberUids).distinct().take(50)
        db.collection("playlists").document(id).set(
            mapOf(
                "title" to title.trim().take(100),
                "description" to description.trim().take(300),
                "ownerId" to uid,
                "ownerName" to ownerName.take(80),
                "memberUids" to members,
                "official" to false,
                "collaborative" to collaborative,
                "mood" to mood.take(40),
                "coverKey" to "midnight",
                "trackIds" to trackIds.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "playlists")
        Result.failure(e)
    }

    suspend fun addTrackToPlaylist(playlist: Playlist, trackId: String): Result<Unit> = try {
        requireUid()
        val updated = (playlist.trackIds + trackId).distinct().take(200)
        db.collection("playlists").document(playlist.id).update(
            mapOf(
                "trackIds" to updated,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "playlists/${playlist.id}")
        Result.failure(e)
    }

    suspend fun submitAdMetric(adId: String, clicked: Boolean): Result<Unit> = try {
        requireUid()
        val ref = db.collection("ads").document(adId)
        val snap = ref.get().await()
        if (snap.exists()) {
            val field = if (clicked) "clicks" else "impressions"
            val next = (snap.getLong(field) ?: 0L) + 1L
            ref.update(mapOf(field to next, "updatedAt" to FieldValue.serverTimestamp())).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "ads/$adId")
        Result.failure(e)
    }

    suspend fun submitPaymentOrder(
        userEmail: String,
        planType: String,
        amountEgp: Long,
        paymentMethod: String,
        referenceNumber: String,
        note: String,
    ): Result<String> = try {
        val uid = requireUid()
        val cleanRef = referenceNumber.trim()
        require(cleanRef.length >= 4) { "رقم العملية يجب أن لا يقل عن 4 أحرف" }
        val refKey = cleanRef.lowercase().replace(Regex("[^a-z0-9]"), "_").take(80)
        val lockRef = db.collection("payment_refs").document(refKey)
        val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val orderNumber = "GM-${System.currentTimeMillis().toString().takeLast(6)}"
        val batch = db.batch()
        batch.set(
            lockRef,
            mapOf(
                "userId" to uid,
                "orderId" to orderId,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("payment_orders").document(orderId),
            mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(160),
                "orderNumber" to orderNumber,
                "planType" to planType,
                "amountEgp" to amountEgp,
                "paymentMethod" to paymentMethod,
                "referenceNumber" to cleanRef.take(80),
                "note" to note.trim().take(300),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(orderNumber)
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS
        ) {
            Result.failure(IllegalStateException("رقم العملية مستخدم من قبل، يرجى التأكد من الرقم"))
        } else {
            handleFirestoreError(e, OperationType.CREATE, "payment_orders")
            Result.failure(e)
        }
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payment_orders")
        Result.failure(e)
    }
}
