package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.importer.ImportPreviewResult
import com.example.data.importer.LinkInspectionResult
import com.example.data.importer.MusicLinkImporter
import com.example.data.model.ImportLog
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert
import kotlinx.coroutines.launch

/**
 * Modular Arabic Admin page: «استيراد الموسيقى»
 * Supports live link inspection, metadata preview via official APIs (Spotify oEmbed/Web API,
 * iTunes Lookup, Internet Archive, M3U/M3U8, JSON feeds, direct HTTPS audio), duplicate detection,
 * license-gated library import, playlist refresh, native link sharing, and live import logs.
 */
fun LazyListScope.musicImportTabItems(
    existingTracks: List<Track>,
    importedPlaylists: List<Playlist>,
    importLogs: List<ImportLog>,
    onImportPreview: (
        preview: ImportPreviewResult,
        overrideRights: String,
        overrideLicense: String,
        confirmLicense: Boolean,
        publishNow: Boolean,
        onDone: (Result<Pair<Int, Int>>) -> Unit,
    ) -> Unit,
    onRefreshPlaylist: (Playlist, String, (Result<Pair<Int, Int>>) -> Unit) -> Unit,
    onLogBlockedInspection: (LinkInspectionResult) -> Unit,
) {
    item(key = "music_import_form") {
        MusicImportFormCard(
            existingTracks = existingTracks,
            onImportPreview = onImportPreview,
            onLogBlockedInspection = onLogBlockedInspection,
        )
    }

    if (importedPlaylists.isNotEmpty()) {
        item(key = "imported_playlists_header") {
            Text(
                text = "تحديث القوائم المستوردة (${importedPlaylists.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(importedPlaylists, key = { "imp_pl_${it.id}" }) { pl ->
            ImportedPlaylistRowCard(
                playlist = pl,
                onRefreshPlaylist = onRefreshPlaylist,
            )
        }
    }

    item(key = "import_logs_header") {
        Text(
            text = "سجل عمليات الاستيراد (${importLogs.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    if (importLogs.isEmpty()) {
        item(key = "import_logs_empty") {
            Text(
                text = "لا توجد عمليات استيراد مسجّلة بعد.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        items(importLogs.take(25), key = { "imp_log_${it.id}" }) { log ->
            ImportLogCard(log)
        }
    }
}

@Composable
private fun MusicImportFormCard(
    existingTracks: List<Track>,
    onImportPreview: (
        preview: ImportPreviewResult,
        overrideRights: String,
        overrideLicense: String,
        confirmLicense: Boolean,
        publishNow: Boolean,
        onDone: (Result<Pair<Int, Int>>) -> Unit,
    ) -> Unit,
    onLogBlockedInspection: (LinkInspectionResult) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var urlText by remember { mutableStateOf("") }
    var spotifyToken by remember { mutableStateOf("") }
    var showTokenField by remember { mutableStateOf(false) }

    var inspection by remember { mutableStateOf<LinkInspectionResult?>(null) }
    var preview by remember { mutableStateOf<ImportPreviewResult?>(null) }
    var isFetching by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var rightsOverride by remember { mutableStateOf("") }
    var licenseChoice by remember { mutableStateOf("creative_commons") }
    var licenseConfirmed by remember { mutableStateOf(false) }
    var publishNow by remember { mutableStateOf(false) }

    val existingExtIds = remember(existingTracks) {
        existingTracks.mapNotNull { it.externalId.lowercase().takeIf(String::isNotBlank) }.toSet()
    }
    val existingUrls = remember(existingTracks) {
        existingTracks.mapNotNull { it.sourceUrl.trim().lowercase().takeIf(String::isNotBlank) }.toSet()
    }
    val existingTitleKeys = remember(existingTracks) {
        existingTracks.map { "${it.title.trim().lowercase()}|${it.artistName.trim().lowercase()}" }.toSet()
    }

    fun shareUrl(url: String, title: String) {
        if (url.isBlank()) return
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "GENTLE MUSIC" })
            putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        }
        context.startActivity(Intent.createChooser(sendIntent, "مشاركة الرابط"))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("استيراد الموسيقى من الروابط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Spotify • Apple Music / iTunes • Internet Archive • M3U/M3U8 • JSON • HTTPS Audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        preview = null
                        statusFeedback = null
                    },
                    label = { Text("الصق رابط أغنية أو ألبوم أو قائمة تشغيل أو مطرب") },
                    placeholder = { Text("https://open.spotify.com/track/... أو https://archive.org/details/...") },
                    singleLine = true,
                    trailingIcon = {
                        if (urlText.isNotBlank()) {
                            IconButton(onClick = { shareUrl(urlText.trim(), "GENTLE MUSIC") }) {
                                Icon(Icons.Rounded.Share, contentDescription = "مشاركة الرابط")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("import_url_input"),
                )

                TextButton(onClick = { showTokenField = !showTokenField }) {
                    Text(
                        if (showTokenField) "إخفاء رمز Spotify API المؤقت"
                        else "اختياري: إدخال رمز Spotify OAuth مؤقت لجلب قائمة الأغاني كاملة"
                    )
                }
                if (showTokenField) {
                    OutlinedTextField(
                        value = spotifyToken,
                        onValueChange = { spotifyToken = it },
                        label = { Text("Spotify Bearer Token (في الذاكرة فقط — لا يُحفظ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val res = MusicLinkImporter.inspectUrl(urlText)
                            inspection = res
                            preview = null
                            statusFeedback = null
                            if (res.blockedForCopyright) {
                                onLogBlockedInspection(res)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("import_inspect_button"),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فحص الرابط")
                    }

                    Button(
                        onClick = {
                            val res = MusicLinkImporter.inspectUrl(urlText)
                            inspection = res
                            statusFeedback = null
                            if (!res.supported) {
                                if (res.blockedForCopyright) onLogBlockedInspection(res)
                                statusFeedback = false to res.messageAr
                                return@Button
                            }
                            isFetching = true
                            scope.launch {
                                MusicLinkImporter.fetchPreview(urlText, spotifyToken)
                                    .onSuccess { p ->
                                        val markedTracks = p.tracks.map { tp ->
                                            val isDup = (tp.externalId.isNotBlank() && tp.externalId.lowercase() in existingExtIds) ||
                                                (tp.sourceUrl.isNotBlank() && tp.sourceUrl.trim().lowercase() in existingUrls) ||
                                                ("${tp.title.trim().lowercase()}|${tp.artistName.trim().lowercase()}" in existingTitleKeys)
                                            tp.copy(isDuplicate = isDup)
                                        }
                                        preview = p.copy(tracks = markedTracks)
                                        rightsOverride = p.tracks.firstOrNull()?.rightsHolder.orEmpty()
                                        licenseChoice = p.tracks.firstOrNull()?.detectedLicense?.takeIf { it != "pending" } ?: "licensed"
                                        publishNow = false
                                        licenseConfirmed = false
                                    }
                                    .onFailure { err ->
                                        statusFeedback = false to (err.localizedMessage ?: "تعذر معاينة الرابط")
                                    }
                                isFetching = false
                            }
                        },
                        enabled = !isFetching && urlText.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("import_preview_button"),
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("معاينة المحتوى")
                        }
                    }
                }
            }
        }

        // Inspection Status Card
        inspection?.let { info ->
            val accent = when {
                info.blockedForCopyright -> RoseAlert
                info.supported -> EmeraldLive
                else -> GoldPremium
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = when {
                                info.blockedForCopyright -> Icons.Rounded.Block
                                info.supported -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.Warning
                            },
                            contentDescription = null,
                            tint = accent,
                        )
                        Text(
                            text = "${info.platformLabelAr} • ${info.contentType.labelAr}",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(info.messageAr, style = MaterialTheme.typography.bodySmall)
                    Text(info.playbackNoteAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Preview & Confirm Import Card
        preview?.let { p ->
            val dupCount = p.tracks.count { it.isDuplicate }
            val newCount = p.tracks.size - dupCount

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (p.coverUrl.isNotBlank()) {
                            AsyncImage(
                                model = p.coverUrl,
                                contentDescription = p.collectionTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(p.collectionTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(p.collectionArtist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "العدد: ${p.tracks.size} • جديد: $newCount • مكرر: $dupCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { shareUrl(p.inspection.normalizedUrl, p.collectionTitle) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "مشاركة الرابط")
                        }
                    }

                    Text(p.noteAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    p.tracks.take(10).forEach { tp ->
                        val durStr = if (tp.durationSec > 0) "${tp.durationSec / 60}:${(tp.durationSec % 60).toString().padStart(2, '0')}" else "--:--"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tp.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${tp.artistName} • $durStr • ${if (tp.playbackAllowed) "بث مسموح" else "مرجع خارجي فقط"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tp.playbackAllowed) EmeraldLive else GoldPremium,
                                )
                            }
                            if (tp.isDuplicate) {
                                Text("مكرر", style = MaterialTheme.typography.labelSmall, color = RoseAlert)
                            }
                        }
                    }
                    if (p.tracks.size > 10) {
                        Text("+ ${p.tracks.size - 10} مقاطع إضافية...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    OutlinedTextField(
                        value = rightsOverride,
                        onValueChange = { rightsOverride = it },
                        label = { Text("صاحب الحقوق / جهة الترخيص") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (p.canStreamInApp) {
                        Text("حالة الترخيص:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("licensed", "creative_commons", "public_domain", "demo_synth", "pending")) { st ->
                                FilterChip(
                                    selected = licenseChoice == st,
                                    onClick = {
                                        licenseChoice = st
                                        if (st == "pending") publishNow = false
                                    },
                                    label = { Text(st) },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = licenseConfirmed, onCheckedChange = { licenseConfirmed = it })
                            Text("أؤكد امتلاك الترخيص اللازم قبل النشر والتشغيل", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("نشر فوري للمستمعين", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = publishNow,
                                enabled = licenseChoice != "pending" && licenseConfirmed,
                                onCheckedChange = { publishNow = it },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            isImporting = true
                            statusFeedback = null
                            onImportPreview(p, rightsOverride, licenseChoice, licenseConfirmed, publishNow) { result ->
                                isImporting = false
                                result.onSuccess { (added, skipped) ->
                                    statusFeedback = true to "تمت إضافة $added مقطع إلى المكتبة وتخطّي $skipped مكرر."
                                    preview = null
                                }.onFailure { err ->
                                    statusFeedback = false to (err.localizedMessage ?: "تعذرت الإضافة إلى المكتبة")
                                }
                            }
                        },
                        enabled = !isImporting && newCount > 0,
                        modifier = Modifier.fillMaxWidth().testTag("import_add_library_button"),
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.AddCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (newCount > 0) "إضافة إلى المكتبة ($newCount)" else "كل المقاطع مضافة مسبقًا")
                        }
                    }
                }
            }
        }

        statusFeedback?.let { (ok, msg) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (ok) EmeraldLive else RoseAlert).copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) EmeraldLive else RoseAlert,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ImportedPlaylistRowCard(
    playlist: Playlist,
    onRefreshPlaylist: (Playlist, String, (Result<Pair<Int, Int>>) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var refreshing by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(playlist.title, style = MaterialTheme.typography.titleSmall)
                    Text("${playlist.sourcePlatform} • ${playlist.trackIds.size} مقطع", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${playlist.title}\n${playlist.sourceUrl}")
                    }
                    context.startActivity(Intent.createChooser(intent, "مشاركة القائمة"))
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة")
                }
                OutlinedButton(
                    enabled = !refreshing,
                    onClick = {
                        refreshing = true
                        onRefreshPlaylist(playlist, "") { res ->
                            refreshing = false
                            feedback = res.fold(
                                onSuccess = { (add, skip) -> "تم التحديث: +$add جديد • $skip مكرر" },
                                onFailure = { it.localizedMessage ?: "تعذر التحديث" },
                            )
                        }
                    },
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (refreshing) "..." else "تحديث")
                }
            }
            if (feedback != null) {
                Text(feedback ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ImportLogCard(log: ImportLog) {
    val badgeColor = when (log.status) {
        "success" -> EmeraldLive
        "blocked" -> RoseAlert
        "failed" -> RoseAlert
        else -> GoldPremium
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(log.title.ifBlank { log.sourcePlatform }, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Surface(shape = RoundedCornerShape(999.dp), color = badgeColor.copy(alpha = 0.16f)) {
                    Text(log.status, style = MaterialTheme.typography.labelSmall, color = badgeColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            Text("${log.sourcePlatform} • ${log.contentType} • +${log.addedCount} مضاف / ${log.skippedDuplicates} مكرر", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(log.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
