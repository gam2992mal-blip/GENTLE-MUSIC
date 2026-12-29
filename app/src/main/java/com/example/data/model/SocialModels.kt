package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorVerified: Boolean = false,
    val authorType: String = "user",
    val text: String = "",
    val trackId: String = "",
    val trackTitle: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val groupChat: Boolean = false,
    val groupTitle: String = "",
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val requestStatus: String = "pending", // pending | accepted | declined
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val pinnedMessageText: String = "",
    val typingUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "text", // text | track | voice | image | video | file
    val text: String = "",
    val mediaUrl: String = "",
    val trackId: String = "",
    val trackTitle: String = "",
    val replyToId: String = "",
    val replyToText: String = "",
    val forwarded: Boolean = false,
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class JamRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val currentTrackId: String = "",
    val currentTrackTitle: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "system",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
