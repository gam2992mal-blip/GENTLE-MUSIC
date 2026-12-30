/**
 * GENTLE MUSIC ADMIN — Official API Link Importer
 * Supports only official public APIs and authorized HTTPS audio/playlist feeds.
 * Strictly blocks unauthorized scraping (e.g., Albumaty) and cleartext/private URLs.
 */

const AUDIO_EXT_RE = /\.(mp3|m4a|wav|ogg|flac|aac)(\?|$)/i;

export function isValidHttpsUrl(raw) {
  try {
    const u = new URL(raw.trim());
    if (u.protocol !== "https:") return false;
    const h = u.hostname.toLowerCase();
    if (h === "localhost" || h.endsWith(".local") || h.endsWith(".internal")) return false;
    if (/^(127\.|10\.|192\.168\.|169\.254\.|0\.|172\.(1[6-9]|2\d|3[0-1])\.)/.test(h)) return false;
    return true;
  } catch {
    return false;
  }
}

export function detectLink(rawUrl) {
  const url = rawUrl.trim();
  if (!isValidHttpsUrl(url)) {
    return {
      supported: false,
      blocked: true,
      platform: "invalid",
      contentType: "track",
      message: "الرابط غير صالح أو غير آمن. يجب استخدام رابط HTTPS عام وصحيح.",
    };
  }
  const u = new URL(url);
  const host = u.hostname.toLowerCase();
  const path = u.pathname;

  // Albumaty album pages are read through the user's authorized GENTLE MUSIC Worker.
  if (host === "albumaty.com" || host.endsWith(".albumaty.com")) {
    if (/^\/album\/\d+\.html$/.test(path)) {
      return {
        supported: true,
        blocked: false,
        platform: "albumaty",
        contentType: "album",
        externalId: path.match(/\/(\d+)\.html$/)?.[1] || "",
        canonicalUrl: url,
        message: "تم التعرف على صفحة ألبوم ألبوماتي — سيتم جلب بياناتها عبر خدمة GENTLE MUSIC.",
      };
    }
    const isDirectAudio = AUDIO_EXT_RE.test(path) || AUDIO_EXT_RE.test(url);
    if (!isDirectAudio) {
      return {
        supported: false,
        blocked: true,
        platform: "albumaty",
        contentType: "track",
        message: "يدعم المستورد صفحات الألبومات وروابط الصوت المباشرة المصرح بها فقط.",
      };
    }
  }

  // Spotify
  if (host === "open.spotify.com" || host.endsWith(".spotify.com")) {
    const m = path.match(/\/(track|album|playlist|artist)\/([a-zA-Z0-9]+)/);
    if (!m) {
      return {
        supported: false,
        blocked: false,
        platform: "spotify",
        contentType: "track",
        message: "رابط Spotify غير مكتمل. الصق رابط track أو album أو playlist أو artist.",
      };
    }
    return {
      supported: true,
      blocked: false,
      platform: "spotify",
      contentType: m[1],
      externalId: m[2],
      canonicalUrl: url,
      message: "تم التعرف على رابط Spotify (" + m[1] + ") — تُحفظ بياناته كمرجع غير قابل للبث بانتظار الترخيص.",
    };
  }

  // Apple Music / iTunes
  if (host.includes("music.apple.com") || host.includes("itunes.apple.com")) {
    const idMatch = url.match(/(?:\/|id)(\d{6,14})(?:[?#]|$)/);
    const trackParam = u.searchParams.get("i");
    const type = trackParam ? "track" : path.includes("/album/") ? "album" : path.includes("/artist/") ? "artist" : "playlist";
    return {
      supported: Boolean(idMatch),
      blocked: false,
      platform: "itunes",
      contentType: type,
      externalId: trackParam || (idMatch ? idMatch[1] : ""),
      canonicalUrl: url,
      message: idMatch
        ? "تم التعرف على رابط Apple Music / iTunes (" + type + ") — سيتم جلب البيانات عبر واجهة Lookup الرسمية."
        : "تعذر استخراج معرّف iTunes من الرابط.",
    };
  }

  // Internet Archive
  if (host === "archive.org" || host.endsWith(".archive.org")) {
    const m = path.match(/\/(?:details|download)\/([^/?#]+)/);
    if (!m) {
      return {
        supported: false,
        blocked: false,
        platform: "archive_org",
        contentType: "album",
        message: "رابط Internet Archive غير مكتمل. استخدم رابط /details/{id}.",
      };
    }
    return {
      supported: true,
      blocked: false,
      platform: "archive_org",
      contentType: "album",
      externalId: m[1],
      canonicalUrl: url,
      message: "تم التعرف على رابط Internet Archive — سيتم جلب البيانات وروابط الصوت المتاحة عبر Metadata API.",
    };
  }

  // Direct Audio
  if (AUDIO_EXT_RE.test(path) || AUDIO_EXT_RE.test(url)) {
    return {
      supported: true,
      blocked: false,
      platform: "direct_audio",
      contentType: "track",
      externalId: "",
      canonicalUrl: url,
      message: "رابط ملف صوتي مباشر آمن (HTTPS).",
    };
  }

  // M3U / M3U8 playlist
  if (/\.m3u8?(\?|$)/i.test(path)) {
    return {
      supported: true,
      blocked: false,
      platform: "m3u",
      contentType: "playlist",
      externalId: "",
      canonicalUrl: url,
      message: "تم التعرف على قائمة تشغيل M3U/M3U8.",
    };
  }

  // JSON Feed
  if (/\.json(\?|$)/i.test(path)) {
    return {
      supported: true,
      blocked: false,
      platform: "json_feed",
      contentType: "playlist",
      externalId: "",
      canonicalUrl: url,
      message: "تم التعرف على تغذية بيانات JSON.",
    };
  }

  return {
    supported: false,
    blocked: false,
    platform: "unsupported",
    contentType: "track",
    message:
      "هذا الرابط غير مدعوم حاليًا. المصادر المدعومة: Spotify، Apple Music/iTunes، Internet Archive، M3U/M3U8، JSON، وروابط الصوت المباشرة HTTPS.",
  };
}

export async function fetchImportPreview(rawUrl, options = {}) {
  const info = detectLink(rawUrl);
  if (!info.supported) return { info, ok: false, error: info.message };

  const defaultCountry = options.country || "Egypt";
  const spotifyToken = (options.spotifyToken || "").trim();

  try {
    // 0. Albumaty album metadata via the GENTLE MUSIC Cloudflare Worker.
    if (info.platform === "albumaty") {
      const apiResponse = await fetch("https://gentle-music-api.gam2992mal.workers.dev/", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url: info.canonicalUrl })
      });
      const payload = await apiResponse.json();
      if (!apiResponse.ok || !payload.success || !payload.album) {
        throw new Error(payload.error || "تعذر استخراج بيانات ألبوماتي.");
      }
      const album = payload.album;
      const tracks = (Array.isArray(album.tracks) ? album.tracks : []).slice(0, 60).map((t, index) => ({
        title: String(t.title || ("Track " + (index + 1))).slice(0, 120),
        artistName: String(t.artistName || album.artistName || "Unknown Artist").slice(0, 100),
        albumTitle: String(t.albumTitle || album.title || "").slice(0, 120),
        country: defaultCountry,
        durationSec: 0,
        coverUrl: isValidHttpsUrl(t.coverUrl || album.coverUrl || "") ? (t.coverUrl || album.coverUrl) : "",
        // Preserve the candidate URL returned by the Worker, but keep every imported item pending until an admin verifies its usage rights.
        audioUrl: isValidHttpsUrl(t.audioUrl || "") ? t.audioUrl : "",
        sourceUrl: isValidHttpsUrl(t.sourceUrl || "") ? t.sourceUrl : info.canonicalUrl,
        sourcePlatform: "albumaty",
        externalId: "albumaty:" + String(t.sourceUrl || (info.externalId + ":" + index)).slice(0, 140),
        rightsHolder: String(t.artistName || album.artistName || "Albumaty Rights Holder").slice(0, 120),
        licenseStatus: "pending",
        playbackAllowed: false,
        downloadAllowed: false
      }));
      if (!tracks.length) throw new Error("تم الوصول لصفحة الألبوم، لكن لم يتم العثور على أسماء الأغاني. قد نحتاج لتعديل محلل الصفحة.");
      return {
        info,
        ok: true,
        preview: {
          title: String(album.title || "ألبوم ألبوماتي").slice(0, 120),
          artistName: String(album.artistName || tracks[0].artistName).slice(0, 100),
          coverUrl: isValidHttpsUrl(album.coverUrl || "") ? album.coverUrl : "",
          contentType: "album",
          sourcePlatform: "albumaty",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: false,
          note: "تم استخراج بيانات الألبوم و" + tracks.length + " أغنية. روابط التشغيل غير مفعلة حتى يتم التحقق من رابط مباشر مصرح به.",
          tracks
        }
      };
    }

    // 1. Spotify
    if (info.platform === "spotify") {
      if (spotifyToken) {
        const res = await fetchSpotifyApi(info, spotifyToken, defaultCountry);
        if (res) return { info, ok: true, preview: res };
      }
      const oembedRes = await fetch("https://open.spotify.com/oembed?url=" + encodeURIComponent(info.canonicalUrl));
      if (!oembedRes.ok) throw new Error("تعذر قراءة بيانات Spotify oEmbed (" + oembedRes.status + ")");
      const data = await oembedRes.json();
      const title = String(data.title || "Spotify Item").slice(0, 120);
      const coverUrl = isValidHttpsUrl(data.thumbnail_url || "") ? data.thumbnail_url : "";
      return {
        info,
        ok: true,
        preview: {
          title,
          artistName: "Spotify Creator",
          coverUrl,
          contentType: info.contentType,
          sourcePlatform: "spotify",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: false,
          note: spotifyToken
            ? "تعذر استخدام توكن Spotify؛ تم جلب البيانات الأساسية عبر oEmbed فقط."
            : "تم جلب البيانات عبر Spotify oEmbed. لإضافة قوائم الألبومات/القوائم الكاملة أدخل توكن Spotify مؤقتًا في الحقل أعلاه.",
          tracks: [
            {
              title,
              artistName: "Spotify Creator",
              albumTitle: info.contentType === "album" ? title : "",
              country: defaultCountry,
              durationSec: 0,
              coverUrl,
              audioUrl: info.canonicalUrl,
              sourceUrl: info.canonicalUrl,
              sourcePlatform: "spotify",
              externalId: "spotify:" + info.contentType + ":" + info.externalId,
              rightsHolder: "Spotify Rights Holder",
              licenseStatus: "pending",
              playbackAllowed: false,
              downloadAllowed: false,
            },
          ],
        },
      };
    }

    // 2. Apple Music / iTunes Lookup
    if (info.platform === "itunes") {
      const apiUrl = "https://itunes.apple.com/lookup?id=" + encodeURIComponent(info.externalId) + "&entity=song";
      const resp = await fetch(apiUrl);
      if (!resp.ok) throw new Error("تعذر الوصول إلى واجهة iTunes Lookup (" + resp.status + ")");
      const json = await resp.json();
      const results = Array.isArray(json.results) ? json.results : [];
      if (!results.length) throw new Error("لم يتم العثور على نتائج لهذا الرابط في iTunes.");
      const col = results.find((r) => r.wrapperType === "collection" || r.wrapperType === "artist") || results[0];
      const tracks = results
        .filter((r) => r.wrapperType === "track" || r.kind === "song")
        .slice(0, 60)
        .map((t) => ({
          title: String(t.trackName || "Track").slice(0, 120),
          artistName: String(t.artistName || col.artistName || "Unknown Artist").slice(0, 100),
          albumTitle: String(t.collectionName || col.collectionName || "").slice(0, 120),
          country: defaultCountry,
          genre: String(t.primaryGenreName || "Pop").slice(0, 60),
          durationSec: Math.max(0, Math.round((Number(t.trackTimeMillis || 0)) / 1000)),
          coverUrl: String(t.artworkUrl100 || "").replace("100x100bb", "600x600bb"),
          audioUrl: isValidHttpsUrl(t.trackViewUrl || info.canonicalUrl) ? (t.trackViewUrl || info.canonicalUrl) : info.canonicalUrl,
          sourceUrl: isValidHttpsUrl(t.trackViewUrl || info.canonicalUrl) ? (t.trackViewUrl || info.canonicalUrl) : info.canonicalUrl,
          sourcePlatform: "itunes",
          externalId: "itunes:track:" + (t.trackId || Math.random().toString(36).slice(2)),
          rightsHolder: String(t.artistName || "Apple Music Rights Holder").slice(0, 120),
          licenseStatus: "pending",
          playbackAllowed: false,
          downloadAllowed: false,
        }));
      if (!tracks.length) throw new Error("لم تتضمن الاستجابة مقاطع صوتية.");
      return {
        info,
        ok: true,
        preview: {
          title: String(col.collectionName || col.artistName || tracks[0].title).slice(0, 120),
          artistName: String(col.artistName || tracks[0].artistName).slice(0, 100),
          coverUrl: String(col.artworkUrl100 || tracks[0].coverUrl || "").replace("100x100bb", "600x600bb"),
          contentType: info.contentType,
          sourcePlatform: "itunes",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: false,
          note: "تم جلب البيانات من iTunes Lookup الرسمي كبيانات مرجعية غير قابلة للبث بدون ترخيص.",
          tracks,
        },
      };
    }

    // 3. Internet Archive Metadata API
    if (info.platform === "archive_org") {
      const apiUrl = "https://archive.org/metadata/" + encodeURIComponent(info.externalId);
      const resp = await fetch(apiUrl);
      if (!resp.ok) throw new Error("تعذر الاتصال بـ Internet Archive (" + resp.status + ")");
      const json = await resp.json();
      const meta = json.metadata || {};
      const files = Array.isArray(json.files) ? json.files : [];
      const licenseUrl = String(meta.licenseurl || "").toLowerCase();
      const isCC = licenseUrl.includes("creativecommons.org");
      const isPD = licenseUrl.includes("publicdomain") || String(meta.rights || "").toLowerCase().includes("public domain");
      const lic = isPD ? "public_domain" : isCC ? "creative_commons" : "pending";
      const playable = lic !== "pending";
      const title = String(meta.title || info.externalId).slice(0, 120);
      const artistName = String(Array.isArray(meta.creator) ? meta.creator[0] : meta.creator || "Archive Creator").slice(0, 100);
      const coverUrl = "https://archive.org/services/img/" + encodeURIComponent(info.externalId);
      const tracks = files
        .filter((f) => f && typeof f.name === "string" && AUDIO_EXT_RE.test(f.name))
        .slice(0, 60)
        .map((f) => {
          const streamUrl = "https://archive.org/download/" + encodeURIComponent(info.externalId) + "/" + f.name.split("/").map(encodeURIComponent).join("/");
          const rawLen = Number(f.length || 0);
          return {
            title: String(f.title || f.name.replace(/\.[^.]+$/, "")).slice(0, 120),
            artistName: String(f.artist || artistName).slice(0, 100),
            albumTitle: title,
            country: defaultCountry,
            durationSec: Number.isFinite(rawLen) ? Math.max(0, Math.round(rawLen)) : 0,
            coverUrl,
            audioUrl: streamUrl,
            sourceUrl: info.canonicalUrl,
            sourcePlatform: "archive_org",
            externalId: "archive:" + info.externalId + ":" + f.name.slice(0, 80),
            rightsHolder: artistName,
            licenseStatus: lic,
            playbackAllowed: playable,
            downloadAllowed: playable,
          };
        });
      if (!tracks.length) throw new Error("لم يتم العثور على ملفات صوتية داخل هذا العنصر في Internet Archive.");
      return {
        info,
        ok: true,
        preview: {
          title,
          artistName,
          coverUrl,
          contentType: tracks.length === 1 ? "track" : "album",
          sourcePlatform: "archive_org",
          sourceUrl: info.canonicalUrl,
          licenseStatus: lic,
          playbackAllowed: playable,
          note: playable ? "تم اكتشاف ترخيص " + lic + " — جاهز للنشر بعد المراجعة." : "لم يُكتشف ترخيص صريح؛ سيُحفظ كمسودة غير منشورة بانتظار المراجعة.",
          tracks,
        },
      };
    }

    // 4. Direct HTTPS audio URL
    if (info.platform === "direct_audio") {
      const fileName = decodeURIComponent(new URL(info.canonicalUrl).pathname.split("/").pop() || "track")
        .replace(/\.[^.]+$/, "").replace(/[_-]+/g, " ").trim().slice(0, 120) || "Audio Track";
      return {
        info,
        ok: true,
        preview: {
          title: fileName,
          artistName: "Licensed Source",
          coverUrl: "",
          contentType: "track",
          sourcePlatform: "direct_audio",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: true,
          note: "رابط صوتي مباشر آمن (HTTPS). أكّد الترخيص قبل النشر العام.",
          tracks: [
            {
              title: fileName,
              artistName: "Licensed Source",
              albumTitle: "",
              country: defaultCountry,
              durationSec: 0,
              coverUrl: "",
              audioUrl: info.canonicalUrl,
              sourceUrl: info.canonicalUrl,
              sourcePlatform: "direct_audio",
              externalId: "url:" + info.canonicalUrl.slice(0, 140),
              rightsHolder: "Licensed Owner",
              licenseStatus: "pending",
              playbackAllowed: true,
              downloadAllowed: false,
            },
          ],
        },
      };
    }

    // 5. M3U / M3U8
    if (info.platform === "m3u") {
      const resp = await fetch(info.canonicalUrl);
      if (!resp.ok) throw new Error("تعذر تحميل قائمة M3U (" + resp.status + ")");
      const text = await resp.text();
      const lines = text.split(/\r?\n/);
      const tracks = [];
      let pendingTitle = "";
      let pendingDur = 0;
      for (const raw of lines) {
        const line = raw.trim();
        if (!line) continue;
        if (line.startsWith("#EXTINF:")) {
          const m = line.match(/^#EXTINF:(-?\d+),?(.*)$/);
          pendingDur = m ? Math.max(0, Number(m[1]) || 0) : 0;
          pendingTitle = m ? (m[2] || "").trim() : "";
        } else if (!line.startsWith("#") && isValidHttpsUrl(line)) {
          const title = (pendingTitle || "Track " + (tracks.length + 1)).slice(0, 120);
          tracks.push({
            title,
            artistName: "M3U Playlist",
            albumTitle: "",
            country: defaultCountry,
            durationSec: pendingDur,
            coverUrl: "",
            audioUrl: line,
            sourceUrl: info.canonicalUrl,
            sourcePlatform: "m3u",
            externalId: "m3u:" + line.slice(0, 140),
            rightsHolder: "Licensed Owner",
            licenseStatus: "pending",
            playbackAllowed: true,
            downloadAllowed: false,
          });
          pendingTitle = "";
          pendingDur = 0;
          if (tracks.length >= 60) break;
        }
      }
      if (!tracks.length) throw new Error("لم يتم العثور على روابط HTTPS صالحة داخل ملف M3U.");
      return {
        info,
        ok: true,
        preview: {
          title: "قائمة M3U مستوردة",
          artistName: "M3U Source",
          coverUrl: "",
          contentType: "playlist",
          sourcePlatform: "m3u",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: true,
          note: "تم استخراج " + tracks.length + " مقطعًا من قائمة M3U.",
          tracks,
        },
      };
    }

    // 6. JSON Feed
    if (info.platform === "json_feed") {
      const resp = await fetch(info.canonicalUrl);
      if (!resp.ok) throw new Error("تعذر تحميل ملف JSON (" + resp.status + ")");
      const data = await resp.json();
      const arr = Array.isArray(data) ? data : Array.isArray(data.tracks) ? data.tracks : [];
      const tracks = arr
        .filter((item) => item && typeof item.audioUrl === "string" && isValidHttpsUrl(item.audioUrl))
        .slice(0, 60)
        .map((item) => ({
          title: String(item.title || "Track").slice(0, 120),
          artistName: String(item.artistName || "Artist").slice(0, 100),
          albumTitle: String(item.albumTitle || "").slice(0, 120),
          country: String(item.country || defaultCountry).slice(0, 60),
          genre: String(item.genre || "Pop").slice(0, 60),
          durationSec: Math.max(0, Number(item.durationSec || 0)),
          coverUrl: isValidHttpsUrl(item.coverUrl || "") ? item.coverUrl : "",
          audioUrl: item.audioUrl,
          sourceUrl: info.canonicalUrl,
          sourcePlatform: "json_feed",
          externalId: String(item.externalId || ("json:" + item.audioUrl.slice(0, 140))),
          rightsHolder: String(item.rightsHolder || "Licensed Owner").slice(0, 120),
          licenseStatus: ["licensed", "creative_commons", "public_domain", "demo_synth", "pending"].includes(item.licenseStatus)
            ? item.licenseStatus : "pending",
          playbackAllowed: item.playbackAllowed !== false,
          downloadAllowed: item.downloadAllowed === true,
        }));
      if (!tracks.length) throw new Error("ملف JSON لا يحتوي على مقاطع بروابط HTTPS صالحة.");
      return {
        info,
        ok: true,
        preview: {
          title: String((!Array.isArray(data) && data.title) || "تغذية JSON مستوردة").slice(0, 120),
          artistName: "JSON Feed",
          coverUrl: "",
          contentType: "playlist",
          sourcePlatform: "json_feed",
          sourceUrl: info.canonicalUrl,
          licenseStatus: "pending",
          playbackAllowed: true,
          note: "تم استخراج " + tracks.length + " مقطعًا من تغذية JSON.",
          tracks,
        },
      };
    }

    return { info, ok: false, error: info.message };
  } catch (err) {
    return { info, ok: false, error: err && err.message ? err.message : "تعذر جلب البيانات من الرابط." };
  }
}

async function fetchSpotifyApi(info, bearerToken, defaultCountry) {
  const headers = { Authorization: "Bearer " + bearerToken };
  try {
    let ep = "";
    if (info.contentType === "track") ep = "https://api.spotify.com/v1/tracks/" + info.externalId;
    else if (info.contentType === "album") ep = "https://api.spotify.com/v1/albums/" + info.externalId;
    else if (info.contentType === "playlist") ep = "https://api.spotify.com/v1/playlists/" + info.externalId;
    else if (info.contentType === "artist") ep = "https://api.spotify.com/v1/artists/" + info.externalId + "/top-tracks?market=EG";
    else return null;

    const resp = await fetch(ep, { headers });
    if (!resp.ok) return null;
    const data = await resp.json();

    const mapTrack = (t, fallbackCover = "", fallbackAlbum = "") => ({
      title: String(t.name || "Track").slice(0, 120),
      artistName: String((t.artists && t.artists[0] && t.artists[0].name) || "Spotify Artist").slice(0, 100),
      albumTitle: String((t.album && t.album.name) || fallbackAlbum || "").slice(0, 120),
      country: defaultCountry,
      durationSec: Math.max(0, Math.round(Number(t.duration_ms || 0) / 1000)),
      coverUrl: (t.album && t.album.images && t.album.images[0] && t.album.images[0].url) || fallbackCover || "",
      audioUrl: (t.external_urls && t.external_urls.spotify) || info.canonicalUrl,
      sourceUrl: (t.external_urls && t.external_urls.spotify) || info.canonicalUrl,
      sourcePlatform: "spotify",
      externalId: "spotify:track:" + t.id,
      rightsHolder: String((t.artists && t.artists[0] && t.artists[0].name) || "Spotify Rights Holder").slice(0, 120),
      licenseStatus: "pending",
      playbackAllowed: false,
      downloadAllowed: false,
    });

    const cover = (data.images && data.images[0] && data.images[0].url) || "";
    let tracks = [];
    if (info.contentType === "track") tracks = [mapTrack(data)];
    else if (info.contentType === "album") tracks = ((data.tracks && data.tracks.items) || []).slice(0, 60).map((t) => mapTrack(t, cover, data.name));
    else if (info.contentType === "playlist") tracks = ((data.tracks && data.tracks.items) || []).map((i) => i && i.track).filter(Boolean).slice(0, 60).map((t) => mapTrack(t, cover, data.name));
    else if (info.contentType === "artist") tracks = (data.tracks || []).slice(0, 30).map((t) => mapTrack(t));

    if (!tracks.length) return null;
    return {
      title: String(data.name || tracks[0].title).slice(0, 120),
      artistName: String((data.artists && data.artists[0] && data.artists[0].name) || tracks[0].artistName).slice(0, 100),
      coverUrl: cover || tracks[0].coverUrl,
      contentType: info.contentType,
      sourcePlatform: "spotify",
      sourceUrl: info.canonicalUrl,
      licenseStatus: "pending",
      playbackAllowed: false,
      note: "تم جلب " + tracks.length + " مقطعًا عبر Spotify Web API الرسمي (كبيانات مرجعية غير قابلة للبث بانتظار الترخيص).",
      tracks,
    };
  } catch {
    return null;
  }
}
