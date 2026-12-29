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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.LocalGentleStrings
import com.example.core.tr
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Playlist
import com.example.data.model.Track
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import com.example.ui.components.GentleArtwork
import com.example.ui.components.TrackRowCard
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.RoseAlert

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<Playlist>,
    favoriteIds: Set<String>,
    currentTrackId: String?,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onCreatePlaylist: (String, String, Boolean) -> Unit,
    onOpenShareTrack: (Track) -> Unit,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    isPremium: Boolean = false,
    onDownloadTrack: (Track) -> Unit = {},
    onDeleteDownload: (Track) -> Unit = {},
    onOpenPremium: () -> Unit = {},
) {
    val strings = LocalGentleStrings.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") } // all | song | podcast | book | album | artist | playlist
    var selectedCountry by remember { mutableStateOf("All") }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    val countries = remember(tracks) {
        listOf("All") + tracks.map { it.country }.filter { it.isNotBlank() }.distinct()
    }

    val filteredTracks = remember(tracks, query, selectedCategory, selectedCountry, favoriteIds, downloadedIds) {
        tracks.filter { t ->
            val matchType = when (selectedCategory) {
                "song", "podcast", "book" -> t.mediaType == selectedCategory
                "fav" -> t.id in favoriteIds
                "downloads" -> t.id in downloadedIds
                else -> true
            }
            val matchCountry = selectedCategory == "downloads" || selectedCountry == "All" || t.country.equals(selectedCountry, true)
            val matchQ = query.isBlank() ||
                t.title.contains(query, true) ||
                t.artistName.contains(query, true) ||
                t.albumTitle.contains(query, true) ||
                t.genre.contains(query, true)
            matchType && matchCountry && matchQ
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
            Text(strings.navLibrary, style = MaterialTheme.typography.headlineMedium)
            Button(
                onClick = { showCreatePlaylist = true },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("create_playlist_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(tr("قائمة", "Playlist"))
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchHint) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("library_search_input"),
        )

        Spacer(Modifier.height(10.dp))

        val categories = listOf(
            "all" to tr("الكل", "All"),
            "downloads" to tr("التنزيلات", "Downloads"),
            "song" to strings.songs,
            "fav" to tr("المفضلة", "Favorites"),
            "podcast" to strings.podcasts,
            "book" to strings.books,
            "album" to strings.albums,
            "artist" to strings.artists,
            "playlist" to strings.playlists,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories, key = { it.first }) { (key, label) ->
                FilterChip(
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                    label = { Text(label) },
                )
            }
        }

        if (selectedCategory in listOf("all", "song", "podcast", "book")) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(countries, key = { "c_$it" }) { country ->
                    FilterChip(
                        selected = selectedCountry == country,
                        onClick = { selectedCountry = country },
                        label = { Text(if (country == "All") tr("كل الدول", "All") else country) },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (selectedCategory) {
                "album" -> items(albums.filter { query.isBlank() || it.title.contains(query, true) }, key = { it.id }) { album ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            val list = tracks.filter { it.albumId == album.id }.ifEmpty { tracks }
                            list.firstOrNull()?.let { onPlayTrack(it, list) }
                        },
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GentleArtwork(album.coverKey, album.coverUrl, album.title, Modifier.height(58.dp).width(58.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(album.title, style = MaterialTheme.typography.titleMedium)
                                Text("${album.artistName} • ${album.country} • ${album.releaseYear}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                "artist" -> items(artists.filter { query.isBlank() || it.name.contains(query, true) }, key = { it.id }) { artist ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            val list = tracks.filter { it.artistId == artist.id }.ifEmpty { tracks }
                            list.firstOrNull()?.let { onPlayTrack(it, list) }
                        },
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GentleArtwork(artist.coverKey, artist.avatarUrl, artist.name, Modifier.height(58.dp).width(58.dp), cornerRadius = 29.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(artist.name, style = MaterialTheme.typography.titleMedium)
                                Text("${artist.country} • ${artist.genre}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                "playlist" -> items(playlists, key = { it.id }) { pl ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            val list = pl.trackIds.mapNotNull { id -> tracks.find { it.id == id } }.ifEmpty { tracks }
                            list.firstOrNull()?.let { onPlayTrack(it, list) }
                        },
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GentleArtwork(pl.coverKey, null, pl.title, Modifier.height(56.dp).width(56.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${pl.trackIds.size} ${tr("مقطع", "tracks")} • ${if (pl.official) tr("رسمية", "Official") else pl.ownerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (pl.sourceUrl.isNotBlank()) {
                                IconButton(onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, pl.title)
                                        putExtra(Intent.EXTRA_TEXT, "${pl.title}\n${pl.sourceUrl}")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة القائمة"))
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share playlist link")
                                }
                            }
                        }
                    }
                }
                "downloads" -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isPremium) Color(0xFF14532D).copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    if (isPremium) Icons.Rounded.OfflinePin else Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isPremium) Color(0xFF22C55E) else GoldPremium,
                                    modifier = Modifier.size(30.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (isPremium) {
                                            tr("التنزيلات بدون إنترنت مفعّلة", "Offline Downloads Active")
                                        } else {
                                            tr("ميزة Gentle Premium", "Gentle Premium Feature")
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        if (isPremium) {
                                            tr("${filteredTracks.size} مقطع محفوظ للاستماع دون اتصال", "${filteredTracks.size} licensed tracks saved offline")
                                        } else {
                                            tr("اشترك في البريميوم لتنزيل الأغاني المرخّصة والاستماع إليها بدون إنترنت.", "Upgrade to Premium to download licensed songs for offline playback.")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!isPremium) {
                                    Button(
                                        onClick = onOpenPremium,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("downloads_upgrade_button"),
                                    ) {
                                        Text(tr("ترقية", "Upgrade"))
                                    }
                                }
                            }
                        }
                    }
                    if (filteredTracks.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 42.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Rounded.DownloadDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    tr("لا توجد أغاني منزّلة بعد", "No downloaded songs yet"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    tr("اضغط زر التنزيل بجانب أي مقطع مرخّص أو داخل المشغل الكامل لحفظه بدون إنترنت.", "Tap the download button on any licensed track or in the full player to save it offline."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(filteredTracks, key = { "dl_${it.id}" }) { track ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { onPlayTrack(track, filteredTracks) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GentleArtwork(track.coverKey, track.coverUrl, track.title, Modifier.size(54.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${track.artistName} • ${tr("جاهز بدون إنترنت", "Offline ready")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF22C55E),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteDownload(track) },
                                        modifier = Modifier.testTag("delete_download_${track.id}"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove download", tint = RoseAlert)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (filteredTracks.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    if (selectedCategory == "fav") Icons.Rounded.Favorite else Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.height(48.dp).width(48.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    tr("لا توجد مقاطع مطابقة حاليًا", "No matching tracks yet"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    tr("يمكن للمدير رفع المقاطع المرخّصة أو استيراد المكتبة من لوحة الأدمن.", "Admins can upload or bulk import licensed tracks in the Admin Panel."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(filteredTracks, key = { it.id }) { track ->
                            val isDl = track.id in downloadedIds
                            val isDlBusy = track.id in downloadingIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackRowCard(
                                    track = track,
                                    isPlayingNow = currentTrackId == track.id,
                                    onPlay = { onPlayTrack(track, filteredTracks) },
                                    onMore = { onOpenShareTrack(track) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (track.downloadAllowed && track.playbackAllowed && track.licenseStatus != "pending") {
                                    IconButton(
                                        onClick = {
                                            if (isDl) onDeleteDownload(track) else onDownloadTrack(track)
                                        },
                                        enabled = !isDlBusy,
                                        modifier = Modifier.testTag("library_download_${track.id}"),
                                    ) {
                                        if (isDlBusy) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                if (isDl) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                                                contentDescription = if (isDl) "Remove download" else "Download offline",
                                                tint = if (isDl) Color(0xFF22C55E) else if (isPremium) MaterialTheme.colorScheme.primary else GoldPremium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr(
                            "سياسة الحقوق: يعرض GENTLE MUSIC فقط المصادر المرخّصة أو العامة أو المحلية المصرح بها — ولا يقوم بسحب أو بث أغاني محمية دون ترخيص.",
                            "Copyright Policy: GENTLE MUSIC streams only licensed, public-domain, or authorized audio sources."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }

    if (showCreatePlaylist) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var collaborative by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text(tr("إنشاء قائمة تشغيل جديدة", "Create Playlist")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(tr("اسم القائمة", "Playlist name")) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(tr("الوصف", "Description")) },
                    )
                    FilterChip(
                        selected = collaborative,
                        onClick = { collaborative = !collaborative },
                        label = { Text(tr("قائمة مشتركة مع الأصدقاء", "Collaborative playlist")) },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreatePlaylist(title, desc, collaborative)
                            showCreatePlaylist = false
                        }
                    }
                ) { Text(tr("إنشاء", "Create")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text(tr("إلغاء", "Cancel")) }
            },
        )
    }
}
