package com.example.data.repository

import com.example.data.model.AdCampaign
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Playlist
import com.example.data.model.Track

/**
 * Original, royalty-free / locally synthesized playable starter catalog for GENTLE MUSIC.
 * Contains NO copyrighted Albumaty tracks — owners can import licensed catalogs or HTTPS stream URLs
 * directly via the Admin Panel or Bulk Importer.
 */
object CatalogSeedData {
    val starterArtists = listOf(
        Artist(
            id = "artist_gentle_studio",
            name = "استوديو جنتل",
            bio = "مقطوعات أصلية وموسيقى هادئة مرخّصة بالكامل للاستخدام داخل GENTLE MUSIC.",
            country = "Egypt",
            genre = "Ambient",
            coverKey = "egypt",
            verified = true,
            followersCount = 14200L,
        ),
        Artist(
            id = "artist_nile_synth",
            name = "أصوات النيل الرقمية",
            bio = "مزيج مصري معاصر بين الأجواء الشرقية والأنغام الإلكترونية الليلية.",
            country = "Egypt",
            genre = "Electronic",
            coverKey = "midnight",
            verified = true,
            followersCount = 9850L,
        ),
        Artist(
            id = "artist_levant_keys",
            name = "ليالي البيانو",
            bio = "مؤلفات عربية هادئة للاسترخاء والتركيز والسفر.",
            country = "Arabic",
            genre = "Chill",
            coverKey = "hero",
            verified = true,
            followersCount = 7400L,
        ),
        Artist(
            id = "artist_gentle_voices",
            name = "أصوات بودكاست جنتل",
            bio = "حلقات صوتية وملخصات كتب مرخّصة باللغة العربية.",
            country = "Egypt",
            genre = "Podcast",
            coverKey = "podcast",
            verified = true,
            followersCount = 6100L,
        ),
    )

    val starterAlbums = listOf(
        Album(
            id = "album_nile_twilight",
            title = "شفق النيل البنفسجي",
            artistId = "artist_nile_synth",
            artistName = "أصوات النيل الرقمية",
            coverKey = "egypt",
            country = "Egypt",
            genre = "Electronic",
            releaseYear = 2026L,
            published = true,
        ),
        Album(
            id = "album_midnight_velvet",
            title = "مخمل منتصف الليل",
            artistId = "artist_gentle_studio",
            artistName = "استوديو جنتل",
            coverKey = "midnight",
            country = "Global",
            genre = "Ambient",
            releaseYear = 2026L,
            published = true,
        ),
        Album(
            id = "album_gentle_talks",
            title = "حكايات الصوت الهادئ",
            artistId = "artist_gentle_voices",
            artistName = "أصوات بودكاست جنتل",
            coverKey = "podcast",
            country = "Egypt",
            genre = "Podcast",
            releaseYear = 2026L,
            published = true,
        ),
    )

