package com.example.data.importer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class ImportContentType(val key: String, val labelAr: String) {
    TRACK("track", "أغنية واحدة"),
    ALBUM("album", "ألبوم كامل"),
    PLAYLIST("playlist", "قائمة تشغيل"),
    ARTIST("artist", "كتالوج مطرب"),
    UNKNOWN("unknown", "غير معروف"),
}

data class LinkInspectionResult(
    val normalizedUrl: String,
    val platform: String,
    val platformLabelAr: String,
    val contentType: ImportContentType,
    val externalId: String,
    val supported: Boolean,
    val blockedForCopyright: Boolean = false,
    val playbackNoteAr: String,
    val messageAr: String,
)

data class ImportedTrackPreview(
    val externalId: String,
    val title: String,
    val artistName: String,
    val albumTitle: String = "",
    val coverUrl: String = "",
    val durationSec: Long = 0L,
    val audioUrl: String = "",
    val sourceUrl: String = "",
    val sourcePlatform: String = "",
    val rightsHolder: String = "",
    val detectedLicense: String = "pending", // licensed | creative_commons | public_domain | demo_synth | pending
    val playbackAllowed: Boolean = false,
    val country: String = "Global",
    val genre: String = "Music",
    val isDuplicate: Boolean = false,
)

data class ImportPreviewResult(
    val inspection: LinkInspectionResult,
    val collectionTitle: String,
    val collectionArtist: String,
    val coverUrl: String,
    val tracks: List<ImportedTrackPreview>,
    val noteAr: String,
    val canStreamInApp: Boolean,
)

object MusicLinkImporter {

    private const val MAX_BODY_BYTES = 1_500_000
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_REDIRECTS = 3

    private val AUDIO_EXTS = listOf(".mp3", ".m4a", ".wav", ".ogg", ".flac", ".aac")

    /**
     * Step 1: Synchronously parse and auto-detect the URL platform, type, and policy status.
     */
    fun inspectUrl(rawUrl: String): LinkInspectionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return unsupported("", "الرجاء لصق رابط أولاً.")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return unsupported(trimmed, "صيغة الرابط غير صحيحة. تأكد من بدء الرابط بـ https://")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: ""
        if (scheme != "https") {
            return unsupported(
                trimmed,
                "لأسباب أمنية، يتم قبول روابط https:// الآمنة فقط."
            )
        }
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: ""
        if (host.isBlank()) {
            return unsupported(trimmed, "تعذر قراءة نطاق الرابط.")
        }
        val path = uri.path.orEmpty()
        val pathLower = path.lowercase(Locale.ROOT)

        // Block known localhost / literal private IPv4 targets immediately
        if (host == "localhost" || host.endsWith(".local") || isObviousPrivateLiteral(host)) {
            return unsupported(trimmed, "غير مسموح بفحص الروابط المحلية أو عناوين الشبكة الداخلية.")
        }

        // 1. Spotify official URLs
        if (host == "open.spotify.com") {
            val cleanSegments = path.split("/")
                .filter { it.isNotBlank() }
                .filterNot { it.startsWith("intl-") }
            val kind = cleanSegments.getOrNull(0)?.lowercase(Locale.ROOT) ?: ""
            val id = cleanSegments.getOrNull(1)?.substringBefore("?") ?: ""
            val type = when (kind) {
                "track" -> ImportContentType.TRACK
                "album" -> ImportContentType.ALBUM
                "playlist" -> ImportContentType.PLAYLIST
                "artist" -> ImportContentType.ARTIST
                else -> ImportContentType.UNKNOWN
            }
            return if (type != ImportContentType.UNKNOWN && id.isNotBlank()) {
                LinkInspectionResult(
                    normalizedUrl = "https://open.spotify.com/$kind/$id",
                    platform = "spotify",
                    platformLabelAr = "Spotify (API الرسمي)",
                    contentType = type,
                    externalId = "spotify:$kind:$id",
                    supported = true,
                    playbackNoteAr = "يُستورد كبيانات مرجعية ورابط خارجي فقط (لا يُبث الصوت داخل التطبيق إلا إذا سمح المصدر والترخيص بذلك).",
                    messageAr = "تم التعرف على رابط Spotify (${type.labelAr}). اضغط «معاينة المحتوى» لجلب الاسم والغلاف والبيانات الرسمية.",
                )
            } else {
                unsupported(trimmed, "رابط Spotify غير مدعوم — تأكد أنه رابط أغنية أو ألبوم أو قائمة تشغيل أو مطرب.")
            }
        }

