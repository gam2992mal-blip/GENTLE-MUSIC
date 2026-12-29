import { isValidHttpsUrl } from "./importer.js";

export const HOME_SECTION_LABELS = {
  continue: "استكمال الاستماع",
  latest: "أحدث الأغاني",
  egypt: "أشهر الأغاني المصرية",
  arabic_global: "الأغاني العربية والعالمية",
  trending: "الترند داخل التطبيق",
  most_played: "الأكثر استماعًا",
  albums: "أحدث الألبومات",
  artists: "الفنانون المفضلون",
  recommended: "مقترحة لك",
  daily: "قوائمك اليومية",
};

export const DEFAULT_HOME_SECTIONS = Object.keys(HOME_SECTION_LABELS);

export const ROLE_LABELS = {
  owner: "مدير رئيسي (Owner)",
  admin: "مدير عام (Admin)",
  content_mod: "مشرف محتوى",
  support_mod: "مشرف دعم",
};

export const PLACEMENT_LABELS = {
  home_banner: "بانر الرئيسية",
  player_interstitial: "بين الأغاني بالمشغل",
  library_card: "بطاقة داخل المكتبة",
  splash: "شاشة الترحيب",
};

export function tsToMillis(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  if (typeof ts === "number") return ts;
  return 0;
}

export function fmtDateTime(ts) {
  const ms = tsToMillis(ts);
  if (!ms) return "—";
  try {
    return new Date(ms).toLocaleString("ar-EG", {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    });
  } catch {
    return "—";
  }
}

export function toDatetimeLocalValue(ts) {
  const ms = tsToMillis(ts);
  if (!ms) return "";
  const d = new Date(ms);
  const pad = (n) => String(n).padStart(2, "0");
  return d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate()) + "T" + pad(d.getHours()) + ":" + pad(d.getMinutes());
}

export function computeBuckets(mode, state) {
  const now = new Date();
  const buckets = [];
  if (mode === "monthly") {
    for (let i = 5; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
      buckets.push({
        key: d.getFullYear() + "-" + (d.getMonth() + 1),
        label: d.toLocaleDateString("ar-EG", { month: "short" }),
        start: d.getTime(),
        end: new Date(d.getFullYear(), d.getMonth() + 1, 1).getTime(),
        users: 0,
        tracks: 0,
        payments: 0,
      });
    }
  } else {
    for (let i = 6; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      buckets.push({
        key: d.toISOString().slice(0, 10),
        label: d.toLocaleDateString("ar-EG", { weekday: "short", day: "numeric" }),
        start: d.getTime(),
        end: d.getTime() + 86400000,
        users: 0,
        tracks: 0,
        payments: 0,
      });
    }
  }

  const bump = (list, field) => {
    (list || []).forEach((item) => {
      const ms = tsToMillis(item.createdAt);
      if (!ms) return;
      const b = buckets.find((x) => ms >= x.start && ms < x.end);
      if (b) b[field]++;
    });
  };
  bump(state.users, "users");
  bump(state.tracks, "tracks");
  bump(state.payments, "payments");
  return buckets;
}

export function drawPeriodChart(canvas, buckets) {
  if (!canvas) return;
  const rect = canvas.parentElement.getBoundingClientRect();
  const w = Math.max(260, Math.round(rect.width));
  const h = 210;
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, w, h);

  const maxVal = Math.max(1, ...buckets.flatMap((b) => [b.users, b.tracks, b.payments]));
  const slot = w / Math.max(1, buckets.length);
  const groupW = Math.min(48, slot * 0.68);
  const barW = Math.max(6, Math.floor((groupW - 4) / 3));
  const topPad = 24;
  const botPad = 36;

  ctx.strokeStyle = "rgba(255,255,255,0.08)";
  ctx.beginPath();
  ctx.moveTo(0, h - botPad);
  ctx.lineTo(w, h - botPad);
  ctx.stroke();

  const colors = ["#a855f7", "#38bdf8", "#22c55e"];
  buckets.forEach((b, i) => {
    const cx = i * slot + slot / 2;
    const vals = [b.users, b.tracks, b.payments];
    vals.forEach((v, j) => {
      const bh = v === 0 ? 3 : Math.max(8, (v / maxVal) * (h - topPad - botPad));
      const x = cx - groupW / 2 + j * (barW + 2);
      const y = h - botPad - bh;
      ctx.fillStyle = v === 0 ? "rgba(255,255,255,0.08)" : colors[j];
      ctx.fillRect(x, y, barW, bh);
    });
    ctx.fillStyle = "#9c8db8";
    ctx.font = "11px Cairo, sans-serif";
    ctx.textAlign = "center";
    ctx.fillText(b.label, cx, h - 12);
  });

  // Legend
  const legend = [
    ["مستخدمون", colors[0]],
    ["أغاني", colors[1]],
    ["طلبات دفع", colors[2]],
  ];
  let lx = w - 12;
  ctx.font = "11px Cairo, sans-serif";
  legend.forEach(([lbl, col]) => {
    ctx.fillStyle = col;
    ctx.fillRect(lx - 10, 4, 9, 9);
    ctx.fillStyle = "#d5cce6";
    ctx.textAlign = "right";
    ctx.fillText(lbl, lx - 14, 12);
    lx -= 78;
  });
}

export function buildBackupPayload(state, appConfig) {
  const stripDates = (obj) => {
    const out = {};
    Object.keys(obj || {}).forEach((k) => {
      if (k === "createdAt" || k === "updatedAt" || k === "scheduledPublishAt") return;
      out[k] = obj[k];
    });
    return out;
  };
  return {
    schemaVersion: 1,
    exportedAt: new Date().toISOString(),
    project: "GENTLE MUSIC",
    note: "نسخة احتياطية للمكتبة والإعدادات فقط — لا تتضمن بيانات شخصية أو كلمات مرور.",
    tracks: state.tracks.map(stripDates),
    albums: state.albums.map(stripDates),
    artists: state.artists.map(stripDates),
    ads: state.ads.map(stripDates),
    promo_codes: state.promoCodes.map(stripDates),
    app_config: appConfig ? stripDates(appConfig) : {},
  };
}

export function validateBackupPayload(raw) {
  if (!raw || typeof raw !== "object" || raw.project !== "GENTLE MUSIC") {
    throw new Error("ملف النسخة الاحتياطية غير صالح أو لا يخص مشروع GENTLE MUSIC.");
  }
  const safeArr = (k) => (Array.isArray(raw[k]) ? raw[k].slice(0, 500) : []);
  const tracks = safeArr("tracks").filter((t) => {
    if (!t || !t.title || !t.artistName || !t.rightsHolder || !t.audioUrl) return false;
    return String(t.audioUrl).startsWith("https://") || String(t.audioUrl).startsWith("local://synth/");
  });
  const albums = safeArr("albums").filter((a) => a && a.title && a.artistName);
  const artists = safeArr("artists").filter((a) => a && a.name);
  const ads = safeArr("ads").filter((a) => a && a.title && a.advertiserName && (!a.mediaUrl || isValidHttpsUrl(a.mediaUrl)));
  const promo_codes = safeArr("promo_codes").filter((p) => p && p.code && Number(p.discountPercent) >= 1 && Number(p.discountPercent) <= 100);
  return { tracks, albums, artists, ads, promo_codes, app_config: raw.app_config && typeof raw.app_config === "object" ? raw.app_config : null };
}
