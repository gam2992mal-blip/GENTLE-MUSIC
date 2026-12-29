import { initializeApp } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js";
import { getFirestore, doc, onSnapshot } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";
import { GITHUB_CONFIG } from "./config.js";

const FALLBACK_CONFIG = {
  apiKey: "AIzaSyAIQLXEW3Nx-7jAvFbF2rewzSp2owgODa0",
  authDomain: "gen-lang-client-0023277448.firebaseapp.com",
  projectId: "gen-lang-client-0023277448",
  storageBucket: "gen-lang-client-0023277448.firebasestorage.app",
  messagingSenderId: "860387964883",
};
const DATABASE_ID = "ai-studio-android-gentlemu-e269cfc1-f1d7-452f-9451-48df438312fe";

const DEFAULT_SHOTS = [
  "./assets/hero.jpg",
  "./assets/shot_egypt.jpg",
  "./assets/shot_midnight.jpg",
  "./assets/shot_podcast.jpg",
];

const SAFE_SLUG = /^[A-Za-z0-9._-]+$/;

const state = {
  firestoreData: null,
  githubRelease: null,
};

const $ = (id) => document.getElementById(id);

function isSafeHttps(url) {
  try {
    const u = new URL(String(url || "").trim());
    return u.protocol === "https:";
  } catch {
    return false;
  }
}

function isSafeGitHubUrl(url) {
  try {
    const u = new URL(String(url || "").trim());
    return (
      u.protocol === "https:" &&
      (u.hostname === "github.com" ||
        u.hostname === "objects.githubusercontent.com" ||
        u.hostname.endsWith(".github.com") ||
        u.hostname.endsWith(".githubusercontent.com"))
    );
  } catch {
    return false;
  }
}

function showToast(msg) {
  const t = $("toast");
  if (!t) return;
  t.textContent = msg;
  t.classList.remove("hidden");
  setTimeout(() => t.classList.add("hidden"), 3200);
}

function renderGallery(urls) {
  const grid = $("galleryGrid");
  if (!grid) return;
  grid.textContent = "";
  const safeList = (Array.isArray(urls) ? urls : []).filter(
    (u) => typeof u === "string" && (u.startsWith("./assets/") || isSafeHttps(u))
  );
  const finalList = safeList.length ? safeList : DEFAULT_SHOTS;
  finalList.forEach((src, i) => {
    const card = document.createElement("div");
    card.className = "shot-card";
    const img = document.createElement("img");
    img.src = src;
    img.alt = "صورة من تطبيق GENTLE MUSIC #" + (i + 1);
    img.loading = "lazy";
    card.appendChild(img);
    card.onclick = () => {
      $("lightboxImg").src = src;
      $("lightbox").classList.remove("hidden");
    };
    grid.appendChild(card);
  });
}

function bindStaticUi() {
  const lb = $("lightbox");
  if (lb) lb.onclick = () => lb.classList.add("hidden");

  const shareBtn = $("shareBtn");
  if (shareBtn) {
    shareBtn.onclick = async () => {
      const shareData = {
        title: "GENTLE MUSIC DOWNLOAD",
        text: "نزّل آخر إصدار من تطبيق GENTLE MUSIC – جنتل ميوزك للأندرويد",
        url: window.location.href,
      };
      if (navigator.share) {
        try {
          await navigator.share(shareData);
          return;
        } catch {}
      }
      try {
        await navigator.clipboard.writeText(window.location.href);
        showToast("تم نسخ رابط موقع التحميل ✓");
      } catch {
        showToast("انسخ الرابط من شريط العنوان للمشاركة");
      }
    };
  }
}