        // 2. Albumaty — transparent copyright compliance notice (no unauthorized scraping!)
        if (host == "albumaty.com" || host.endsWith(".albumaty.com")) {
            val type = when {
                pathLower.contains("album") -> ImportContentType.ALBUM
                pathLower.contains("singer") || pathLower.contains("artist") -> ImportContentType.ARTIST
                else -> ImportContentType.TRACK
            }
            return LinkInspectionResult(
                normalizedUrl = trimmed,
                platform = "albumaty",
                platformLabelAr = "ألبوماتي (Albumaty)",
                contentType = type,
                externalId = "",
                supported = false,
                blockedForCopyright = true,
                playbackNoteAr = "غير مسموح بالتشغيل أو السحب دون ترخيص.",
                messageAr = "تم التعرف على رابط ألبوماتي (${type.labelAr})، لكن ألبوماتي لا يوفّر واجهة API رسمية مرخّصة للاستيراد أو البث. احترامًا لحقوق الملكية، لا يقوم التطبيق بسحب أغانٍ محمية دون ترخيص — يمكنك استخدام رابط مصدر مرخّص (HTTPS أو JSON أو Archive.org) أو جلب البيانات المرجعية من Spotify / Apple Music.",
            )
        }

        // 3. Internet Archive (Official public metadata + CC/Public Domain audio streams)
        if (host == "archive.org") {
            val parts = path.split("/").filter { it.isNotBlank() }
            if (parts.size >= 2 && (parts[0].equals("details", true) || parts[0].equals("embed", true))) {
                val id = parts[1]
                return LinkInspectionResult(
                    normalizedUrl = "https://archive.org/details/$id",
                    platform = "archive_org",
                    platformLabelAr = "Internet Archive (API رسمي)",
                    contentType = ImportContentType.ALBUM,
                    externalId = "archive:$id",
                    supported = true,
                    playbackNoteAr = "يُفحص الترخيص تلقائيًا؛ تُشغَّل المقاطع المرخّصة (Public Domain / Creative Commons) داخل التطبيق مباشرة.",
                    messageAr = "تم التعرف على رابط Internet Archive. اضغط «معاينة المحتوى» لجلب المقاطع والغلاف والمدة وحالة الترخيص.",
                )
            }
        }

        // 4. Apple Music / iTunes official Lookup API
        if (host == "music.apple.com" || host == "itunes.apple.com") {
            val queryParams = parseQueryParams(uri.rawQuery.orEmpty())
            val trackId = queryParams["i"]?.takeIf { it.all(Char::isDigit) }
            val numericSeg = path.split("/").lastOrNull { it.startsWith("id") && it.drop(2).all(Char::isDigit) }?.drop(2)
                ?: path.split("/").lastOrNull { it.isNotEmpty() && it.all(Char::isDigit) }
            val id = trackId ?: numericSeg
            val type = when {
                trackId != null || pathLower.contains("/song/") -> ImportContentType.TRACK
                pathLower.contains("/album/") -> ImportContentType.ALBUM
                pathLower.contains("/artist/") -> ImportContentType.ARTIST
                pathLower.contains("/playlist/") -> ImportContentType.PLAYLIST
                else -> ImportContentType.UNKNOWN
            }
            if (!id.isNullOrBlank() && type != ImportContentType.UNKNOWN) {
                return LinkInspectionResult(
                    normalizedUrl = trimmed,
                    platform = "itunes",
                    platformLabelAr = "Apple Music / iTunes (API رسمي)",
                    contentType = type,
                    externalId = "itunes:${type.key}:$id",
                    supported = true,
                    playbackNoteAr = "يُستورد كبيانات رسمية ورابط خارجي؛ التشغيل الكامل داخل التطبيق يتطلب مصدرًا مرخّصًا للبث.",
                    messageAr = "تم التعرف على رابط Apple Music / iTunes (${type.labelAr}). اضغط «معاينة المحتوى» لجلب البيانات الرسمية.",
                )
            }
        }

        // 5. M3U / M3U8 playlist URL
        if (pathLower.endsWith(".m3u") || pathLower.endsWith(".m3u8")) {
            return LinkInspectionResult(
                normalizedUrl = trimmed,
                platform = "m3u",
                platformLabelAr = "قائمة تشغيل M3U",
                contentType = ImportContentType.PLAYLIST,
                externalId = "m3u:${trimmed.hashCode()}",
                supported = true,
                playbackNoteAr = "يُسمح بالتشغيل داخل التطبيق بعد تأكيد الترخيص.",
                messageAr = "تم التعرف على قائمة تشغيل M3U/M3U8. اضغط «معاينة المحتوى» لتحميل القائمة.",
            )
        }

