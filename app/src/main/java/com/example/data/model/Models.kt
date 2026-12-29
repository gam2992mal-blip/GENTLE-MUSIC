package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = "user",
    val premiumActive: Boolean = false,
    val premiumPlan: String = "free",
    val premiumExpiresAt: Timestamp? = null,
    val suspended: Boolean = false,
    val preferredLanguage: String = "ar",
    val darkMode: Boolean = true,
    val themePreset: String = "royal_violet",
    val audioQuality: String = "high",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isAdminRole: Boolean
        get() = role == "owner" || role == "admin" || role == "moderator"
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val accountType: String = "user",
    val verified: Boolean = false,
    val premiumBadge: Boolean = false,
    val allowMessagesFrom: String = "everyone",
    val showOnlineStatus: Boolean = true,
    val showActivity: Boolean = true,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LyricLine(
    val timeMs: Long = 0L,
    val text: String = "",
)

@Keep
@IgnoreExtraProperties
data class Track(
    @DocumentId val id: String = "",
    val title: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val albumId: String = "",
    val albumTitle: String = "",
    val country: String = "Egypt",
    val genre: String = "Pop",
    val mood: String = "Chill",
    val mediaType: String = "song", // song | podcast | book
    val durationSec: Long = 180L,
    val coverUrl: String = "",
    val coverKey: String = "midnight", // egypt | midnight | podcast | hero
    val audioUrl: String = "",
    val rightsHolder: String = "",
    val licenseStatus: String = "demo_synth", // licensed | creative_commons | public_domain | demo_synth | pending
    val downloadAllowed: Boolean = true,
    val published: Boolean = true,
    val playCount: Long = 0L,
    val trendScore: Long = 0L,
    val accentHex: String = "#A855F7",
    val releaseYear: Long = 2026L,
    val lyricsText: String = "",
    val createdBy: String = "",
    val sourcePlatform: String = "", // spotify | archive_org | itunes | direct_audio | m3u | json_feed | local_synth
    val sourceUrl: String = "",
    val externalId: String = "",
    val playbackAllowed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedLyrics(): List<LyricLine> {
        if (lyricsText.isBlank()) return emptyList()
        return lyricsText.lines().mapNotNull { raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("[") && trimmed.contains("]")) {
                val endBracket = trimmed.indexOf(']')
                val timePart = trimmed.substring(1, endBracket)
                val textPart = trimmed.substring(endBracket + 1).trim()
                val parts = timePart.split(":")
                val ms = if (parts.size == 2) {
                    val m = parts[0].toLongOrNull() ?: 0L
                    val s = parts[1].toDoubleOrNull() ?: 0.0
                    (m * 60_000L) + (s * 1000L).toLong()
                } else 0L
                if (textPart.isNotEmpty()) LyricLine(ms, textPart) else null
            } else if (trimmed.isNotEmpty()) {
                LyricLine(0L, trimmed)
            } else null
        }.mapIndexed { idx, line ->
            if (line.timeMs == 0L && idx > 0) line.copy(timeMs = idx * 4_500L) else line
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Album(
    @DocumentId val id: String = "",
    val title: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val coverUrl: String = "",
    val coverKey: String = "egypt",
    val country: String = "Egypt",
    val genre: String = "Pop",
    val releaseYear: Long = 2026L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Artist(
    @DocumentId val id: String = "",
    val name: String = "",
    val bio: String = "",
    val country: String = "Egypt",
    val genre: String = "Pop",
    val avatarUrl: String = "",
    val coverKey: String = "egypt",
    val verified: Boolean = true,
    val followersCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Playlist(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val memberUids: List<String> = emptyList(),
    val official: Boolean = false,
    val collaborative: Boolean = false,
    val mood: String = "Mix",
    val coverKey: String = "midnight",
    val trackIds: List<String> = emptyList(),
    val sourceUrl: String = "",
    val sourcePlatform: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HistoryEntry(
    @DocumentId val id: String = "",
    val trackId: String = "",
    val title: String = "",
    val artistName: String = "",
    val coverKey: String = "midnight",
    val lastPositionMs: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FavoriteEntry(
    @DocumentId val id: String = "",
    val trackId: String = "",
    val title: String = "",
    val artistName: String = "",
    val coverKey: String = "midnight",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DownloadEntry(
    @DocumentId val id: String = "",
    val trackId: String = "",
    val title: String = "",
    val artistName: String = "",
    val localPath: String = "",
    val coverKey: String = "midnight",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