function resolveGitHubRepo() {
  const cfgOwner = String(GITHUB_CONFIG.owner || "").trim();
  const cfgRepo = String(GITHUB_CONFIG.repo || "").trim();
  if (SAFE_SLUG.test(cfgOwner) && SAFE_SLUG.test(cfgRepo)) {
    return { owner: cfgOwner, repo: cfgRepo };
  }
  const host = window.location.hostname || "";
  if (host.endsWith(".github.io")) {
    const owner = host.slice(0, -".github.io".length);
    const seg = (window.location.pathname || "").split("/").filter(Boolean)[0] || "";
    if (SAFE_SLUG.test(owner) && SAFE_SLUG.test(seg) && !seg.endsWith(".html")) {
      return { owner, repo: seg };
    }
  }
  return null;
}

async function fetchLatestGitHubRelease() {
  const target = resolveGitHubRepo();
  if (!target) return null;
  const apiUrl =
    "https://api.github.com/repos/" +
    encodeURIComponent(target.owner) +
    "/" +
    encodeURIComponent(target.repo) +
    "/releases/latest";
  try {
    const res = await fetch(apiUrl, {
      headers: { Accept: "application/vnd.github+json" },
      cache: "no-store",
    });
    if (!res.ok) return null;
    const rel = await res.json();
    const assets = Array.isArray(rel.assets) ? rel.assets : [];
    const apkAssets = assets.filter(
      (a) =>
        a &&
        typeof a.name === "string" &&
        a.name.toLowerCase().endsWith(".apk") &&
        isSafeGitHubUrl(a.browser_download_url)
    );
    if (!apkAssets.length) return null;

    // Prefer signed release APK over debug APK when available
    const chosen =
      apkAssets.find((a) => a.name.toLowerCase() === "app-release.apk") ||
      apkAssets.find((a) => a.name.toLowerCase().includes("release")) ||
      apkAssets.find((a) => a.name.toLowerCase() === "app-debug.apk") ||
      apkAssets[0];

    const rawTag = String(rel.tag_name || "").trim();
    const cleanVersion = rawTag.replace(/^v/i, "") || "1.0";
    const sizeMb =
      typeof chosen.size === "number" && chosen.size > 0
        ? (chosen.size / (1024 * 1024)).toFixed(1) + " MB"
        : "";
    const dateStr =
      typeof rel.published_at === "string" ? rel.published_at.slice(0, 10) : "";
    const pageUrl = isSafeGitHubUrl(rel.html_url) ? rel.html_url : "";
    const isDebug = chosen.name.toLowerCase().includes("debug");

    return {
      appVersion: cleanVersion,
      apkUrl: chosen.browser_download_url,
      apkSizeText: sizeMb,
      apkUpdatedDate: dateStr,
      releaseNotes: typeof rel.body === "string" ? rel.body.trim() : "",
      releasePageUrl: pageUrl,
      sourceLabel: isDebug
        ? "آخر إصدار APK من GitHub Releases (نسخة تجريبية/تطويرية)."
        : "آخر إصدار APK رسمي موقّع من GitHub Releases.",
    };
  } catch {
    return null;
  }
}

async function resolveConfig() {
  try {
    const r = await fetch("/__/firebase/init.json", { cache: "no-store" });
    if (r.ok) {
      const cfg = await r.json();
      if (cfg && cfg.apiKey && cfg.projectId) return cfg;
    }
  } catch {}
  return FALLBACK_CONFIG;
}