    val starterTracks = listOf(
        Track(
            id = "track_nile_twilight",
            title = "ليالي النيل البنفسجية",
            artistId = "artist_nile_synth",
            artistName = "أصوات النيل الرقمية",
            albumId = "album_nile_twilight",
            albumTitle = "شفق النيل البنفسجي",
            country = "Egypt",
            genre = "Electronic",
            mood = "Chill",
            mediaType = "song",
            durationSec = 42L,
            coverKey = "egypt",
            audioUrl = "local://synth/nile_twilight",
            rightsHolder = "Gentle Music Original (CC0)",
            licenseStatus = "demo_synth",
            downloadAllowed = true,
            published = true,
            playCount = 1840L,
            trendScore = 98L,
            accentHex = "#A855F7",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] على ضفاف الليل واللون البنفسجي يهدأ
                [00:06] أنغام هادئة تسافر بك فوق موج النيل
                [00:12] لحظة صفاء موسيقية مرخّصة داخل جنتل ميوزك
                [00:18] يمكنك إضافة رابط الأغنية المرخّصة من لوحة الأدمن
                [00:25] استمتع بصوت نقي وتحكم كامل بالمعادل
                [00:32] موسيقى أصلية... بدون أي حقوق محمية منتهكة
            """.trimIndent(),
        ),
        Track(
            id = "track_cairo_echo",
            title = "صدى القاهرة ليلاً",
            artistId = "artist_nile_synth",
            artistName = "أصوات النيل الرقمية",
            albumId = "album_nile_twilight",
            albumTitle = "شفق النيل البنفسجي",
            country = "Egypt",
            genre = "Pop",
            mood = "Energetic",
            mediaType = "song",
            durationSec = 40L,
            coverKey = "egypt",
            audioUrl = "local://synth/cairo_echo",
            rightsHolder = "Gentle Music Original (CC0)",
            licenseStatus = "demo_synth",
            downloadAllowed = true,
            published = true,
            playCount = 2490L,
            trendScore = 105L,
            accentHex = "#8B5CF6",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] أنوار المدينة ترقص على إيقاع المساء
                [00:07] صوت هادئ يبدأ الرحلة من قلب القاهرة
                [00:15] نبض إلكتروني ناعم متناغم مع السكون
                [00:24] شارك المقطع مع أصدقائك عبر الرابط أو QR
                [00:32] GENTLE MUSIC — هويتك الموسيقية الخاصة
            """.trimIndent(),
        ),
        Track(
            id = "track_midnight_vinyl",
            title = "إيقاع منتصف الليل",
            artistId = "artist_gentle_studio",
            artistName = "استوديو جنتل",
            albumId = "album_midnight_velvet",
            albumTitle = "مخمل منتصف الليل",
            country = "Global",
            genre = "Lo-Fi",
            mood = "Focus",
            mediaType = "song",
            durationSec = 44L,
            coverKey = "midnight",
            audioUrl = "local://synth/midnight_vinyl",
            rightsHolder = "Gentle Music Original (CC0)",
            licenseStatus = "demo_synth",
            downloadAllowed = true,
            published = true,
            playCount = 3120L,
            trendScore = 120L,
            accentHex = "#7C3AED",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] Soft velvet chords in midnight air
                [00:08] Focus deep with violet ambient glow
                [00:16] Royalty-free synthesized session via Media3
                [00:26] Add your licensed HTTPS catalog anytime in Admin
                [00:35] Press sleep timer and drift gently
            """.trimIndent(),
        ),
        Track(
            id = "track_levant_breeze",
            title = "نسيم الفجر العربي",
            artistId = "artist_levant_keys",
            artistName = "ليالي البيانو",
            albumId = "album_midnight_velvet",
            albumTitle = "مخمل منتصف الليل",
            country = "Arabic",
            genre = "Chill",
            mood = "Romantic",
            mediaType = "song",
            durationSec = 38L,
            coverKey = "hero",
            audioUrl = "local://synth/levant_breeze",
            rightsHolder = "Gentle Music Original (CC0)",
            licenseStatus = "demo_synth",
            downloadAllowed = true,
            published = true,
            playCount = 1650L,
            trendScore = 88L,
            accentHex = "#D946EF",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] مع أول ضوء فجر هادئ
                [00:09] تعزف الأوتار حكاية دافئة
                [00:18] مزيج شرقي ناعم يناسب لحظاتك الهادئة
                [00:28] تجربة استماع متزامنة داخل غرف Gentle Jam
            """.trimIndent(),
        ),
        Track(
            id = "track_ocean_stars",
            title = "نجوم فوق السحاب",
            artistId = "artist_gentle_studio",
            artistName = "استوديو جنتل",
            albumId = "album_midnight_velvet",
            albumTitle = "مخمل منتصف الليل",
            country = "Global",
            genre = "Ambient",
            mood = "Sleep",
            mediaType = "song",
            durationSec = 46L,
            coverKey = "midnight",
            audioUrl = "local://synth/ocean_stars",
            rightsHolder = "Gentle Music Original (CC0)",
            licenseStatus = "demo_synth",
            downloadAllowed = true,
            published = true,
            playCount = 970L,
            trendScore = 76L,
            accentHex = "#6366F1",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] Close your eyes beneath the purple sky
                [00:12] Gentle harmonic waves slow your breathing
                [00:24] Sleep timer fades smoothly to silence
                [00:36] Rest peacefully with Gentle Sleep
            """.trimIndent(),
        ),
        Track(
            id = "track_gentle_podcast_1",
            title = "بودكاست: مستقبل صناعة الموسيقى العربية",
            artistId = "artist_gentle_voices",
            artistName = "أصوات بودكاست جنتل",
            albumId = "album_gentle_talks",
            albumTitle = "حكايات الصوت الهادئ",
            country = "Egypt",
            genre = "Podcast",
            mood = "Focus",
            mediaType = "podcast",
            durationSec = 45L,
            coverKey = "podcast",
            audioUrl = "local://synth/podcast_intro",
            rightsHolder = "Gentle Music Original",
            licenseStatus = "licensed",
            downloadAllowed = true,
            published = true,
            playCount = 820L,
            trendScore = 64L,
            accentHex = "#9333EA",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] أهلاً بكم في حلقة اليوم من بودكاست جنتل
                [00:10] نناقش حقوق البث الرقمي وتراخيص الفنانين المستقلين
                [00:22] كيف تبني مكتبة موسيقية قانونية ومستدامة
                [00:34] شكرًا لاستماعكم عبر GENTLE MUSIC
            """.trimIndent(),
        ),
        Track(
            id = "track_gentle_book_1",
            title = "كتاب صوتي: قوة الهدوء في عالم صاخب",
            artistId = "artist_gentle_voices",
            artistName = "أصوات بودكاست جنتل",
            albumId = "album_gentle_talks",
            albumTitle = "حكايات الصوت الهادئ",
            country = "Arabic",
            genre = "Audiobook",
            mood = "Sleep",
            mediaType = "book",
            durationSec = 48L,
            coverKey = "podcast",
            audioUrl = "local://synth/audiobook_calm",
            rightsHolder = "Gentle Music Publishing",
            licenseStatus = "public_domain",
            downloadAllowed = true,
            published = true,
            playCount = 640L,
            trendScore = 58L,
            accentHex = "#C026D3",
            releaseYear = 2026L,
            lyricsText = """
                [00:00] الفصل الأول: صناعة المساحة الهادئة
                [00:12] يبدأ التركيز العميق عندما تخف الضوضاء من حولنا
                [00:24] خصص عشر دقائق يوميًا للاستماع الواعي
                [00:36] نهاية المقطع التجريبي — أضف الفصول المرخّصة من الأدمن
            """.trimIndent(),
        ),
    )

    val starterPlaylists = listOf(
        Playlist(
            id = "pl_daily_gentle",
            title = "Gentle Daily — قائمة اليوم",
            description = "مختارات هادئة ومصرية محدثة يوميًا من إدارة جنتل ميوزك.",
            ownerId = "system_official",
            ownerName = "Gentle Music",
            memberUids = emptyList(),
            official = true,
            collaborative = false,
            mood = "Chill",
            coverKey = "hero",
            trackIds = listOf("track_nile_twilight", "track_cairo_echo", "track_midnight_vinyl", "track_levant_breeze"),
        ),
        Playlist(
            id = "pl_egypt_vibes",
            title = "أجواء القاهرة المسائية",
            description = "مقطوعات مصرية أصلية مرخّصة للاستماع الهادئ والتركيز.",
            ownerId = "system_official",
            ownerName = "Gentle Music",
            memberUids = emptyList(),
            official = true,
            collaborative = false,
            mood = "Focus",
            coverKey = "egypt",
            trackIds = listOf("track_nile_twilight", "track_cairo_echo"),
        ),
    )

    val starterAd = AdCampaign(
        id = "ad_gentle_premium",
        title = "اشترك في GENTLE PREMIUM واستمتع بدون إعلانات وبأعلى جودة صوت",
        advertiserName = "Gentle Music",
        adType = "image",
        mediaUrl = "",
        targetUrl = "app://premium",
        budgetEgp = 0L,
        startDate = "2026-12-01",
        endDate = "2027-12-31",
        impressions = 12L,
        clicks = 3L,
        active = true,
    )
}
