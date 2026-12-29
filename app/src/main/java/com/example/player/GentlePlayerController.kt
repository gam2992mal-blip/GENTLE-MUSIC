package com.example.player

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.AdCampaign
import com.example.data.model.Track
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepeatModeState { OFF, ALL, ONE }

data class EqBandUi(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short,
)

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val crossfadeEnabled: Boolean = true,
    val audioQuality: String = "high",
    val activeAd: AdCampaign? = null,
    val eqSupported: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqBands: List<EqBandUi> = emptyList(),
    val errorMessage: String? = null,
    val songsPlayedSinceAd: Int = 0,
)

class GentlePlayerController(
    context: Context,
    private val onTrackStarted: (Track) -> Unit = {},
    private val onPositionSnapshot: (String, Long) -> Unit = { _, _ -> },
    private val onAdShown: (AdCampaign) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloader = OfflineDownloadManager(appContext)

    private var exoPlayer: ExoPlayer? = null
    private var mediaController: MediaController? = null
    private var equalizer: Equalizer? = null
    private var positionJob: Job? = null
    private var sleepJob: Job? = null

    private var isPremiumUser: Boolean = false
    private var adIntervalSongs: Int = 3
    private var activeAds: List<AdCampaign> = emptyList()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    init {
        initPlayerAndSession()
    }

    private fun initPlayerAndSession() {
        try {
            val token = SessionToken(appContext, ComponentName(appContext, GentlePlaybackService::class.java))
            val future = MediaController.Builder(appContext, token).buildAsync()
            future.addListener({
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    startPositionTicker()
                } catch (e: Exception) {
                    Log.w("GentlePlayer", "MediaController unavailable, using local ExoPlayer: ${e.message}")
                    createFallbackExoPlayer()
                }
            }, MoreExecutors.directExecutor())
        } catch (_: Exception) {
            createFallbackExoPlayer()
        }
    }

    private fun activePlayer(): Player? = mediaController ?: exoPlayer

    private fun createFallbackExoPlayer() {
        if (exoPlayer != null) return
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        exoPlayer = ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttrs, true)
            .build()
            .also {
                it.addListener(playerListener)
                initEqualizer(it.audioSessionId)
                startPositionTicker()
            }
    }

    private fun initEqualizer(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        try {
            equalizer?.release()
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands).map { i ->
                val idx = i.toShort()
                EqBandUi(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(idx) / 1000,
                    levelMb = eq.getBandLevel(idx),
                    minMb = range[0],
                    maxMb = range[1],
                )
            }
            equalizer = eq
            _state.update { it.copy(eqSupported = bands.isNotEmpty(), eqBands = bands) }
        } catch (_: Exception) {
            _state.update { it.copy(eqSupported = false) }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update { it.copy(isBuffering = buffering) }
            if (playbackState == Player.STATE_ENDED) {
                when (_state.value.repeatMode) {
                    RepeatModeState.ONE -> {
                        activePlayer()?.seekTo(0L)
                        activePlayer()?.play()
                    }
                    else -> skipNext(autoAdvance = true)
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "تعذر تشغيل المقطع: تأكد من الاتصال أو صلاحية الرابط المرخّص",
                )
            }
        }
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = scope.launch {
            var ticks = 0
            while (true) {
                val p = activePlayer()
                val cur = _state.value.currentTrack
                if (p != null && cur != null) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.takeIf { it > 0L } ?: (cur.durationSec * 1000L)
                    _state.update { it.copy(positionMs = pos, durationMs = dur, isPlaying = p.isPlaying) }
                    ticks++
                    if (ticks % 6 == 0 && p.isPlaying) {
                        onPositionSnapshot(cur.id, pos)
                    }
                }
                delay(500L)
            }
        }
    }

    fun updateAdConfig(isPremium: Boolean, intervalSongs: Int, ads: List<AdCampaign>) {
        isPremiumUser = isPremium
        adIntervalSongs = intervalSongs.coerceAtLeast(1)
        activeAds = ads.filter { it.active }
        if (isPremium) _state.update { it.copy(activeAd = null) }
    }

    fun setQuality(quality: String) {
        _state.update { it.copy(audioQuality = quality) }
    }

    fun setCrossfade(enabled: Boolean) {
        _state.update { it.copy(crossfadeEnabled = enabled) }
    }

    fun playTrack(track: Track, newQueue: List<Track>? = null, startPositionMs: Long = 0L) {
        if (!track.playbackAllowed || track.licenseStatus == "pending") {
            _state.update {
                it.copy(
                    currentTrack = track,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "التشغيل داخل التطبيق غير متاح لهذا المقطع لأن المصدر أو الترخيص لا يسمح بذلك حاليًا (رابط مرجعي فقط).",
                )
            }
            return
        }
        scope.launch {
            val queue = if (newQueue != null && newQueue.isNotEmpty()) {
                newQueue
            } else {
                val cur = _state.value.queue
                if (cur.any { it.id == track.id }) cur else listOf(track) + cur
            }

            // Free-tier ad interstitial trigger
            val playedCount = _state.value.songsPlayedSinceAd + 1
            if (!isPremiumUser && activeAds.isNotEmpty() && playedCount >= adIntervalSongs && _state.value.currentTrack != null) {
                val ad = activeAds.random()
                _state.update { it.copy(activeAd = ad, songsPlayedSinceAd = 0) }
                onAdShown(ad)
            } else {
                _state.update { it.copy(songsPlayedSinceAd = playedCount) }
            }

            val player = activePlayer() ?: run {
                createFallbackExoPlayer()
                activePlayer()
            } ?: return@launch

            if (_state.value.crossfadeEnabled && player.isPlaying) {
                for (step in 5 downTo 1) {
                    player.volume = step / 5f
                    delay(45L)
                }
            }

            val localFile = downloader.getLocalFile(track.id)
            val resolvedUri: Uri = if (localFile != null) {
                Uri.fromFile(localFile)
            } else {
                GentleToneAudioGenerator.resolveAudioUri(appContext, track.audioUrl, track.durationSec)
            }

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artistName)
                .setAlbumTitle(track.albumTitle)
                .build()
            val item = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(resolvedUri)
                .setMediaMetadata(metadata)
                .build()

            player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.play()

            if (_state.value.crossfadeEnabled) {
                player.volume = 0.2f
                for (step in 1..5) {
                    player.volume = step / 5f
                    delay(55L)
                }
            } else {
                player.volume = 1f
            }

            _state.update {
                it.copy(
                    currentTrack = track,
                    queue = queue,
                    isPlaying = true,
                    durationMs = track.durationSec * 1000L,
                    positionMs = startPositionMs,
                    errorMessage = null,
                )
            }
            onTrackStarted(track)
        }
    }

    fun dismissAd() {
        _state.update { it.copy(activeAd = null) }
    }

    fun togglePlayPause() {
        val p = activePlayer() ?: return
        if (p.isPlaying) p.pause() else p.play()
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun seekTo(ms: Long) {
        activePlayer()?.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun seekRelative(deltaMs: Long) {
        val target = (_state.value.positionMs + deltaMs).coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        seekTo(target)
    }

    fun skipNext(autoAdvance: Boolean = false) {
        val cur = _state.value.currentTrack ?: return
        val q = _state.value.queue
        if (q.isEmpty()) return
        val next = if (_state.value.shuffleEnabled && q.size > 1) {
            q.filterNot { it.id == cur.id }.random()
        } else {
            val idx = q.indexOfFirst { it.id == cur.id }
            if (idx in 0 until q.lastIndex) q[idx + 1]
            else if (_state.value.repeatMode == RepeatModeState.ALL || !autoAdvance) q.first()
            else return
        }
        playTrack(next, q)
    }

    fun skipPrevious() {
        if (_state.value.positionMs > 4000L) {
            seekTo(0L)
            return
        }
        val cur = _state.value.currentTrack ?: return
        val q = _state.value.queue
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.id == cur.id }
        val prev = if (idx > 0) q[idx - 1] else q.last()
        playTrack(prev, q)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeat() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatModeState.OFF -> RepeatModeState.ALL
                RepeatModeState.ALL -> RepeatModeState.ONE
                RepeatModeState.ONE -> RepeatModeState.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun addToQueue(track: Track) {
        _state.update { st ->
            if (st.queue.any { it.id == track.id }) st
            else st.copy(queue = st.queue + track)
        }
    }

    fun removeFromQueue(trackId: String) {
        _state.update { st -> st.copy(queue = st.queue.filterNot { it.id == trackId }) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            activePlayer()?.volume = 1f
            return
        }
        var remaining = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = remaining) }
        sleepJob = scope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
                if (remaining in 1..10) {
                    activePlayer()?.volume = remaining / 10f
                }
            }
            activePlayer()?.pause()
            activePlayer()?.volume = 1f
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingSec = 0) }
        }
    }

    fun toggleEq(enabled: Boolean) {
        try {
            equalizer?.enabled = enabled
            _state.update { it.copy(eqEnabled = enabled) }
        } catch (_: Exception) {}
    }

    fun setEqBand(bandIndex: Short, levelMb: Short) {
        try {
            equalizer?.setBandLevel(bandIndex, levelMb)
            _state.update { st ->
                st.copy(eqBands = st.eqBands.map { if (it.index == bandIndex) it.copy(levelMb = levelMb) else it })
            }
        } catch (_: Exception) {}
    }

    fun release() {
        positionJob?.cancel()
        sleepJob?.cancel()
        equalizer?.release()
        mediaController?.release()
        exoPlayer?.release()
    }
}