        // 6. Direct HTTPS JSON catalog/playlist feed
        if (pathLower.endsWith(".json")) {
            return LinkInspectionResult(
                normalizedUrl = trimmed,
                platform = "json_feed",
                platformLabelAr = "خلاصة JSON مرخّصة",
                contentType = ImportContentType.PLAYLIST,
                externalId = "json:${trimmed.hashCode()}",
                supported = true,
                playbackNoteAr = "يُسمح بالتشغيل فقط للمقاطع ذات حالة ترخيص معتمدة وروابط HTTPS آمنة.",
                messageAr = "تم التعرف على رابط كتالوج JSON. اضغط «معاينة المحتوى» لفحص المقاطع.",
            )
        }

        // 7. Direct HTTPS audio file
        if (AUDIO_EXTS.any { pathLower.endsWith(it) }) {
            return LinkInspectionResult(
                normalizedUrl = trimmed,
                platform = "direct_audio",
                platformLabelAr = "ملف صوتي مباشر (HTTPS)",
                contentType = ImportContentType.TRACK,
                externalId = "audio:${trimmed.hashCode()}",
                supported = true,
                playbackNoteAr = "يُسمح بالتشغيل داخل التطبيق بعد تأكيد امتلاك الترخيص اللازم.",
                messageAr = "تم التعرف على رابط صوتي مباشر آمن (HTTPS). اضغط «معاينة المحتوى» للتحقق من الرابط.",
            )
        }

