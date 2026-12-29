package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.PublicProfile
import com.example.data.model.Track
import com.example.ui.components.BadgeChip

@Composable
fun ChatListScreen(
    myUid: String,
    conversations: List<Conversation>,
    profiles: List<PublicProfile>,
    blockedIds: Set<String>,
    onOpenConversation: (Conversation) -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onCreateGroupChat: (String, List<PublicProfile>) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateGroup by remember { mutableStateOf(false) }

    val matchingUsers = remember(profiles, searchQuery, myUid, blockedIds) {
        profiles.filter {
            it.userId != myUid && it.userId !in blockedIds &&
                (searchQuery.isBlank() ||
                    it.displayName.contains(searchQuery, true) ||
                    it.username.contains(searchQuery, true))
        }
    }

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
            Text(tr("المحادثات", "Messages"), style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = { showCreateGroup = true }) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = "Create group", tint = MaterialTheme.colorScheme.primary)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(tr("ابحث بالاسم أو اسم المستخدم...", "Search name or @username...")) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        if (searchQuery.isNotBlank() || matchingUsers.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                tr("الأشخاص", "People"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(matchingUsers.take(12), key = { it.userId }) { profile ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onStartDirectChat(profile) },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    profile.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(profile.displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                if (profile.verified) BadgeChip(verified = true)
                            }
                            Text("@${profile.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (conversations.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    ) {
                        Text(
                            tr(
                                "لا توجد محادثات بعد. اضغط على أي مستخدم بالأعلى لبدء رسالة خاصة أو أنشئ جروب موسيقي!",
                                "No conversations yet. Tap a person above to start a chat or create a music group!"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            } else {
                items(conversations, key = { it.id }) { conv ->
                    val otherName = if (conv.groupChat) {
                        conv.groupTitle.ifBlank { tr("جروب موسيقي", "Music Group") }
                    } else {
                        conv.memberNames.entries.firstOrNull { it.key != myUid }?.value ?: tr("محادثة", "Chat")
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onOpenConversation(conv) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(otherName.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(otherName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (conv.requestStatus == "pending") {
                                        Text(tr("طلب مراسلة", "Request"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(
                                    conv.lastMessageText.ifBlank { tr("ابدأ المحادثة الآن...", "Say hello...") },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroup) {
        var title by remember { mutableStateOf("") }
        val selected = remember { mutableStateListOf<PublicProfile>() }
        AlertDialog(
            onDismissRequest = { showCreateGroup = false },
            title = { Text(tr("إنشاء جروب جديد", "Create Group Chat")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(tr("اسم الجروب", "Group name")) },
                        singleLine = true,
                    )
                    matchingUsers.take(6).forEach { p ->
                        val isSel = selected.any { it.userId == p.userId }
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                if (isSel) selected.removeAll { it.userId == p.userId }
                                else selected.add(p)
                            },
                            label = { Text(p.displayName) },
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onCreateGroupChat(title, selected.toList())
                        showCreateGroup = false
                    }
                }) { Text(tr("إنشاء", "Create")) }
            },
            dismissButton = { TextButton(onClick = { showCreateGroup = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}

@Composable
fun ChatThreadScreen(
    myUid: String,
    conversation: Conversation,
    messages: List<ChatMessage>,
    tracks: List<Track>,
    onBack: () -> Unit,
    onSendMessage: (String, Track?, ChatMessage?, Boolean) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onPinMessage: (ChatMessage) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onAcceptRequest: () -> Unit,
    onDeclineRequest: () -> Unit,
    onPlayTrackId: (String) -> Unit,
    onReport: (String, String) -> Unit,
    onBlockOther: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var showTrackPicker by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val otherUid = conversation.memberUids.firstOrNull { it != myUid } ?: ""
    val title = if (conversation.groupChat) {
        conversation.groupTitle
    } else {
        conversation.memberNames[otherUid] ?: tr("محادثة", "Chat")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    val othersTyping = conversation.typingUids.any { it != myUid }
                    Text(
                        text = if (othersTyping) tr("يكتب الآن...", "Typing...") else tr("محادثة محمية • GENTLE CHAT", "Private • GENTLE CHAT"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (othersTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showReportDialog = true }) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Report")
                }
                if (!conversation.groupChat && otherUid.isNotBlank()) {
                    IconButton(onClick = { onBlockOther(otherUid) }) {
                        Icon(Icons.Rounded.Block, contentDescription = "Block user")
                    }
                }
            }
        }

        // Message Request banner
        if (conversation.requestStatus == "pending" && conversation.createdBy != myUid) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(tr("طلب مراسلة جديد", "Message request"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Button(onClick = onAcceptRequest) { Text(tr("قبول", "Accept")) }
                    OutlinedButton(onClick = onDeclineRequest) { Text(tr("رفض", "Decline")) }
                }
            }
        }

        // Pinned message bar
        if (conversation.pinnedMessageText.isNotBlank()) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(conversation.pinnedMessageText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Messages List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == myUid
                val bubbleColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bubbleColor,
                        modifier = Modifier
                            .widthIn(max = 285.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { selectedMsg = msg },
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            if (conversation.groupChat && !isMine) {
                                Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (msg.replyToText.isNotBlank()) {
                                Surface(color = Color.Black.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                                    Text(msg.replyToText, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.85f), modifier = Modifier.padding(6.dp), maxLines = 1)
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                            if (msg.messageType == "track" && msg.trackId.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = 0.25f))
                                        .clickable { onPlayTrackId(msg.trackId) }
                                        .padding(8.dp),
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(6.dp))
                                    Text(msg.trackTitle.ifBlank { msg.text }, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play shared track", tint = Color.White)
                                }
                            } else {
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                if (msg.edited) Text(tr("معدّلة", "edited"), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                                if (msg.pinned) Icon(Icons.Rounded.PushPin, contentDescription = null, tint = textColor.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                                if (isMine) {
                                    val isRead = msg.readByUids.size > 1
                                    Icon(
                                        if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Check,
                                        contentDescription = if (isRead) "Read" else "Sent",
                                        tint = if (isRead) Color(0xFF7DD3FC) else textColor.copy(alpha = 0.75f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (msg.reactions.isNotEmpty()) {
                        Text(
                            msg.reactions.values.joinToString(" "),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Reply / Edit Strip
        if (replyTarget != null || editingMsg != null) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (editingMsg != null) tr("تعديل الرسالة...", "Editing message...") else tr("رد على: ${replyTarget?.text?.take(40)}", "Replying: ${replyTarget?.text?.take(40)}"),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { replyTarget = null; editingMsg = null; inputText = "" }) { Text("×") }
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { showTrackPicker = true }) {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = "Share track", tint = MaterialTheme.colorScheme.primary)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(tr("اكتب رسالتك...", "Write a message...")) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty()) {
                        val ed = editingMsg
                        if (ed != null) {
                            onEditMessage(ed.id, trimmed)
                            editingMsg = null
                        } else {
                            onSendMessage(trimmed, null, replyTarget, false)
                            replyTarget = null
                        }
                        inputText = ""
                    }
                },
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }

    // Message Actions Dialog
    selectedMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMsg = null },
            title = { Text(tr("خيارات الرسالة", "Message Actions")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("❤️", "🔥", "🎵", "👍", "😂").forEach { emoji ->
                            Text(
                                emoji,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.clickable { onReact(msg, emoji); selectedMsg = null },
                            )
                        }
                    }
                    TextButton(onClick = { replyTarget = msg; selectedMsg = null }) {
                        Icon(Icons.Rounded.Reply, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("رد", "Reply"))
                    }
                    TextButton(onClick = { onPinMessage(msg); selectedMsg = null }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("تثبيت / إلغاء", "Pin / Unpin"))
                    }
                    TextButton(onClick = { onSendMessage(msg.text, null, null, true); selectedMsg = null }) {
                        Icon(Icons.Rounded.Forward, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("إعادة توجيه", "Forward here"))
                    }
                    if (msg.senderId == myUid) {
                        TextButton(onClick = { editingMsg = msg; inputText = msg.text; selectedMsg = null }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("تعديل", "Edit"))
                        }
                        TextButton(onClick = { onDeleteMessage(msg.id); selectedMsg = null }) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("حذف", "Delete"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMsg = null }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    if (showTrackPicker) {
        AlertDialog(
            onDismissRequest = { showTrackPicker = false },
            title = { Text(tr("مشاركة أغنية في الشات", "Share a track")) },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tracks, key = { it.id }) { t ->
                        TextButton(
                            onClick = { onSendMessage(t.title, t, replyTarget, false); replyTarget = null; showTrackPicker = false },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("♪ ${t.title} — ${t.artistName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTrackPicker = false }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(tr("إبلاغ عن مخالفة", "Report Abuse")) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(tr("سبب الإبلاغ", "Reason")) },
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().length >= 3) {
                        onReport(if (conversation.groupChat) "group" else "user", conversation.id)
                        showReportDialog = false
                    }
                }) { Text(tr("إرسال", "Submit")) }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}
