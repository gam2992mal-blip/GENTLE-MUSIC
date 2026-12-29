package com.example.player

import android.content.Context
import com.example.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

class OfflineDownloadManager(context: Context) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val downloadsDir = File(appContext.filesDir, "gentle_downloads").apply { mkdirs() }

    private fun safeId(trackId: String): String {
        val cleaned = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(100)
        return cleaned.ifBlank { "track_${trackId.hashCode().toUInt()}" }
    }

    private val allowedExtensions = listOf("mp3", "wav", "m4a", "ogg", "flac", "aac")

    fun getLocalFile(trackId: String): File? {
        val id = safeId(trackId)
        val candidates = allowedExtensions.map { ext -> File(downloadsDir, "$id.$ext") }
        return candidates.firstOrNull { it.exists() && it.length() > 500L }
    }

    fun getLocalSizeBytes(trackId: String): Long = getLocalFile(trackId)?.length() ?: 0L

    fun getAllLocalIds(): Set<String> =
        downloadsDir.listFiles()
            ?.filter { it.isFile && it.length() > 500L && it.extension.lowercase() in allowedExtensions }
            ?.map { it.nameWithoutExtension }
            ?.toSet()
            ?: emptySet()

    private fun detectExtension(url: String, contentType: String?): String {
        val lowerPath = runCatching { URI(url).path.orEmpty().lowercase() }.getOrDefault(url.lowercase())
        for (ext in allowedExtensions) {
            if (lowerPath.endsWith(".$ext")) return ext
        }
        val ct = contentType.orEmpty().lowercase()
        return when {
            ct.contains("wav") -> "wav"
            ct.contains("mp4") || ct.contains("m4a") || ct.contains("aac") -> "m4a"
            ct.contains("ogg") -> "ogg"
            ct.contains("flac") -> "flac"
            else -> "mp3"
        }
    }

    private fun isSafeHttpsUrl(raw: String): Boolean {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        return try {
            val addrs = InetAddress.getAllByName(host)
            addrs.isNotEmpty() && addrs.none {
                it.isAnyLocalAddress ||
                    it.isLoopbackAddress ||
                    it.isLinkLocalAddress ||
                    it.isSiteLocalAddress ||
                    it.isMulticastAddress
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadTrack(track: Track): Result<String> = withContext(Dispatchers.IO) {
        if (!track.downloadAllowed || !track.playbackAllowed || track.licenseStatus == "pending") {
            return@withContext Result.failure(
                IllegalStateException("هذا المحتوى غير مصرح بتنزيله وفق شروط الترخيص")
            )
        }
        val id = safeId(track.id)
        try {
            if (track.audioUrl.startsWith("local://synth/")) {
                val generatedUri = GentleToneAudioGenerator.resolveAudioUri(
                    appContext, track.audioUrl, track.durationSec
                )
                val src = File(generatedUri.path ?: error("Missing synthesized file"))
                val dst = File(downloadsDir, "$id.wav")
                val tmp = File(downloadsDir, "$id.wav.part")
                src.copyTo(tmp, overwrite = true)
                if (!tmp.exists() || tmp.length() <= 500L) {
                    tmp.delete()
                    error("فشل تجهيز الملف الصوتي للتنزيل")
                }
                if (dst.exists()) dst.delete()
                tmp.renameTo(dst)
                return@withContext Result.success(dst.absolutePath)
            }

            if (!track.audioUrl.startsWith("https://")) {
                return@withContext Result.failure(
                    IllegalStateException("التنزيل متاح فقط من روابط HTTPS آمنة ومرخّصة")
                )
            }

            var currentUrl = track.audioUrl
            var redirects = 0
            while (redirects <= 3) {
                if (!isSafeHttpsUrl(currentUrl)) {
                    return@withContext Result.failure(
                        IllegalStateException("تم حظر رابط التنزيل لأسباب أمنية")
                    )
                }
                val request = Request.Builder().url(currentUrl).build()
                client.newCall(request).execute().use { response ->
                    if (response.code in listOf(301, 302, 303, 307, 308)) {
                        val location = response.header("Location")
                            ?: return@withContext Result.failure(IllegalStateException("إعادة توجيه غير صالحة"))
                        currentUrl = URI(currentUrl).resolve(location).toString()
                        redirects++
                    } else {
                        if (!response.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("تعذر تنزيل الملف (${response.code})")
                            )
                        }
                        val body = response.body
                            ?: return@withContext Result.failure(IllegalStateException("استجابة فارغة"))
                        val contentLen = body.contentLength()
                        if (contentLen > MAX_DOWNLOAD_BYTES) {
                            return@withContext Result.failure(
                                IllegalStateException("حجم الملف يتجاوز الحد المسموح (100 ميجابايت)")
                            )
                        }
                        val ext = detectExtension(currentUrl, response.header("Content-Type"))
                        val dst = File(downloadsDir, "$id.$ext")
                        val tmp = File(downloadsDir, "$id.$ext.part")
                        var written = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(tmp).use { out ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    written += read
                                    if (written > MAX_DOWNLOAD_BYTES) {
                                        out.close()
                                        tmp.delete()
                                        return@withContext Result.failure(
                                            IllegalStateException("حجم الملف يتجاوز الحد المسموح (100 ميجابايت)")
                                        )
                                    }
                                    out.write(buf, 0, read)
                                }
                            }
                        }
                        if (written <= 500L) {
                            tmp.delete()
                            return@withContext Result.failure(
                                IllegalStateException("الملف الذي تم تنزيله فارغ أو غير صالح")
                            )
                        }
                        deleteDownload(track.id)
                        tmp.renameTo(dst)
                        return@withContext Result.success(dst.absolutePath)
                    }
                }
            }
            Result.failure(IllegalStateException("تجاوز الرابط عدد التحويلات المسموح به"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteDownload(trackId: String): Boolean {
        val id = safeId(trackId)
        var deleted = false
        allowedExtensions.forEach { ext ->
            val f = File(downloadsDir, "$id.$ext")
            if (f.exists() && f.delete()) deleted = true
            val part = File(downloadsDir, "$id.$ext.part")
            if (part.exists()) part.delete()
        }
        return deleted
    }

    fun deleteAllDownloads() {
        downloadsDir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        private const val MAX_DOWNLOAD_BYTES = 100L * 1024L * 1024L
    }
}