        return unsupported(
            trimmed,
            "هذا الرابط غير مدعوم حاليًا. المصادر المدعومة رسميًا: Spotify، Apple Music/iTunes، Internet Archive، ملفات الصوت المباشرة HTTPS (MP3/M4A/WAV/OGG/FLAC)، قوائم M3U/M3U8، وملفات JSON المرخّصة."
        )
    }

    /**
     * Step 2: Fetch real metadata from the official API / HTTPS source (SSRF-safe!).
     * Optional spotifyBearerToken is used strictly in-memory for Spotify Web API full tracklists.
     */
    suspend fun fetchPreview(
        rawUrl: String,
        spotifyBearerToken: String = "",
    ): Result<ImportPreviewResult> = withContext(Dispatchers.IO) {
        val inspection = inspectUrl(rawUrl)
        if (!inspection.supported) {
            return@withContext Result.failure(IllegalArgumentException(inspection.messageAr))
        }
        try {
            val preview = when (inspection.platform) {
                "spotify" -> fetchSpotifyPreview(inspection, spotifyBearerToken.trim())
                "archive_org" -> fetchArchiveOrgPreview(inspection)
                "itunes" -> fetchItunesPreview(inspection)
                "m3u" -> fetchM3uPreview(inspection)
                "json_feed" -> fetchJsonFeedPreview(inspection)
                "direct_audio" -> fetchDirectAudioPreview(inspection)
                else -> throw IllegalArgumentException(inspection.messageAr)
            }
            Result.success(preview)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "تعذر جلب البيانات من الرابط. تأكد من الاتصال بالإنترنت وصلاحية المصدر."
                )
            )
        }
    }

    private fun fetchSpotifyPreview(
        inspection: LinkInspectionResult,
        bearerToken: String,
    ): ImportPreviewResult {
        val parts = inspection.externalId.split(":")
        val kind = parts.getOrNull(1).orEmpty()
        val id = parts.getOrNull(2).orEmpty()

        // If admin supplied a temporary runtime Spotify Web API token, fetch full official tracklist!
        if (bearerToken.isNotBlank()) {
            return fetchSpotifyWebApi(inspection, kind, id, bearerToken)
        }

        // Otherwise call Spotify's official public oEmbed endpoint (no API key needed!)
        val encoded = URLEncoder.encode(inspection.normalizedUrl, "UTF-8")
        val body = httpGetSafe("https://open.spotify.com/oembed?url=$encoded")
        val json = JSONObject(body)
        val title = json.optString("title").ifBlank { "Spotify ${inspection.contentType.labelAr}" }
        val thumb = json.optString("thumbnail_url")
        val provider = json.optString("provider_name", "Spotify")
        val track = ImportedTrackPreview(
            externalId = inspection.externalId,
            title = title,
            artistName = provider,
            albumTitle = if (inspection.contentType == ImportContentType.ALBUM) title else "",
            coverUrl = thumb,
            durationSec = 0L,
            audioUrl = inspection.normalizedUrl, // stored as reference only; playbackAllowed = false!
            sourceUrl = inspection.normalizedUrl,
            sourcePlatform = "spotify",
            rightsHolder = "Spotify / أصحاب الحقوق الأصليون",
            detectedLicense = "pending",
            playbackAllowed = false,
            country = "Global",
            genre = "Spotify",
        )
        return ImportPreviewResult(
            inspection = inspection,
            collectionTitle = title,
            collectionArtist = provider,
            coverUrl = thumb,
            tracks = listOf(track),
            noteAr = "تم جلب البيانات الرسمية عبر Spotify oEmbed بنجاح. لجلب جميع أغاني الألبوم أو القائمة أو كتالوج المطرب كاملةً، يمكنك إدخال رمز Spotify OAuth المؤقت (في الذاكرة فقط) وإعادة المعاينة. لا يتم تشغيل صوت Spotify داخل التطبيق دون ترخيص بث مباشر.",
            canStreamInApp = false,
        )
    }

    private fun fetchSpotifyWebApi(
        inspection: LinkInspectionResult,
        kind: String,
        id: String,
        bearerToken: String,
    ): ImportPreviewResult {
        val headers = mapOf("Authorization" to "Bearer $bearerToken")
        return when (kind) {
            "track" -> {
                val obj = JSONObject(httpGetSafe("https://api.spotify.com/v1/tracks/$id", headers))
                val title = obj.optString("name", "Spotify Track")
                val artists = joinSpotifyArtists(obj.optJSONArray("artists"))
                val album = obj.optJSONObject("album")
                val cover = firstSpotifyImage(album?.optJSONArray("images"))
                val dur = obj.optLong("duration_ms", 0L) / 1000L
                ImportPreviewResult(
                    inspection = inspection,
                    collectionTitle = title,
                    collectionArtist = artists,
                    coverUrl = cover,
                    tracks = listOf(
                        ImportedTrackPreview(
                            externalId = "spotify:track:$id",
                            title = title,
                            artistName = artists,
                            albumTitle = album?.optString("name").orEmpty(),
                            coverUrl = cover,
                            durationSec = dur,
                            audioUrl = inspection.normalizedUrl,
                            sourceUrl = inspection.normalizedUrl,
                            sourcePlatform = "spotify",
                            rightsHolder = artists.ifBlank { "Spotify Rights Holder" },
                            detectedLicense = "pending",
                            playbackAllowed = false,
                        )
                    ),
                    noteAr = "تم جلب بيانات الأغنية الرسمية عبر Spotify Web API (بيانات مرجعية — لا يُبث الصوت داخل التطبيق دون ترخيص).",
                    canStreamInApp = false,
                )
            }
            "album" -> {
                val obj = JSONObject(httpGetSafe("https://api.spotify.com/v1/albums/$id", headers))
                val albumTitle = obj.optString("name", "Spotify Album")
                val albumArtist = joinSpotifyArtists(obj.optJSONArray("artists"))
                val cover = firstSpotifyImage(obj.optJSONArray("images"))
                val items = obj.optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
                val tracks = buildList {
                    for (i in 0 until minOf(items.length(), 100)) {
                        val t = items.getJSONObject(i)
                        val tid = t.optString("id")
                        add(
                            ImportedTrackPreview(
                                externalId = "spotify:track:$tid",
                                title = t.optString("name"),
                                artistName = joinSpotifyArtists(t.optJSONArray("artists")).ifBlank { albumArtist },
                                albumTitle = albumTitle,
                                coverUrl = cover,
                                durationSec = t.optLong("duration_ms", 0L) / 1000L,
                                audioUrl = "https://open.spotify.com/track/$tid",
                                sourceUrl = "https://open.spotify.com/track/$tid",
                                sourcePlatform = "spotify",
                                rightsHolder = albumArtist.ifBlank { "Spotify Rights Holder" },
                                detectedLicense = "pending",
                                playbackAllowed = false,
                            )
                        )
                    }
                }
                ImportPreviewResult(
                    inspection = inspection,
                    collectionTitle = albumTitle,
                    collectionArtist = albumArtist,
                    coverUrl = cover,
                    tracks = tracks,
                    noteAr = "تم جلب ${tracks.size} أغنية من الألبوم عبر Spotify Web API (بيانات مرجعية فقط لحماية الحقوق).",
                    canStreamInApp = false,
                )
            }
            "playlist" -> {
                val obj = JSONObject(httpGetSafe("https://api.spotify.com/v1/playlists/$id", headers))
                val plTitle = obj.optString("name", "Spotify Playlist")
                val owner = obj.optJSONObject("owner")?.optString("display_name") ?: "Spotify"
                val cover = firstSpotifyImage(obj.optJSONArray("images"))
                val items = obj.optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
                val tracks = buildList {
                    for (i in 0 until minOf(items.length(), 100)) {
                        val t = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                        val tid = t.optString("id")
                        if (tid.isBlank()) continue
                        val album = t.optJSONObject("album")
                        add(
                            ImportedTrackPreview(
                                externalId = "spotify:track:$tid",
                                title = t.optString("name"),
                                artistName = joinSpotifyArtists(t.optJSONArray("artists")),
                                albumTitle = album?.optString("name").orEmpty(),
                                coverUrl = firstSpotifyImage(album?.optJSONArray("images")).ifBlank { cover },
                                durationSec = t.optLong("duration_ms", 0L) / 1000L,
                                audioUrl = "https://open.spotify.com/track/$tid",
                                sourceUrl = "https://open.spotify.com/track/$tid",
                                sourcePlatform = "spotify",
                                rightsHolder = "Spotify Rights Holder",
                                detectedLicense = "pending",
                                playbackAllowed = false,
                            )
                        )
                    }
                }
                ImportPreviewResult(
                    inspection = inspection,
                    collectionTitle = plTitle,
                    collectionArtist = owner,
                    coverUrl = cover,
                    tracks = tracks,
                    noteAr = "تم جلب ${tracks.size} أغنية من قائمة التشغيل عبر Spotify Web API (بيانات مرجعية فقط).",
                    canStreamInApp = false,
                )
            }
            "artist" -> {
                val artistObj = JSONObject(httpGetSafe("https://api.spotify.com/v1/artists/$id", headers))
                val artistName = artistObj.optString("name", "Spotify Artist")
                val cover = firstSpotifyImage(artistObj.optJSONArray("images"))
                val topObj = JSONObject(httpGetSafe("https://api.spotify.com/v1/artists/$id/top-tracks?market=EG", headers))
                val arr = topObj.optJSONArray("tracks") ?: JSONArray()
                val tracks = buildList {
                    for (i in 0 until minOf(arr.length(), 50)) {
                        val t = arr.getJSONObject(i)
                        val tid = t.optString("id")
                        val album = t.optJSONObject("album")
                        add(
                            ImportedTrackPreview(
                                externalId = "spotify:track:$tid",
                                title = t.optString("name"),
                                artistName = artistName,
                                albumTitle = album?.optString("name").orEmpty(),
                                coverUrl = firstSpotifyImage(album?.optJSONArray("images")).ifBlank { cover },
                                durationSec = t.optLong("duration_ms", 0L) / 1000L,
                                audioUrl = "https://open.spotify.com/track/$tid",
                                sourceUrl = "https://open.spotify.com/track/$tid",
                                sourcePlatform = "spotify",
                                rightsHolder = artistName,
                                detectedLicense = "pending",
                                playbackAllowed = false,
                            )
                        )
                    }
                }
                ImportPreviewResult(
                    inspection = inspection,
                    collectionTitle = artistName,
                    collectionArtist = artistName,
                    coverUrl = cover,
                    tracks = tracks,
                    noteAr = "تم جلب أشهر ${tracks.size} أغنية للمطرب عبر Spotify Web API (بيانات مرجعية فقط).",
                    canStreamInApp = false,
                )
            }
            else -> throw IllegalArgumentException("نوع رابط Spotify غير مدعوم.")
        }
    }

    private fun fetchArchiveOrgPreview(inspection: LinkInspectionResult): ImportPreviewResult {
        val id = inspection.externalId.removePrefix("archive:")
        val json = JSONObject(httpGetSafe("https://archive.org/metadata/$id"))
        val meta = json.optJSONObject("metadata") ?: JSONObject()
        val collectionTitle = meta.optString("title", id)
        val creator = when (val c = meta.opt("creator")) {
            is JSONArray -> (0 until c.length()).joinToString(", ") { c.optString(it) }
            is String -> c
            else -> "Internet Archive"
        }.ifBlank { "Internet Archive" }
        val licenseUrl = meta.optString("licenseurl").lowercase(Locale.ROOT)
        val rightsStr = meta.optString("rights").lowercase(Locale.ROOT)
        val detectedLicense = when {
            licenseUrl.contains("publicdomain") || rightsStr.contains("public domain") -> "public_domain"
            licenseUrl.contains("creativecommons") || rightsStr.contains("creative commons") -> "creative_commons"
            else -> "pending"
        }
        val cover = "https://archive.org/services/img/$id"
        val files = json.optJSONArray("files") ?: JSONArray()
        val tracks = mutableListOf<ImportedTrackPreview>()
        for (i in 0 until files.length()) {
            if (tracks.size >= 50) break
            val f = files.optJSONObject(i) ?: continue
            val name = f.optString("name")
            val nameLower = name.lowercase(Locale.ROOT)
            if (!AUDIO_EXTS.any { nameLower.endsWith(it) }) continue
            val encodedName = name.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val audioUrl = "https://archive.org/download/$id/$encodedName"
            val title = f.optString("title").ifBlank { name.substringAfterLast("/").substringBeforeLast(".") }
            val durationSec = parseDurationSeconds(f.optString("length"))
            val artist = f.optString("artist").ifBlank { creator }
            tracks.add(
                ImportedTrackPreview(
                    externalId = "archive:$id:$name",
                    title = title,
                    artistName = artist,
                    albumTitle = collectionTitle,
                    coverUrl = cover,
                    durationSec = durationSec,
                    audioUrl = audioUrl,
                    sourceUrl = audioUrl,
                    sourcePlatform = "archive_org",
                    rightsHolder = creator,
                    detectedLicense = detectedLicense,
                    playbackAllowed = detectedLicense != "pending",
                    genre = "Archive",
                )
            )
        }
        if (tracks.isEmpty()) {
            throw IllegalStateException("لم يتم العثور على ملفات صوتية متاحة في هذا العنصر على Internet Archive.")
        }
        val resolvedType = if (tracks.size == 1) ImportContentType.TRACK else ImportContentType.ALBUM
        return ImportPreviewResult(
            inspection = inspection.copy(contentType = resolvedType),
            collectionTitle = collectionTitle,
            collectionArtist = creator,
            coverUrl = cover,
            tracks = tracks,
            noteAr = if (detectedLicense != "pending") {
                "تم جلب ${tracks.size} مقطع عبر Internet Archive بترخيص ($detectedLicense) — متاح للتشغيل داخل التطبيق."
            } else {
                "تم جلب ${tracks.size} مقطع من Internet Archive، ولكن لم يتم رصد ترخيص صريح؛ يُحفظ كمسودة حتى تؤكد الترخيص يدويًا."
            },
            canStreamInApp = detectedLicense != "pending",
        )
    }

    private fun fetchItunesPreview(inspection: LinkInspectionResult): ImportPreviewResult {
        val parts = inspection.externalId.split(":")
        val id = parts.getOrNull(2).orEmpty()
        val body = httpGetSafe("https://itunes.apple.com/lookup?id=$id&entity=song")
        val arr = JSONObject(body).optJSONArray("results") ?: JSONArray()
        if (arr.length() == 0) {
            throw IllegalStateException("لم يعثر iTunes Lookup API على بيانات لهذا الرابط.")
        }
        var collectionTitle = ""
        var collectionArtist = ""
        var cover = ""
        val tracks = mutableListOf<ImportedTrackPreview>()
        for (i in 0 until minOf(arr.length(), 100)) {
            val item = arr.optJSONObject(i) ?: continue
            val wrapper = item.optString("wrapperType")
            val itemCover = item.optString("artworkUrl100").replace("100x100bb", "600x600bb")
            if (collectionTitle.isEmpty()) {
                collectionTitle = item.optString("collectionName").ifBlank { item.optString("trackName").ifBlank { item.optString("artistName") } }
                collectionArtist = item.optString("artistName", "Apple Music")
                cover = itemCover
            }
            if (wrapper == "track") {
                val tid = item.optLong("trackId", 0L)
                val trackUrl = item.optString("trackViewUrl").ifBlank { inspection.normalizedUrl }
                tracks.add(
                    ImportedTrackPreview(
                        externalId = "itunes:track:$tid",
                        title = item.optString("trackName"),
                        artistName = item.optString("artistName", collectionArtist),
                        albumTitle = item.optString("collectionName", collectionTitle),
                        coverUrl = itemCover.ifBlank { cover },
                        durationSec = item.optLong("trackTimeMillis", 0L) / 1000L,
                        audioUrl = trackUrl,
                        sourceUrl = trackUrl,
                        sourcePlatform = "itunes",
                        rightsHolder = item.optString("artistName", "Rights Holder"),
                        detectedLicense = "pending",
                        playbackAllowed = false,
                        country = item.optString("country", "Global"),
                        genre = item.optString("primaryGenreName", "Pop"),
                    )
                )
            }
        }
        if (tracks.isEmpty()) {
            tracks.add(
                ImportedTrackPreview(
                    externalId = inspection.externalId,
                    title = collectionTitle.ifBlank { "Apple Music Item" },
                    artistName = collectionArtist.ifBlank { "Apple Music" },
                    coverUrl = cover,
                    audioUrl = inspection.normalizedUrl,
                    sourceUrl = inspection.normalizedUrl,
                    sourcePlatform = "itunes",
                    rightsHolder = collectionArtist.ifBlank { "Rights Holder" },
                    detectedLicense = "pending",
                    playbackAllowed = false,
                )
            )
        }
        return ImportPreviewResult(
            inspection = inspection,
            collectionTitle = collectionTitle,
            collectionArtist = collectionArtist,
            coverUrl = cover,
            tracks = tracks,
            noteAr = "تم جلب ${tracks.size} عنصر عبر واجهة iTunes الرسمية (بيانات مرجعية وروابط خارجية فقط — لا يُبث المحتوى المحمي داخل التطبيق).",
            canStreamInApp = false,
        )
    }

    private fun fetchM3uPreview(inspection: LinkInspectionResult): ImportPreviewResult {
        val text = httpGetSafe(inspection.normalizedUrl)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val tracks = mutableListOf<ImportedTrackPreview>()
        var pendingTitle = ""
        var pendingArtist = "Licensed Source"
        var pendingDuration = 0L
        for (line in lines) {
            if (tracks.size >= 100) break
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val after = line.substringAfter(":")
                val durPart = after.substringBefore(",").trim().toLongOrNull() ?: 0L
                val info = after.substringAfter(",", "")
                pendingDuration = durPart.coerceAtLeast(0L)
                if (info.contains(" - ")) {
                    pendingArtist = info.substringBefore(" - ").trim().ifBlank { "Licensed Source" }
                    pendingTitle = info.substringAfter(" - ").trim()
                } else {
                    pendingTitle = info.trim()
                }
            } else if (!line.startsWith("#") && line.startsWith("https://")) {
                val title = pendingTitle.ifBlank { line.substringAfterLast("/").substringBeforeLast(".") }
                tracks.add(
                    ImportedTrackPreview(
                        externalId = "m3u:${line.hashCode()}",
                        title = title,
                        artistName = pendingArtist,
                        durationSec = pendingDuration,
                        audioUrl = line,
                        sourceUrl = line,
                        sourcePlatform = "m3u",
                        rightsHolder = pendingArtist,
                        detectedLicense = "pending",
                        playbackAllowed = true,
                    )
                )
                pendingTitle = ""
                pendingArtist = "Licensed Source"
                pendingDuration = 0L
            }
        }
        if (tracks.isEmpty()) {
            throw IllegalStateException("ملف M3U لا يحتوي على روابط صوتية آمنة (https://).")
        }
        val plName = inspection.normalizedUrl.substringAfterLast("/").substringBeforeLast(".").ifBlank { "قائمة M3U" }
        return ImportPreviewResult(
            inspection = inspection,
            collectionTitle = plName,
            collectionArtist = "M3U Playlist",
            coverUrl = "",
            tracks = tracks,
            noteAr = "تم استخراج ${tracks.size} رابط صوتي آمن (HTTPS) من قائمة M3U. اختر حالة الترخيص وأكّد قبل النشر.",
            canStreamInApp = true,
        )
    }

    private fun fetchJsonFeedPreview(inspection: LinkInspectionResult): ImportPreviewResult {
        val text = httpGetSafe(inspection.normalizedUrl).trim()
        var collectionTitle = "كتالوج مستورد"
        var collectionArtist = "Licensed Catalog"
        var cover = ""
        val array: JSONArray = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val root = JSONObject(text)
            collectionTitle = root.optString("title", collectionTitle)
            collectionArtist = root.optString("artistName", collectionArtist)
            cover = root.optString("coverUrl", "")
            root.optJSONArray("tracks") ?: JSONArray().put(root)
        }
        val allowed = setOf("licensed", "creative_commons", "public_domain", "demo_synth")
        val tracks = buildList {
            for (i in 0 until minOf(array.length(), 100)) {
                val obj = array.optJSONObject(i) ?: continue
                val audioUrl = obj.optString("audioUrl").trim()
                if (!audioUrl.startsWith("https://") && !audioUrl.startsWith("local://synth/")) continue
                val lic = obj.optString("licenseStatus", "pending").trim()
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                add(
                    ImportedTrackPreview(
                        externalId = obj.optString("externalId").ifBlank { "json:${audioUrl.hashCode()}" },
                        title = title,
                        artistName = obj.optString("artistName", collectionArtist).ifBlank { collectionArtist },
                        albumTitle = obj.optString("albumTitle", collectionTitle),
                        coverUrl = obj.optString("coverUrl", cover),
                        durationSec = obj.optLong("durationSec", 180L),
                        audioUrl = audioUrl,
                        sourceUrl = audioUrl,
                        sourcePlatform = "json_feed",
                        rightsHolder = obj.optString("rightsHolder", collectionArtist),
                        detectedLicense = if (lic in allowed) lic else "pending",
                        playbackAllowed = lic in allowed,
                        country = obj.optString("country", "Egypt"),
                        genre = obj.optString("genre", "Pop"),
                    )
                )
            }
        }
        if (tracks.isEmpty()) {
            throw IllegalStateException("ملف JSON لا يحتوي على مقاطع صالحة بروابط HTTPS مرخّصة.")
        }
        val type = if (tracks.size == 1) ImportContentType.TRACK else ImportContentType.PLAYLIST
        return ImportPreviewResult(
            inspection = inspection.copy(contentType = type),
            collectionTitle = collectionTitle,
            collectionArtist = collectionArtist,
            coverUrl = cover,
            tracks = tracks,
            noteAr = "تم جلب ${tracks.size} مقطع من خلاصة JSON المرخّصة.",
            canStreamInApp = tracks.any { it.playbackAllowed },
        )
    }

    private fun fetchDirectAudioPreview(inspection: LinkInspectionResult): ImportPreviewResult {
        val url = inspection.normalizedUrl
        val contentType = httpHeadContentTypeSafe(url)
        val fileName = url.substringAfterLast("/").substringBefore("?").substringBeforeLast(".")
            .replace(Regex("[_\\-]+"), " ").trim().ifBlank { "مقطع صوتي مستورد" }
        val track = ImportedTrackPreview(
            externalId = inspection.externalId,
            title = fileName,
            artistName = "مصدر مرخّص",
            audioUrl = url,
            sourceUrl = url,
            sourcePlatform = "direct_audio",
            rightsHolder = "",
            detectedLicense = "pending",
            playbackAllowed = true,
        )
        return ImportPreviewResult(
            inspection = inspection,
            collectionTitle = fileName,
            collectionArtist = "مصدر مرخّص",
            coverUrl = "",
            tracks = listOf(track),
            noteAr = "تم التحقق من الرابط المباشر ($contentType). أدخل صاحب الحقوق وأكّد الترخيص قبل النشر.",
            canStreamInApp = true,
        )
    }

    // --- SSRF-safe HTTP helpers ---

    private fun verifySafeHost(urlString: String) {
        val uri = URI(urlString)
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: throw SecurityException("مسموح بروابط HTTPS فقط")
        if (scheme != "https") throw SecurityException("مسموح بروابط HTTPS فقط")
        val host = uri.host ?: throw SecurityException("نطاق الرابط غير صالح")
        val addresses = InetAddress.getAllByName(host)
        for (addr in addresses) {
            if (addr.isLoopbackAddress ||
                addr.isAnyLocalAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isMulticastAddress
            ) {
                throw SecurityException("تم رفض الرابط لأنه يشير إلى شبكة خاصة أو محلية")
            }
        }
    }

    private fun openSafeConnection(
        urlString: String,
        method: String,
        headers: Map<String, String> = emptyMap(),
    ): HttpURLConnection {
        var currentUrl = urlString
        repeat(MAX_REDIRECTS + 1) {
            verifySafeHost(currentUrl)
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "GentleMusicAndroid/1.0")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("تحويل رابط غير صالح ($code)")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("تجاوز الرابط الحد الأقصى للتحويلات")
    }

    private fun httpGetSafe(urlString: String, headers: Map<String, String> = emptyMap()): String {
        val conn = openSafeConnection(urlString, "GET", headers)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("تعذر الوصول للرابط (رمز HTTP $code). تأكد من صحة الرابط أو رمز الوصول.")
            }
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_BODY_BYTES) throw IllegalStateException("حجم استجابة الرابط أكبر من الحد المسموح.")
                    out.write(buf, 0, read)
                }
                return out.toString("UTF-8")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpHeadContentTypeSafe(urlString: String): String {
        val conn = openSafeConnection(urlString, "HEAD")
        try {
            val code = conn.responseCode
            if (code !in 200..299 && code != 405) {
                throw IllegalStateException("تعذر الوصول لملف الصوت (HTTP $code)")
            }
            return conn.contentType ?: "audio/*"
        } finally {
            conn.disconnect()
        }
    }

    private fun isObviousPrivateLiteral(host: String): Boolean =
        host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") ||
            host.startsWith("169.254.") || host == "::1" || host == "[::1]" ||
            host.startsWith("172.") && (host.split(".").getOrNull(1)?.toIntOrNull() ?: -1) in 16..31

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) pair.substring(0, idx) to pair.substring(idx + 1) else null
        }.toMap()
    }

    private fun parseDurationSeconds(raw: String): Long {
        if (raw.isBlank()) return 0L
        return if (raw.contains(":")) {
            val parts = raw.split(":").mapNotNull { it.toLongOrNull() }
            when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> 0L
            }
        } else {
            raw.toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
        }
    }

    private fun joinSpotifyArtists(arr: JSONArray?): String {
        if (arr == null) return ""
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            .joinToString(", ")
    }

    private fun firstSpotifyImage(arr: JSONArray?): String =
        arr?.optJSONObject(0)?.optString("url").orEmpty()

    private fun unsupported(url: String, msg: String): LinkInspectionResult = LinkInspectionResult(
        normalizedUrl = url,
        platform = "unsupported",
        platformLabelAr = "غير مدعوم",
        contentType = ImportContentType.UNKNOWN,
        externalId = "",
        supported = false,
        playbackNoteAr = "لا يمكن استيراد أو تشغيل هذا الرابط.",
        messageAr = msg,
    )
}
