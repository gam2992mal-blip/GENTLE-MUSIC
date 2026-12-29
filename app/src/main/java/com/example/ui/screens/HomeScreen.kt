package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalGentleStrings
import com.example.core.tr
import com.example.data.model.AdCampaign
import com.example.data.model.Album
import com.example.data.model.AppConfig
import com.example.data.model.Artist
import com.example.data.model.HistoryEntry
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.components.AdBannerCard
import com.example.ui.components.BadgeChip
import com.example.ui.components.GentleArtwork
import com.example.ui.components.GentleLogoMark
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrackRowCard
import com.example.ui.components.TrackSquareCard
import com.example.ui.theme.GoldPremium

@Composable
fun HomeScreen(
    displayName: String,
    isPremium: Boolean,
    isAdmin: Boolean,
    isGuest: Boolean,
    tracks: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<Playlist>,
    history: List<HistoryEntry>,
    ads: List<AdCampaign>,
    appConfig: AppConfig,
    currentTrackId: String?,
    onPlayTrack: (Track, List<Track>, Long) -> Unit,
    onOpenPremium: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSocial: () -> Unit,
    onAdClick: (AdCampaign) -> Unit,
    onSignInRequested: () -> Unit,
) {
    val strings = LocalGentleStrings.current

    val songsOnly = remember(tracks) { tracks.filter { it.mediaType == "song" } }
    val latest = remember(songsOnly) { songsOnly.sortedByDescending { it.releaseYear } }
    val egyptTop = remember(songsOnly) {
        songsOnly.filter { it.country.equals("Egypt", true) }.ifEmpty { songsOnly }
    }
    val arabicGlobal = remember(songsOnly) {
        songsOnly.filter { !it.country.equals("Egypt", true) }.ifEmpty { songsOnly }
    }
    val mostPlayed = remember(tracks) { tracks.sortedByDescending { it.playCount } }
    val trending = remember(tracks) { tracks.sortedByDescending { it.trendScore } }
    val continueTracks = remember(history, tracks) {
        history.mapNotNull { h -> tracks.find { it.id == h.trackId }?.let { it to h.lastPositionMs } }.take(6)
    }

    val orderedSections = remember(appConfig.homeSectionOrder) {
        appConfig.homeSectionOrder.ifEmpty {
            listOf("continue", "latest", "egypt", "arabic_global", "trending", "most_played", "albums", "artists", "daily")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GentleLogoMark(size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("مرحبًا، $displayName", "Welcome, $displayName"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "GENTLE MUSIC • جنتل ميوزك",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (isAdmin) {
                    IconButton(onClick = onOpenAdmin, modifier = Modifier.testTag("home_admin_button")) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Admin", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = onOpenSocial, modifier = Modifier.testTag("home_social_button")) {
                    Icon(Icons.Rounded.Notifications, contentDescription = "Social & Notifications")
                }
                IconButton(onClick = onOpenPremium, modifier = Modifier.testTag("home_premium_button")) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = "Premium", tint = GoldPremium)
                }
            }
        }

        // Guest Preview Banner
        if (isGuest) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("أنت في وضع الضيف", "Guest Preview Mode"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                tr("سجّل دخولك بحساب Google للمزامنة والشات والمفضلة.", "Sign in with Google for cloud sync, chat & favorites."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = onSignInRequested) {
                            Text(tr("دخول", "Sign in"))
                        }
                    }
                }
            }
        }

        // Admin Announcement Banner
        if (appConfig.announcementBanner.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = appConfig.announcementBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(188.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                    .clickable {
                        tracks.firstOrNull()?.let { onPlayTrack(it, tracks, 0L) }
                    },
            ) {
                val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_banner) else null
                AsyncImage(
                    model = R.drawable.img_hero_banner,
                    contentDescription = "Featured Mix Banner",
                    placeholder = preview,
                    error = painterResource(R.drawable.img_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.25f))
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "GENTLE MIX",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr("موسيقى مرخّصة\nتناسب مزاجك اليوم", "Licensed soundscapes\ncrafted for your mood"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Button(
                            onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks, 0L) } },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.testTag("hero_play_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.playAll)
                        }
                    }
                }
            }
        }

        // Sponsored Banner (hidden for Premium subscribers)
        if (!isPremium && ads.isNotEmpty()) {
            item {
                AdBannerCard(
                    ad = ads.first(),
                    onClick = { onAdClick(ads.first()) },
                )
            }
        }

        // Dynamic Admin-ordered Sections
        orderedSections.forEach { sectionKey ->
            when (sectionKey) {
                "continue" -> if (continueTracks.isNotEmpty()) {
                    item(key = "sec_continue") {
                        Spacer(Modifier.height(10.dp))
                        SectionHeader(strings.continueListening)
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            continueTracks.take(3).forEach { (track, posMs) ->
                                TrackRowCard(
                                    track = track,
                                    isPlayingNow = currentTrackId == track.id,
                                    onPlay = { onPlayTrack(track, tracks, posMs) },
                                )
                            }
                        }
                    }
                }
                "latest" -> if (latest.isNotEmpty()) {
                    item(key = "sec_latest") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.latestSongs, tr("المزيد", "More"), onOpenLibrary)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(latest.take(10), key = { "lat_${it.id}" }) { track ->
                                TrackSquareCard(track = track, onClick = { onPlayTrack(track, latest, 0L) })
                            }
                        }
                    }
                }
                "egypt" -> if (egyptTop.isNotEmpty()) {
                    item(key = "sec_egypt") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.topEgypt, tr("استماع", "Play"), { onPlayTrack(egyptTop.first(), egyptTop, 0L) })
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(egyptTop.take(10), key = { "eg_${it.id}" }) { track ->
                                TrackSquareCard(track = track, onClick = { onPlayTrack(track, egyptTop, 0L) })
                            }
                        }
                    }
                }
                "arabic_global" -> if (arabicGlobal.isNotEmpty()) {
                    item(key = "sec_global") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.topArabicGlobal)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(arabicGlobal.take(10), key = { "gl_${it.id}" }) { track ->
                                TrackSquareCard(track = track, onClick = { onPlayTrack(track, arabicGlobal, 0L) })
                            }
                        }
                    }
                }
                "trending" -> if (trending.isNotEmpty()) {
                    item(key = "sec_trending") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.trending)
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            trending.take(4).forEachIndexed { idx, track ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(34.dp),
                                    )
                                    TrackRowCard(
                                        track = track,
                                        isPlayingNow = currentTrackId == track.id,
                                        onPlay = { onPlayTrack(track, trending, 0L) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                "most_played" -> if (mostPlayed.isNotEmpty()) {
                    item(key = "sec_most") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.mostPlayed)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(mostPlayed.take(8), key = { "mp_${it.id}" }) { track ->
                                TrackSquareCard(track = track, onClick = { onPlayTrack(track, mostPlayed, 0L) })
                            }
                        }
                    }
                }
                "albums" -> if (albums.isNotEmpty()) {
                    item(key = "sec_albums") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.latestAlbums)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(albums, key = { it.id }) { album ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .width(156.dp)
                                        .clickable {
                                            val albumTracks = tracks.filter { it.albumId == album.id }.ifEmpty { tracks }
                                            albumTracks.firstOrNull()?.let { onPlayTrack(it, albumTracks, 0L) }
                                        },
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        GentleArtwork(
                                            coverKey = album.coverKey,
                                            coverUrl = album.coverUrl,
                                            contentDescription = album.title,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(126.dp),
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${album.artistName} • ${album.releaseYear}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
                "artists" -> if (artists.isNotEmpty()) {
                    item(key = "sec_artists") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.favoriteArtists)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(artists, key = { it.id }) { artist ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(96.dp)
                                        .clickable {
                                            val byArtist = tracks.filter { it.artistId == artist.id }.ifEmpty { tracks }
                                            byArtist.firstOrNull()?.let { onPlayTrack(it, byArtist, 0L) }
                                        },
                                ) {
                                    GentleArtwork(
                                        coverKey = artist.coverKey,
                                        coverUrl = artist.avatarUrl,
                                        contentDescription = artist.name,
                                        modifier = Modifier
                                            .size(82.dp)
                                            .clip(CircleShape),
                                        cornerRadius = 41.dp,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            artist.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (artist.verified) BadgeChip(verified = true)
                                    }
                                }
                            }
                        }
                    }
                }
                "daily" -> if (playlists.isNotEmpty()) {
                    item(key = "sec_daily") {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader(strings.dailyPlaylists)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(playlists, key = { it.id }) { pl ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .width(200.dp)
                                        .clickable {
                                            val plTracks = pl.trackIds.mapNotNull { id -> tracks.find { it.id == id } }.ifEmpty { tracks }
                                            plTracks.firstOrNull()?.let { onPlayTrack(it, plTracks, 0L) }
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GentleArtwork(
                                            coverKey = pl.coverKey,
                                            contentDescription = pl.title,
                                            modifier = Modifier.size(56.dp),
                                            cornerRadius = 12.dp,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${pl.trackIds.size} ${tr("مقطع", "tracks")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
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
}
