package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.PublicProfile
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatRepository(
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

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                handleFirestoreError(fe ?: error, OperationType.LIST, "conversations")
                throw error
            }

    fun observeMessages(convId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(convId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                handleFirestoreError(fe ?: error, OperationType.LIST, "conversations/$convId/messages")
                throw error
            }

    suspend fun createOrGetDirectConversation(
        me: PublicProfile,
        other: PublicProfile,
    ): Result<String> = try {
        val uid = requireUid()
        if (other.allowMessagesFrom == "nobody") {
            return Result.failure(IllegalStateException("هذا المستخدم أغلق استقبال الرسائل الخاصة"))
        }
        val sorted = listOf(uid, other.userId).sorted()
        val convId = "dm_${sorted[0].take(16)}_${sorted[1].take(16)}"
        val ref = db.collection("conversations").document(convId)
        val exists = try {
            ref.get().await().exists()
        } catch (_: Exception) {
            false
        }
        if (!exists) {
            ref.set(
                mapOf(
                    "memberUids" to sorted,
                    "memberNames" to mapOf(uid to me.displayName, other.userId to other.displayName),
                    "groupChat" to false,
                    "groupTitle" to "",
                    "adminUids" to sorted,
                    "createdBy" to uid,
                    "requestStatus" to "pending",
                    "lastMessageText" to "",
                    "lastSenderId" to uid,
                    "pinnedMessageText" to "",
                    "typingUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(convId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations")
        Result.failure(e)
    }

    suspend fun createGroupConversation(
        me: PublicProfile,
        title: String,
        selectedMembers: List<PublicProfile>,
    ): Result<String> = try {
        val uid = requireUid()
        require(title.isNotBlank())
        val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val members = (listOf(uid) + selectedMembers.map { it.userId }).distinct().take(50)
        val names = buildMap {
            put(uid, me.displayName)
            selectedMembers.forEach { put(it.userId, it.displayName) }
        }
        db.collection("conversations").document(convId).set(
            mapOf(
                "memberUids" to members,
                "memberNames" to names,
                "groupChat" to true,
                "groupTitle" to title.trim().take(100),
                "adminUids" to listOf(uid),
                "createdBy" to uid,
                "requestStatus" to "accepted",
                "lastMessageText" to "تم إنشاء الجروب",
                "lastSenderId" to uid,
                "pinnedMessageText" to "",
                "typingUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(convId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations")
        Result.failure(e)
    }

    suspend fun updateRequestStatus(convId: String, status: String): Result<Unit> = try {
        requireUid()
        db.collection("conversations").document(convId).update(
            mapOf(
                "requestStatus" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
        Result.failure(e)
    }

    suspend fun sendMessage(
        conv: Conversation,
        senderName: String,
        text: String,
        messageType: String = "text",
        mediaUrl: String = "",
        sharedTrack: Track? = null,
        replyTo: ChatMessage? = null,
        forwarded: Boolean = false,
    ): Result<Unit> = try {
        val uid = requireUid()
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val convRef = db.collection("conversations").document(conv.id)
        val previewText = when {
            sharedTrack != null -> "♪ ${sharedTrack.title}"
            messageType == "voice" -> "رسالة صوتية"
            messageType == "image" -> "صورة"
            messageType == "video" -> "فيديو"
            messageType == "file" -> "ملف"
            else -> text.trim().take(200)
        }
        val payload = mapOf(
            "senderId" to uid,
            "senderName" to senderName.take(80),
            "memberUids" to conv.memberUids,
            "messageType" to if (sharedTrack != null) "track" else messageType,
            "text" to text.trim().take(2000),
            "mediaUrl" to mediaUrl.trim().take(800),
            "trackId" to (sharedTrack?.id ?: ""),
            "trackTitle" to (sharedTrack?.title?.take(120) ?: ""),
            "replyToId" to (replyTo?.id ?: ""),
            "replyToText" to (replyTo?.text?.take(120) ?: ""),
            "forwarded" to forwarded,
            "pinned" to false,
            "edited" to false,
            "deleted" to false,
            "reactions" to emptyMap<String, String>(),
            "readByUids" to listOf(uid),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val batch = db.batch()
        batch.set(convRef.collection("messages").document(msgId), payload)
        batch.update(
            convRef,
            mapOf(
                "lastMessageText" to previewText,
                "lastSenderId" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations/${conv.id}/messages")
        Result.failure(e)
    }

    suspend fun editMessage(convId: String, messageId: String, newText: String): Result<Unit> = try {
        requireUid()
        db.collection("conversations").document(convId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to newText.trim().take(2000),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(convId: String, messageId: String): Result<Unit> = try {
        requireUid()
        db.collection("conversations").document(convId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to "تم حذف هذه الرسالة",
                    "deleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
        Result.failure(e)
    }

    suspend fun pinMessage(convId: String, msg: ChatMessage): Result<Unit> = try {
        requireUid()
        val convRef = db.collection("conversations").document(convId)
        val batch = db.batch()
        batch.update(
            convRef.collection("messages").document(msg.id),
            mapOf("pinned" to !msg.pinned, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            convRef,
            mapOf(
                "pinnedMessageText" to if (!msg.pinned) msg.text.take(200) else "",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId/pin")
        Result.failure(e)
    }

    suspend fun reactToMessage(convId: String, msg: ChatMessage, emoji: String): Result<Unit> = try {
        val uid = requireUid()
        val updated = msg.reactions.toMutableMap()
        if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
        db.collection("conversations").document(convId).collection("messages").document(msg.id)
            .update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/${msg.id}/react")
        Result.failure(e)
    }

    suspend fun setTyping(conv: Conversation, isTyping: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val updated = if (isTyping) (conv.typingUids + uid).distinct() else conv.typingUids - uid
        db.collection("conversations").document(conv.id).update(
            mapOf(
                "typingUids" to updated.take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.success(Unit)
    }

    suspend fun markMessagesRead(convId: String, messages: List<ChatMessage>): Result<Unit> = try {
        val uid = requireUid()
        val unread = messages.filter { it.senderId != uid && uid !in it.readByUids }.take(15)
        if (unread.isEmpty()) return Result.success(Unit)
        val batch = db.batch()
        unread.forEach { msg ->
            val ref = db.collection("conversations").document(convId).collection("messages").document(msg.id)
            batch.update(
                ref,
                mapOf(
                    "readByUids" to (msg.readByUids + uid).distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.success(Unit)
    }
}
