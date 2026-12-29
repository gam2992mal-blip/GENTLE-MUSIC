package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.JamRoom
import com.example.data.model.SocialPost
import com.example.data.model.Track
import com.example.data.model.UserNotification
import com.example.ui.components.BadgeChip

@Composable
fun SocialFeedScreen(
    posts: List<SocialPost>,
    jamRooms: List<JamRoom>,
    notifications: List<UserNotification>,
    tracks: List<Track>,
    followingIds: Set<String>,
    onCreatePost: (String, Track?) -> Unit,
    onToggleLike: (SocialPost) -> Unit,
    onAddComment: (SocialPost, String) -> Unit,
    onFollowAuthor: (String, Boolean) -> Unit,
    onPlayTrackId: (String) -> Unit,
    onCreateJamRoom: (String, Track?) -> Unit,
    onJoinJamRoom: (JamRoom) -> Unit,
    onReportPost: (String, String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
) {
    var tab by remember { mutableStateOf("feed") } // feed | jam | notif
    var showNewPost by remember { mutableStateOf(false) }
    var showNewJam by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<SocialPost?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(tr("المجتمع والغرف", "Social & Jam"), style = MaterialTheme.typography.headlineMedium)
            Button(
                onClick = { if (tab == "jam") showNewJam = true else showNewPost = true },
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (tab == "jam") tr("غرفة", "Room") else tr("منشور", "Post"))
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = tab == "feed", onClick = { tab = "feed" }, label = { Text(tr("المنشورات", "Feed")) })
            FilterChip(selected = tab == "jam", onClick = { tab = "jam" }, label = { Text("Gentle Jam (${jamRooms.size})") })
            FilterChip(selected = tab == "notif", onClick = { tab = "notif" }, label = { Text(tr("الإشعارات", "Alerts")) })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                "jam" -> {
                    if (jamRooms.isEmpty()) {
                        item {
                            Text(
                                tr("لا توجد غرف استماع جماعي نشطة حاليًا. أنشئ غرفة Gentle Jam وادعُ أصدقاءك!", "No active Jam rooms. Create one and listen together!"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        items(jamRooms, key = { it.id }) { room ->
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(room.title, style = MaterialTheme.typography.titleMedium)
                                        Text("${room.hostName} • ${room.memberUids.size} ${tr("مستمع", "listeners")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (room.currentTrackTitle.isNotBlank()) {
                                            Text("♪ ${room.currentTrackTitle}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Button(onClick = { onJoinJamRoom(room) }) { Text(tr("انضم", "Join")) }
                                }
                            }
                        }
                    }
                }
                "notif" -> {
                    if (notifications.isEmpty()) {
                        item {
                            Text(tr("لا توجد إشعارات جديدة.", "No notifications yet."), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                        }
                    } else {
                        items(notifications, key = { it.id }) { n ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (n.read) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                onClick = { onMarkNotificationRead(n.id) },
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(n.title, style = MaterialTheme.typography.titleSmall)
                                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (posts.isEmpty()) {
                        item {
                            Text(tr("كن أول من يشارك ذوقه الموسيقي أو أغنيته المفضلة!", "Be the first to share your favorite track!"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                        }
                    } else {
                        items(posts, key = { it.id }) { post ->
                            val isFollowing = post.authorId in followingIds
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                                                if (post.authorVerified) BadgeChip(verified = true)
                                            }
                                            Text(if (post.authorType == "artist") tr("فنان", "Artist") else tr("مستمع", "Listener"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(onClick = { onFollowAuthor(post.authorId, isFollowing) }) {
                                            Text(if (isFollowing) tr("متابَع", "Following") else tr("متابعة", "Follow"))
                                        }
                                    }
                                    Text(post.text, style = MaterialTheme.typography.bodyLarge)
                                    if (post.trackId.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            onClick = { onPlayTrackId(post.trackId) },
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
                                                Spacer(Modifier.width(8.dp))
                                                Text(post.trackTitle.ifBlank { tr("تشغيل المقطع", "Play track") }, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onToggleLike(post) }) {
                                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = "Like")
                                        }
                                        Text("${post.likesCount}")
                                        Spacer(Modifier.width(12.dp))
                                        IconButton(onClick = { commentTarget = post }) {
                                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Comment")
                                        }
                                        Text("${post.commentsCount}")
                                        Spacer(Modifier.weight(1f))
                                        IconButton(onClick = { onReportPost(post.id, "محتوى مخالف") }) {
                                            Icon(Icons.Rounded.Flag, contentDescription = "Report")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPost) {
        var text by remember { mutableStateOf("") }
        var selectedTrack by remember { mutableStateOf<Track?>(null) }
        AlertDialog(
            onDismissRequest = { showNewPost = false },
            title = { Text(tr("نشر منشور جديد", "Create Post")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(tr("ماذا تسمع اليوم؟", "What are you listening to?")) }, minLines = 3)
                    tracks.take(4).forEach { t ->
                        FilterChip(
                            selected = selectedTrack?.id == t.id,
                            onClick = { selectedTrack = if (selectedTrack?.id == t.id) null else t },
                            label = { Text("♪ ${t.title}") },
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (text.isNotBlank()) { onCreatePost(text, selectedTrack); showNewPost = false }
                }) { Text(tr("نشر", "Post")) }
            },
            dismissButton = { TextButton(onClick = { showNewPost = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }

    if (showNewJam) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewJam = false },
            title = { Text(tr("إنشاء غرفة Gentle Jam", "Start Gentle Jam Room")) },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(tr("اسم الغرفة", "Room title")) }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) { onCreateJamRoom(title, tracks.firstOrNull()); showNewJam = false }
                }) { Text(tr("بدء الغرفة", "Start")) }
            },
            dismissButton = { TextButton(onClick = { showNewJam = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }

    commentTarget?.let { post ->
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { commentTarget = null },
            title = { Text(tr("إضافة تعليق", "Add Comment")) },
            text = {
                OutlinedTextField(value = commentText, onValueChange = { commentText = it }, label = { Text(tr("تعليقك...", "Write a comment...")) })
            },
            confirmButton = {
                Button(onClick = {
                    if (commentText.isNotBlank()) { onAddComment(post, commentText); commentTarget = null }
                }) { Text(tr("إرسال", "Send")) }
            },
            dismissButton = { TextButton(onClick = { commentTarget = null }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}
