package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.core.tr
import com.example.data.model.FavoriteEntry
import com.example.data.model.HistoryEntry
import com.example.data.model.Track
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrackRowCard
import com.example.ui.theme.GentleThemePreset
import com.example.ui.theme.parseColorHex

private data class SmartTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentHex: String,
)

@Composable
fun SmartFeaturesScreen(
    tracks: List<Track>,
    favorites: List<FavoriteEntry>,
    history: List<HistoryEntry>,
    crossfadeEnabled: Boolean,
    darkMode: Boolean,
    activePresetId: String,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectPreset: (GentleThemePreset) -> Unit,
    onOpenSleepTimer: (Int) -> Unit,
    onOpenJamRooms: () -> Unit,
    onCreateBlendPlaylist: () -> Unit,
) {
    var selectedMood by remember { mutableStateOf("All") }
    var activeYearSummary by remember { mutableStateOf(false) }

    val moods = listOf("All", "Chill", "Focus", "Energetic", "Romantic", "Sleep")
    val moodTracks = remember(tracks, selectedMood) {
        if (selectedMood == "All") tracks else tracks.filter { it.mood.equals(selectedMood, true) }.ifEmpty { tracks }
    }
    val podcasts = remember(tracks) { tracks.filter { it.mediaType == "podcast" } }
    val books = remember(tracks) { tracks.filter { it.mediaType == "book" } }
    val charts = remember(tracks) { tracks.sortedByDescending { it.playCount } }

    val smartTiles = listOf(
        SmartTile("mix", "Gentle Mix", tr("حسب ذوقك", "Your taste"), Icons.Rounded.AutoAwesome, "#A855F7"),
        SmartTile("radio", "Gentle Radio", tr("راديو مستمر", "Non-stop radio"), Icons.Rounded.Radio, "#8B5CF6"),
        SmartTile("discover", "Gentle Discover", tr("اكتشف جديد", "New gems"), Icons.Rounded.Explore, "#38BDF8"),
        SmartTile("daily", "Gentle Daily", tr("قائمة اليوم", "Daily pick"), Icons.Rounded.Today, "#D946EF"),
        SmartTile("charts", "Gentle Charts", tr("الأكثر استماعًا", "Top charts"), Icons.Rounded.Leaderboard, "#F59E0B"),
        SmartTile("year", "Gentle Year", tr("ملخصك السنوي", "Year recap"), Icons.Rounded.GraphicEq, "#EC4899"),
        SmartTile("blend", "Gentle Blend", tr("مع الأصدقاء", "Friends blend"), Icons.Rounded.Groups, "#10B981"),
        SmartTile("jam", "Gentle Jam", tr("استماع جماعي", "Live jam"), Icons.Rounded.Tune, "#6366F1"),
        SmartTile("podcasts", "Gentle Podcasts", tr("بودكاست مرخّص", "Podcasts"), Icons.Rounded.Podcasts, "#9333EA"),
        SmartTile("books", "Gentle Books", tr("كتب صوتية", "Audiobooks"), Icons.Rounded.Book, "#C026D3"),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        item {
            Text(
                text = tr("مميزات GENTLE الذكية", "Gentle Smart Hub"),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        // Smart Feature Grid (2 columns via rows)
        items(smartTiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { tile ->
                    val color = parseColorHex(tile.accentHex)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(92.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                when (tile.id) {
                                    "mix" -> tracks.shuffled().firstOrNull()?.let { onPlayTrack(it, tracks.shuffled()) }
                                    "radio" -> tracks.shuffled().firstOrNull()?.let { onPlayTrack(it, tracks.shuffled()) }
                                    "discover" -> tracks.sortedBy { it.playCount }.firstOrNull()?.let { onPlayTrack(it, tracks) }
                                    "daily" -> tracks.take(5).firstOrNull()?.let { onPlayTrack(it, tracks.take(5)) }
                                    "charts" -> charts.firstOrNull()?.let { onPlayTrack(it, charts) }
                                    "year" -> activeYearSummary = !activeYearSummary
                                    "blend" -> onCreateBlendPlaylist()
                                    "jam" -> onOpenJamRooms()
                                    "podcasts" -> podcasts.firstOrNull()?.let { onPlayTrack(it, podcasts) }
                                    "books" -> books.firstOrNull()?.let { onPlayTrack(it, books) }
                                }
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(listOf(color.copy(alpha = 0.25f), Color.Transparent))
                                )
                                .padding(14.dp),
                        ) {
                            Icon(tile.icon, contentDescription = tile.title, tint = color, modifier = Modifier.align(Alignment.TopEnd).size(26.dp))
                            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                Text(tile.title, style = MaterialTheme.typography.titleSmall)
                                Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Gentle Year Summary Card
        if (activeYearSummary) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Gentle Year 2026", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(
                                "استمعت إلى ${history.size} مقاطع، وحفظت ${favorites.size} في المفضلة. أبرز نوع لديك: ${tracks.firstOrNull()?.genre ?: "Ambient"}",
                                "You listened to ${history.size} tracks and saved ${favorites.size} favorites. Top genre: ${tracks.firstOrNull()?.genre ?: "Ambient"}"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // Gentle Mood Filter
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader("Gentle Mood")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(moods) { mood ->
                    FilterChip(
                        selected = selectedMood == mood,
                        onClick = { selectedMood = mood },
                        label = { Text(mood) },
                        leadingIcon = if (selectedMood == mood) {
                            { Icon(Icons.Rounded.Mood, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                moodTracks.take(3).forEach { t ->
                    TrackRowCard(track = t, onPlay = { onPlayTrack(t, moodTracks) })
                }
            }
        }

        // Gentle DJ + Gentle Sleep
        item {
            SectionHeader("Gentle DJ & Sleep")
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(tr("انتقالات Gentle DJ الناعمة", "Gentle DJ Smooth Crossfade"), style = MaterialTheme.typography.titleSmall)
                            Text(tr("دمج هادئ للصوت بين المقاطع", "Fade audio smoothly between tracks"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = crossfadeEnabled, onCheckedChange = onToggleCrossfade)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        listOf(15, 30, 60).forEach { m ->
                            Button(onClick = { onOpenSleepTimer(m) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                Text("${m}m")
                            }
                        }
                    }
                }
            }
        }

        // Gentle Themes
        item {
            Spacer(Modifier.height(14.dp))
            SectionHeader("Gentle Themes")
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(tr("الوضع الليلي", "Dark Mode"), style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GentleThemePreset.entries) { preset ->
                            FilterChip(
                                selected = activePresetId == preset.id,
                                onClick = { onSelectPreset(preset) },
                                label = { Text(tr(preset.titleAr, preset.titleEn)) },
                            )
                        }
                    }
                }
            }
        }

        // Gentle History & Favorites quick stats
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("${history.size}", style = MaterialTheme.typography.titleLarge)
                            Text("Gentle History", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("${favorites.size}", style = MaterialTheme.typography.titleLarge)
                            Text("Gentle Favorites", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
