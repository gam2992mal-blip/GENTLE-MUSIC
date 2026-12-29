package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.Track
import com.example.player.PlayerUiState
import com.example.player.RepeatModeState
import com.example.ui.components.AdBannerCard
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.GentleArtwork
import com.example.ui.components.ShareQrSheet
import com.example.ui.components.formatMs
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.parseColorHex

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    state: PlayerUiState,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    isPremium: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onPlayFromQueue: (Track) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetQuality: (String) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetEqBand: (Short, Short) -> Unit,
    onDismissAd: () -> Unit,
    onAdClick: (String) -> Unit,
    onReportCopyright: (Track) -> Unit = {},
    isDownloading: Boolean = false,
) {
    BackHandler(onBack = onClose)
    val track = state.currentTrack ?: run {
        onClose()
        return
    }
    val accent = parseColorHex(track.accentHex, MaterialTheme.colorScheme.primary)
    val lyrics = remember(track.id, track.lyricsText) { track.parsedLyrics() }

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.52f),
                        Color(0xFF140D1E),
                        ObsidianBlack,
                    )
                )
            )
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("player_close_button")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr("قيد التشغيل الآن", "NOW PLAYING"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        text = track.albumTitle.ifBlank { track.genre },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { showShare = true }, modifier = Modifier.testTag("player_share_button")) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share QR", tint = Color.White)
                }
            }

            if (state.activeAd != null && !isPremium) {
                AdBannerCard(
                    ad = state.activeAd,
                    onClick = { onAdClick(state.activeAd.id) },
                    onDismiss = onDismissAd,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Cover Art OR Synced Lyrics Panel
            if (!showLyrics) {
                GentleArtwork(
                    coverKey = track.coverKey,
                    coverUrl = track.coverUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(276.dp)
                        .clip(RoundedCornerShape(28.dp)),
                    cornerRadius = 28.dp,
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                ) {
                    if (lyrics.isEmpty()) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                tr("لا توجد كلمات متزامنة لهذا المقطع بعد", "No synced lyrics yet"),
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    } else {
                        val activeIdx = lyrics.indexOfLast { state.positionMs >= it.timeMs }.coerceAtLeast(0)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(lyrics) { idx, line ->
                                Text(
                                    text = line.text,
                                    style = if (idx == activeIdx) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal,
                                    color = if (idx == activeIdx) accent else Color.White.copy(alpha = 0.55f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSeek(line.timeMs) }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Title & Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.artistName} • ${track.rightsHolder}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onToggleFavorite(track) }, modifier = Modifier.testTag("player_favorite_button")) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) accent else Color.White,
                    )
                }
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Scrubber
            val maxDur = state.durationMs.coerceAtLeast(1000L).toFloat()
            Slider(
                value = state.positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1000L)).toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                Text(formatMs(state.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            }

            Spacer(Modifier.height(8.dp))

            // Primary Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) accent else Color.White.copy(alpha = 0.65f),
                    )
                }
                IconButton(onClick = { onSeekRelative(-10_000L) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White)
                }
                IconButton(onClick = onPrev) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier.size(72.dp),
                    onClick = onTogglePlay,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { onSeekRelative(10_000L) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode != RepeatModeState.OFF) accent else Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Utility Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics", tint = if (showLyrics) accent else Color.White)
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = "Queue", tint = Color.White)
                }
                IconButton(onClick = { showSleepDialog = true }) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = "Sleep timer",
                        tint = if (state.sleepTimerRemainingSec > 0) accent else Color.White,
                    )
                }
                IconButton(onClick = { showEq = true }) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = "Equalizer", tint = if (state.eqEnabled) accent else Color.White)
                }
                IconButton(
                    onClick = { onDownload(track) },
                    enabled = !isDownloading,
                    modifier = Modifier.testTag("player_download_button"),
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = accent,
                        )
                    } else {
                        Icon(
                            if (isDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                            contentDescription = if (isDownloaded) "Remove offline download" else "Download offline",
                            tint = when {
                                isDownloaded -> Color(0xFF22C55E)
                                !track.downloadAllowed || !track.playbackAllowed || track.licenseStatus == "pending" -> Color.White.copy(alpha = 0.35f)
                                isPremium -> Color.White
                                else -> GoldPremium
                            },
                        )
                    }
                }
                IconButton(
                    onClick = { onReportCopyright(track) },
                    modifier = Modifier.testTag("player_report_copyright_button"),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Report copyright", tint = Color.White.copy(alpha = 0.78f))
                }
                FilterChip(
                    selected = false,
                    onClick = { showQualityDialog = true },
                    label = { Text(state.audioQuality.uppercase(), color = Color.White, style = MaterialTheme.typography.labelSmall) },
                )
            }

            if (state.sleepTimerRemainingSec > 0) {
                Text(
                    text = tr(
                        "مؤقت النوم: ${state.sleepTimerRemainingSec / 60}د ${state.sleepTimerRemainingSec % 60}ث",
                        "Sleep timer: ${state.sleepTimerRemainingSec / 60}m ${state.sleepTimerRemainingSec % 60}s"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(onDismissRequest = { showQueue = false }, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(tr("قائمة الانتظار", "Up Next Queue"), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.queue) { _, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPlayFromQueue(item) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GentleArtwork(item.coverKey, item.coverUrl, item.title, Modifier.size(42.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = if (item.id == track.id) accent else MaterialTheme.colorScheme.onSurface)
                                Text(item.artistName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (item.id != track.id) {
                                TextButton(onClick = { onRemoveFromQueue(item.id) }) { Text(tr("إزالة", "Remove")) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Gentle Sleep") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 15, 30, 45, 60).forEach { mins ->
                        TextButton(
                            onClick = { onSetSleepTimer(mins); showSleepDialog = false },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (mins == 0) tr("إيقاف المؤقت", "Turn off") else tr("$mins دقيقة", "$mins minutes"))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text(tr("جودة الصوت", "Audio Quality")) },
            text = {
                Column {
                    listOf("normal" to "Normal (96 kbps)", "high" to "High (160 kbps)", "studio" to "Studio Lossless (PRO)").forEach { (q, label) ->
                        TextButton(
                            onClick = {
                                if (q != "studio" || isPremium) onSetQuality(q)
                                showQualityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQualityDialog = false }) { Text(tr("إغلاق", "Close")) } },
        )
    }

    if (showEq) {
        EqualizerSheet(
            supported = state.eqSupported,
            enabled = state.eqEnabled,
            bands = state.eqBands,
            onToggle = onToggleEq,
            onBandChange = onSetEqBand,
            onDismiss = { showEq = false },
        )
    }

    if (showShare) {
        ShareQrSheet(
            title = "${track.title} — ${track.artistName}",
            shareLink = "https://gentlemusic.app/track/${track.id}",
            onDismiss = { showShare = false },
        )
    }
}