function renderState() {
  const fs = state.firestoreData || {};
  const gh = state.githubRelease || null;

  const isLegalPage = Boolean($("legalBody"));
  if (isLegalPage) {
    const kind = document.body.dataset.legal;
    const text = kind === "privacy" ? fs.privacyPolicyAr : fs.termsAr;
    if (text && String(text).trim()) $("legalBody").textContent = String(text).trim();
    return;
  }

  if (fs.appName) $("appNameHeading").textContent = String(fs.appName);

  const fsApkUrl = String(fs.apkUrl || "").trim();
  const fsHasApk = fs.published !== false && isSafeHttps(fsApkUrl);

  const active = fsHasApk
    ? {
        appVersion: fs.appVersion ? String(fs.appVersion) : "1.0",
        apkUrl: fsApkUrl,
        apkSizeText: fs.apkSizeText ? String(fs.apkSizeText) : "—",
        apkUpdatedDate: fs.apkUpdatedDate ? String(fs.apkUpdatedDate) : "—",
        releaseNotes: fs.releaseNotes ? String(fs.releaseNotes).trim() : "",
        releasePageUrl: gh && gh.releasePageUrl ? gh.releasePageUrl : "",
        hint: "الملف جاهز للتنزيل المباشر دون تسجيل دخول — رابط آمن (HTTPS).",
      }
    : gh
      ? {
          appVersion: gh.appVersion,
          apkUrl: gh.apkUrl,
          apkSizeText: gh.apkSizeText || "—",
          apkUpdatedDate: gh.apkUpdatedDate || "—",
          releaseNotes: gh.releaseNotes,
          releasePageUrl: gh.releasePageUrl,
          hint: gh.sourceLabel + " التحميل مباشر دون تسجيل دخول.",
        }
      : {
          appVersion: fs.appVersion ? String(fs.appVersion) : "1.0",
          apkUrl: "",
          apkSizeText: fs.apkSizeText ? String(fs.apkSizeText) : "قريبًا",
          apkUpdatedDate: fs.apkUpdatedDate ? String(fs.apkUpdatedDate) : "—",
          releaseNotes: fs.releaseNotes ? String(fs.releaseNotes).trim() : "",
          releasePageUrl: "",
          hint: "لم يُنشر ملف APK بعد. بمجرد نشر إصدار على GitHub Releases أو من لوحة الإدارة سيتحول هذا الزر تلقائيًا إلى «تنزيل APK».",
        };

  $("metaVersion").textContent = active.appVersion;
  $("metaSize").textContent = active.apkSizeText;
  $("metaDate").textContent = active.apkUpdatedDate;
  if (active.releaseNotes) {
    $("releaseNotesText").textContent = active.releaseNotes;
  }

  const downloadBtn = $("downloadBtn");
  const comingSoon = $("comingSoonBadge");
  if (active.apkUrl && isSafeHttps(active.apkUrl)) {
    downloadBtn.href = active.apkUrl;
    downloadBtn.textContent = "⬇️ تنزيل APK (v" + active.appVersion + ")";
    downloadBtn.classList.remove("hidden");
    comingSoon.classList.add("hidden");
  } else {
    downloadBtn.classList.add("hidden");
    downloadBtn.removeAttribute("href");
    comingSoon.classList.remove("hidden");
  }
  $("statusHint").textContent = active.hint;

  const releaseLink = $("releasePageLink");
  if (releaseLink) {
    if (active.releasePageUrl && isSafeGitHubUrl(active.releasePageUrl)) {
      releaseLink.href = active.releasePageUrl;
      releaseLink.classList.remove("hidden");
    } else {
      releaseLink.classList.add("hidden");
      releaseLink.removeAttribute("href");
    }
  }

  renderGallery(fs.appScreenshots);
}

async function boot() {
  bindStaticUi();
  if (!$("legalBody")) renderGallery(DEFAULT_SHOTS);

  // Fetch latest GitHub Release APK in parallel with Firebase init (no login required)
  if (!$("legalBody")) {
    fetchLatestGitHubRelease().then((rel) => {
      if (rel) {
        state.githubRelease = rel;
        renderState();
      }
    });
  }

  try {
    const cfg = await resolveConfig();
    const app = initializeApp(cfg);
    const db = getFirestore(app, DATABASE_ID);
    onSnapshot(
      doc(db, "public_release", "latest"),
      (snap) => {
        state.firestoreData = snap.exists() ? snap.data() : null;
        renderState();
      },
      () => {
        renderState();
      }
    );
  } catch {
    renderState();
  }
}

boot();
