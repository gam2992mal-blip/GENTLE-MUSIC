package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.JamRoom
import com.example.data.model.ModerationReport
import com.example.data.model.PostComment
import com.example.data.model.PublicProfile
import com.example.data.model.SocialPost
import com.example.data.model.Track
import com.example.data.model.UserNotification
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Sign in required")

    private fun <T> Flow<T>.logErrors(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            handleFirestoreError(fe ?: error, op, path)
            throw error
        }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        db.collection("public_profiles").snapshots()
            .map { it.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logErrors(OperationType.LIST, "public_profiles")

    fun observePosts(): Flow<List<SocialPost>> =
        db.collection("posts").snapshots()
            .map { snap ->
                snap.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "posts")

    fun observeComments(postId: String): Flow<List<PostComment>> =
        db.collection("posts").document(postId).collection("comments").snapshots()
            .map { snap ->
                snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "posts/$postId/comments")

    fun observeJamRooms(): Flow<List<JamRoom>> =
        db.collection("jam_rooms").snapshots()
            .map { snap ->
                snap.toObjects(JamRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "jam_rooms")

    fun observeNotifications(uid: String): Flow<List<UserNotification>> =
        db.collection("users").document(uid).collection("notifications").snapshots()
            .map { snap ->
                snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "users/$uid/notifications")

    fun observeBlockedIds(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("blocks").snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .logErrors(OperationType.LIST, "users/$uid/blocks")

    fun observeFollowingIds(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("follows").snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .logErrors(OperationType.LIST, "users/$uid/follows")

    suspend fun createPost(
        author: PublicProfile,
        text: String,
        attachedTrack: Track? = null,
    ): Result<Unit> = try {
        val uid = requireUid()
        require(text.isNotBlank()) { "Post text required" }
        val id = "post_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val data = mutableMapOf<String, Any>(
            "authorId" to uid,
            "authorName" to author.displayName.ifBlank { "Gentle User" }.take(80),
            "authorVerified" to author.verified,
            "authorType" to author.accountType,
            "text" to text.trim().take(1000),
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (attachedTrack != null) {
            data["trackId"] = attachedTrack.id
            data["trackTitle"] = attachedTrack.title.take(120)
        }
        db.collection("posts").document(id).set(data).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "posts")
        Result.failure(e)
    }

    suspend fun toggleLike(post: SocialPost): Result<Unit> = try {
        val uid = requireUid()
        val postRef = db.collection("posts").document(post.id)
        val likeRef = postRef.collection("likes").document(uid)
        val exists = likeRef.get().await().exists()
        val batch = db.batch()
        if (exists) {
            batch.delete(likeRef)
            batch.update(
                postRef,
                mapOf(
                    "likesCount" to (post.likesCount - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        } else {
            batch.set(likeRef, mapOf("createdAt" to FieldValue.serverTimestamp()))
            batch.update(
                postRef,
                mapOf(
                    "likesCount" to post.likesCount + 1L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "posts/${post.id}/likes")
        Result.failure(e)
    }

    suspend fun addComment(post: SocialPost, authorName: String, text: String): Result<Unit> = try {
        val uid = requireUid()
        require(text.isNotBlank())
        val cid = "c_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val postRef = db.collection("posts").document(post.id)
        val batch = db.batch()
        batch.set(
            postRef.collection("comments").document(cid),
            mapOf(
                "authorId" to uid,
                "authorName" to authorName.take(80),
                "text" to text.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.update(
            postRef,
            mapOf(
                "commentsCount" to post.commentsCount + 1L,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "posts/${post.id}/comments")
        Result.failure(e)
    }

    suspend fun toggleFollow(targetId: String, targetType: String, currentlyFollowing: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("follows").document(targetId)
        if (currentlyFollowing) {
            ref.delete().await()
        } else {
            ref.set(
                mapOf(
                    "targetId" to targetId,
                    "targetType" to targetType,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "follows/$targetId")
        Result.failure(e)
    }

    suspend fun toggleFriend(friendId: String, add: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("friends").document(friendId)
        if (add) {
            ref.set(mapOf("friendId" to friendId, "createdAt" to FieldValue.serverTimestamp())).await()
        } else {
            ref.delete().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "friends/$friendId")
        Result.failure(e)
    }

    suspend fun toggleBlock(targetId: String, block: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("blocks").document(targetId)
        if (block) {
            ref.set(mapOf("blockedId" to targetId, "createdAt" to FieldValue.serverTimestamp())).await()
        } else {
            ref.delete().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "blocks/$targetId")
        Result.failure(e)
    }

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> = try {
        val uid = requireUid()
        require(reason.trim().length >= 3) { "Reason required" }
        val rid = "rep_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        db.collection("reports").document(rid).set(
            mapOf(
                "reporterId" to uid,
                "targetType" to targetType,
                "targetId" to targetId.take(128),
                "reason" to reason.trim().take(500),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    fun observeMyReports(uid: String): Flow<List<ModerationReport>> =
        db.collection("reports")
            .whereEqualTo("reporterId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logErrors(OperationType.LIST, "reports")

    suspend fun submitCopyrightReport(
        trackIdOrRef: String,
        trackTitle: String,
        rightsOwnerName: String,
        reason: String,
        evidenceUrl: String,
        contactInfo: String,
        goodFaithConfirmed: Boolean,
    ): Result<String> = try {
        val uid = requireUid()
        require(trackTitle.trim().isNotEmpty()) { "يرجى إدخال اسم الأغنية أو المحتوى" }
        require(rightsOwnerName.trim().length >= 2) { "يرجى إدخال اسم صاحب الحقوق" }
        require(reason.trim().length >= 10) { "يرجى توضيح تفاصيل الانتهاك (10 أحرف على الأقل)" }
        require(goodFaithConfirmed) { "يرجى تأكيد صحة البلاغ وحسن النية" }
        val cleanEvidence = evidenceUrl.trim()
        require(cleanEvidence.isEmpty() || cleanEvidence.startsWith("https://")) {
            "رابط الإثبات يجب أن يبدأ بـ https://"
        }
        val safeTargetId = trackIdOrRef.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .ifBlank { "manual_${UUID.randomUUID().toString().replace("-", "").take(8)}" }
            .take(128)
        val rid = "cpy_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        db.collection("reports").document(rid).set(
            mapOf(
                "reporterId" to uid,
                "targetType" to "copyright",
                "targetId" to safeTargetId,
                "trackTitle" to trackTitle.trim().take(160),
                "rightsOwnerName" to rightsOwnerName.trim().take(120),
                "reason" to reason.trim().take(1000),
                "evidenceUrl" to cleanEvidence.take(600),
                "contactInfo" to contactInfo.trim().take(160),
                "goodFaithConfirmed" to true,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(rid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    suspend fun createJamRoom(hostName: String, title: String, track: Track?): Result<String> = try {
        val uid = requireUid()
        val roomId = "jam_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        db.collection("jam_rooms").document(roomId).set(
            mapOf(
                "hostId" to uid,
                "hostName" to hostName.take(80),
                "title" to title.trim().take(100),
                "currentTrackId" to (track?.id ?: ""),
                "currentTrackTitle" to (track?.title ?: ""),
                "playing" to (track != null),
                "positionMs" to 0L,
                "memberUids" to listOf(uid),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(roomId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "jam_rooms")
        Result.failure(e)
    }

    suspend fun joinJamRoom(room: JamRoom): Result<Unit> = try {
        val uid = requireUid()
        val updated = (room.memberUids + uid).distinct().take(100)
        db.collection("jam_rooms").document(room.id).update(
            mapOf("memberUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "jam_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun syncJamPlayback(room: JamRoom, track: Track, playing: Boolean, positionMs: Long): Result<Unit> = try {
        requireUid()
        db.collection("jam_rooms").document(room.id).update(
            mapOf(
                "currentTrackId" to track.id,
                "currentTrackTitle" to track.title.take(120),
                "playing" to playing,
                "positionMs" to positionMs.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "jam_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> = try {
        db.collection("users").document(uid).collection("notifications").document(notifId)
            .update(mapOf("read" to true)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notifId")
        Result.failure(e)
    }
}
