import { initializeApp } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js";
import { getAuth, GoogleAuthProvider, signInWithPopup, signOut, onAuthStateChanged } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  serverTimestamp,
  Timestamp,
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";
import { getStorage, ref as storageRef, uploadBytesResumable, getDownloadURL } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-storage.js";
import { detectLink, fetchImportPreview, isValidHttpsUrl } from "./importer.js?v=20261230-1";
import {
  HOME_SECTION_LABELS,
  DEFAULT_HOME_SECTIONS,
  ROLE_LABELS,
  PLACEMENT_LABELS,
  tsToMillis,
  fmtDateTime,
  toDatetimeLocalValue,
  computeBuckets,
  drawPeriodChart,
  buildBackupPayload,
  validateBackupPayload,
} from "./admin_ops.js";

// Public Firebase client config matching the Android app project (NO private secrets or admin emails).
const FALLBACK_CONFIG = {
  apiKey: "AIzaSyAIQLXEW3Nx-7jAvFbF2rewzSp2owgODa0",
  authDomain: "gen-lang-client-0023277448.firebaseapp.com",
  projectId: "gen-lang-client-0023277448",
  storageBucket: "gen-lang-client-0023277448.firebasestorage.app",
  messagingSenderId: "860387964883",
};
const DATABASE_ID = "ai-studio-android-gentlemu-e269cfc1-f1d7-452f-9451-48df438312fe";

const $ = (id) => document.getElementById(id);
const el = (tag, text, cls) => {
  const node = document.createElement(tag);
  if (text !== undefined && text !== null) node.textContent = String(text);
  if (cls) node.className = cls;
  return node;
};
const docId = (p) => p + "_" + Date.now() + "_" + Math.random().toString(36).slice(2, 7);
const fmtDur = (sec) => {
  const s = Math.max(0, Number(sec || 0));
  return s ? Math.floor(s / 60) + ":" + String(Math.floor(s % 60)).padStart(2, "0") : "—";
};

function makeThumb(url, text, round = false) {
  if (url && isValidHttpsUrl(url)) {
    const img = document.createElement("img");
    img.src = url;
    img.alt = text || "";
    img.className = round ? "thumb round" : "thumb";
    img.loading = "lazy";
    return img;
  }
  return el("div", (text || "G").trim().charAt(0).toUpperCase(), round ? "thumb round" : "thumb");
}

function toast(msg, type = "") {
  const t = el("div", msg, "toast" + (type ? " " + type : ""));
  $("toastContainer").appendChild(t);
  setTimeout(() => t.remove(), 4200);
}

function confirmAction(title, message, okLabel = "تأكيد") {
  return new Promise((resolve) => {
    $("confirmTitle").textContent = title;
    $("confirmMessage").textContent = message;
    $("confirmOkBtn").textContent = okLabel;
    $("confirmModal").classList.remove("hidden");
    const done = (ans) => {
      $("confirmModal").classList.add("hidden");
      $("confirmOkBtn").onclick = null;
      $("confirmCancelBtn").onclick = null;
      resolve(ans);
    };
    $("confirmOkBtn").onclick = () => done(true);
    $("confirmCancelBtn").onclick = () => done(false);
  });
}

async function resolveFirebaseConfig() {
  try {
    const r = await fetch("/__/firebase/init.json", { cache: "no-store" });
    if (r.ok) {
      const cfg = await r.json();
      if (cfg && cfg.apiKey && cfg.projectId) return cfg;
    }
  } catch {}
  return FALLBACK_CONFIG;
}

const PAGE_TITLES = {
  stats: "الرئيسية والإحصائيات",
  tracks: "الأغاني والرفع والجدولة",
  albums: "إدارة الألبومات",
  artists: "إدارة المطربين",
  import: "استيراد الروابط المصرح بها",
  appcontrol: "التحكم في التطبيق",
  users: "المستخدمون والمشرفون",
  payments: "الاشتراكات والمدفوعات",
  ads: "الإعلانات وأكواد الخصم",
  reports: "الخصوصية وحقوق النشر",
  release: "إدارة إصدار التطبيق",
  backup: "النسخ الاحتياطي وسجل العمليات",
};

let auth, db, storage;
let currentAdmin = null;
let currentRole = "";
let unsubs = [];
let editingTrackId = null;
let parsedBackup = null;
let statsMode = "daily";

const state = {
  users: [],
  admins: [],
  tracks: [],
  albums: [],
  artists: [],
  payments: [],
  ads: [],
  promoCodes: [],
  reports: [],
  importLogs: [],
  auditLogs: [],
  appConfig: null,
  sectionOrder: [...DEFAULT_HOME_SECTIONS],
  pendingPreview: null,
  lastImportUrl: "",
};

const isOwner = () => currentRole === "owner";
const canContent = () => ["owner", "admin", "content_mod"].includes(currentRole);
const canSupport = () => ["owner", "admin", "support_mod"].includes(currentRole);

function clearListeners() {
  unsubs.forEach((f) => { try { f(); } catch {} });
  unsubs = [];
}

function applyRoleVisibility() {
  document.querySelectorAll(".nav-btn").forEach((b) => {
    const allowed = (b.dataset.roles || "").split(",");
    b.classList.toggle("hidden", !allowed.includes(currentRole));
  });
  $("adminsCard").classList.toggle("hidden", !isOwner());
  $("quickImportBtn").classList.toggle("hidden", !canContent());
  $("quickUploadBtn").classList.toggle("hidden", !canContent());
}

function switchTab(tab) {
  const btn = document.querySelector('.nav-btn[data-tab="' + tab + '"]');
  if (btn && btn.classList.contains("hidden")) tab = "stats";
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
  document.querySelectorAll("main section").forEach((s) => s.classList.toggle("hidden", s.id !== "tab-" + tab));
  $("pageTitle").textContent = PAGE_TITLES[tab] || "لوحة الإدارة";
  $("sidebar").classList.remove("open");
  $("drawerBackdrop").classList.remove("open");
  if (tab === "stats") setTimeout(() => drawPeriodChart($("periodChart"), computeBuckets(statsMode, state)), 40);
}

async function logAudit(action, target) {
  if (!currentAdmin) return;
  try {
    await setDoc(doc(db, "audit_logs", docId("aud")), {
      adminId: currentAdmin.uid,
      action: String(action).slice(0, 120),
      target: String(target).slice(0, 160),
      createdAt: serverTimestamp(),
    });
  } catch {}
}

async function verifyServerAdmin(user) {
  try {
    const s = await getDoc(doc(db, "admins", user.uid));
    if (s.exists()) {
      const r = s.data().role || "admin";
      if (["owner", "admin", "content_mod", "support_mod"].includes(r)) return { ok: true, role: r };
    }
  } catch {}
  try {
    await getDoc(doc(db, "admin_stats", "summary"));
    return { ok: true, role: "owner" };
  } catch {
    return { ok: false, role: "" };
  }
}

async function uploadMedia(file, folder, maxBytes, barEl, statusEl) {
  if (!file) return null;
  if (folder === "licensed_audio" && !file.type.startsWith("audio/")) throw new Error("يُسمح فقط بملفات الصوت المرخّصة.");
  if (folder === "licensed_covers" && !file.type.startsWith("image/")) throw new Error("يُسمح فقط بملفات الصور.");
  if (file.size > maxBytes) throw new Error("حجم الملف يتجاوز الحد المسموح.");
  const safeName = file.name.replace(/[^a-zA-Z0-9._-]/g, "_").slice(-60);
  const task = uploadBytesResumable(storageRef(storage, folder + "/" + Date.now() + "_" + safeName), file, { contentType: file.type });
  return new Promise((resolve, reject) => {
    task.on(
      "state_changed",
      (snap) => {
        const pct = Math.round((snap.bytesTransferred / Math.max(1, snap.totalBytes)) * 100);
        if (barEl) barEl.style.width = pct + "%";
        if (statusEl) statusEl.textContent = "جارٍ الرفع: " + pct + "%";
      },
      (err) => {
        if (statusEl) statusEl.textContent = "تعذر الرفع — فعّل Firebase Storage وقواعد الكتابة للمديرين.";
        reject(err);
      },
      async () => {
        const url = await getDownloadURL(task.snapshot.ref);
        if (statusEl) statusEl.textContent = "تم الرفع بنجاح ✓";
        resolve(url);
      }
    );
  });
}

function renderStats() {
  const totalPlays = state.tracks.reduce((a, t) => a + Number(t.playCount || 0), 0);
  const prem = state.users.filter((u) => u.premiumActive).length;
  const pendingPay = state.payments.filter((p) => p.status === "pending").length;
  const openRep = state.reports.filter((r) => r.status === "open").length;
  const rev = state.payments.filter((p) => p.status === "approved").reduce((a, p) => a + Number(p.amountEgp || 0), 0);

  $("statUsers").textContent = state.users.length;
  $("statPremium").textContent = prem;
  $("statNewOrders").textContent = pendingPay;
  $("statTracks").textContent = state.tracks.length;
  $("statAlbums").textContent = state.albums.length;
  $("statArtists").textContent = state.artists.length;
  $("statPlays").textContent = totalPlays;
  $("statRevenue").textContent = rev + " ج.م";

  $("badgePendingPay").textContent = String(pendingPay);
  $("badgePendingPay").classList.toggle("hidden", pendingPay === 0);
  $("badgeOpenRep").textContent = String(openRep);
  $("badgeOpenRep").classList.toggle("hidden", openRep === 0);

  $("chartTitle").textContent = statsMode === "monthly" ? "النشاط الشهري (آخر 6 شهور)" : "النشاط اليومي (آخر 7 أيام)";
  drawPeriodChart($("periodChart"), computeBuckets(statsMode, state));

  const topBox = $("topTracksBox");
  topBox.textContent = "";
  const top = [...state.tracks].sort((a, b) => Number(b.playCount || 0) - Number(a.playCount || 0)).slice(0, 6);
  if (!top.length) topBox.appendChild(el("div", "لا توجد مقاطع بعد.", "topbar-sub"));
  top.forEach((t) => {
    const row = el("div", "", "preview-item");
    row.appendChild(makeThumb(t.coverUrl, t.title));
    const info = el("div");
    info.style.flex = "1";
    info.appendChild(el("div", t.title || "—"));
    info.appendChild(el("div", (t.artistName || "—") + " • " + (t.licenseStatus || "—"), "topbar-sub"));
    row.appendChild(info);
    row.appendChild(el("span", (t.playCount || 0) + " استماع", "badge sky"));
    topBox.appendChild(row);
  });
}

function renderTracks() {
  const q = ($("trackSearch").value || "").trim().toLowerCase();
  const st = $("trackStatusFilter").value || "all";
  const tbody = $("tracksTable");
  tbody.textContent = "";

  const list = state.tracks
    .filter((t) => {
      const matchQ = !q || (t.title || "").toLowerCase().includes(q) || (t.artistName || "").toLowerCase().includes(q);
      const isSched = !t.published && Boolean(t.scheduledPublishAt);
      const matchSt = st === "all" ||
        (st === "published" && t.published) ||
        (st === "draft" && !t.published && !isSched) ||
        (st === "scheduled" && isSched) ||
        (st === "featured" && t.featured);
      return matchQ && matchSt;
    })
    .sort((a, b) => Number(a.sortOrder ?? 100) - Number(b.sortOrder ?? 100));

  if (!list.length) {
    const tr = document.createElement("tr");
    const td = el("td", "لا توجد مقاطع مطابقة.", "topbar-sub");
    td.colSpan = 7;
    tr.appendChild(td);
    tbody.appendChild(tr);
    return;
  }

  list.forEach((t) => {
    const tr = document.createElement("tr");
    const tdC = document.createElement("td");
    tdC.appendChild(makeThumb(t.coverUrl, t.title));
    tr.appendChild(tdC);

    const tdT = document.createElement("td");
    tdT.appendChild(el("div", t.title || "—"));
    tdT.appendChild(el("div", (t.artistName || "—") + (t.sourcePlatform ? " • " + t.sourcePlatform : ""), "topbar-sub"));
    tr.appendChild(tdT);

    tr.appendChild(el("td", (t.licenseStatus || "—") + " / " + (t.rightsHolder || "—")));

    const tdSt = document.createElement("td");
    tdSt.appendChild(el("span", t.published ? "منشور" : (t.scheduledPublishAt ? "مجدول" : "مسودة"), t.published ? "badge green" : (t.scheduledPublishAt ? "badge sky" : "badge gold")));
    if (t.featured) {
      tdSt.appendChild(document.createTextNode(" "));
      tdSt.appendChild(el("span", "مميز", "badge"));
    }
    if (t.scheduledPublishAt && !t.published) {
      tdSt.appendChild(el("div", fmtDateTime(t.scheduledPublishAt), "topbar-sub"));
    }
    tr.appendChild(tdSt);

    tr.appendChild(el("td", String(t.sortOrder ?? 100)));
    tr.appendChild(el("td", String(t.playCount || 0)));

    const tdAct = document.createElement("td");
    const wrap = el("div", "", "row");
    const editBtn = el("button", "تعديل", "btn secondary sm");
    editBtn.onclick = () => openEditTrack(t);
    const delBtn = el("button", "حذف", "btn red sm");
    delBtn.onclick = async () => {
      if (!(await confirmAction("حذف الأغنية", "هل أنت متأكد من حذف «" + (t.title || "") + "» نهائيًا من التطبيق؟", "نعم، احذف"))) return;
      await deleteDoc(doc(db, "tracks", t.id));
      logAudit("delete_track", t.title || t.id);
      toast("تم حذف الأغنية", "success");
    };
    wrap.append(editBtn, delBtn);
    tdAct.appendChild(wrap);
    tr.appendChild(tdAct);
    tbody.appendChild(tr);
  });
}

function openEditTrack(t) {
  editingTrackId = t.id;
  $("etTitle").value = t.title || "";
  $("etArtist").value = t.artistName || "";
  $("etRights").value = t.rightsHolder || "";
  $("etLicense").value = t.licenseStatus || "pending";
  $("etSortOrder").value = t.sortOrder ?? 100;
  $("etScheduleAt").value = toDatetimeLocalValue(t.scheduledPublishAt);
  $("etAudioUrl").value = t.audioUrl || "";
  $("etCoverUrl").value = t.coverUrl || "";
  $("etPublished").checked = Boolean(t.published);
  $("etFeatured").checked = Boolean(t.featured);
  $("etPlayback").checked = t.playbackAllowed !== false;
  $("etDownload").checked = Boolean(t.downloadAllowed);
  $("editTrackModal").classList.remove("hidden");
}

function renderAlbums() {
  const tbody = $("albumsTable");
  tbody.textContent = "";
  [...state.albums].sort((a, b) => Number(a.sortOrder ?? 100) - Number(b.sortOrder ?? 100)).forEach((a) => {
    const tr = document.createElement("tr");
    const tdC = document.createElement("td");
    tdC.appendChild(makeThumb(a.coverUrl, a.title));
    tr.appendChild(tdC);
    tr.appendChild(el("td", a.title || "—"));
    tr.appendChild(el("td", a.artistName || "—"));
    tr.appendChild(el("td", String(a.sortOrder ?? 100)));
    const tdS = document.createElement("td");
    tdS.appendChild(el("span", a.published ? "منشور" : "مخفي", a.published ? "badge green" : "badge muted"));
    if (a.featured) {
      tdS.appendChild(document.createTextNode(" "));
      tdS.appendChild(el("span", "مميز", "badge"));
    }
    tr.appendChild(tdS);
    const tdA = document.createElement("td");
    const wrap = el("div", "", "row");
    const fBtn = el("button", a.featured ? "إلغاء التمييز" : "تمييز", "btn secondary sm");
    fBtn.onclick = () => updateDoc(doc(db, "albums", a.id), { featured: !a.featured });
    const pBtn = el("button", a.published ? "إخفاء" : "نشر", "btn secondary sm");
    pBtn.onclick = () => updateDoc(doc(db, "albums", a.id), { published: !a.published });
    const dBtn = el("button", "حذف", "btn red sm");
    dBtn.onclick = async () => {
      if (!(await confirmAction("حذف الألبوم", "حذف «" + (a.title || "") + "»؟", "حذف"))) return;
      await deleteDoc(doc(db, "albums", a.id));
      logAudit("delete_album", a.title || a.id);
      toast("تم حذف الألبوم", "success");
    };
    wrap.append(fBtn, pBtn, dBtn);
    tdA.appendChild(wrap);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderArtists() {
  const tbody = $("artistsTable");
  tbody.textContent = "";
  state.artists.forEach((a) => {
    const tr = document.createElement("tr");
    const tdC = document.createElement("td");
    tdC.appendChild(makeThumb(a.avatarUrl, a.name, true));
    tr.appendChild(tdC);
    tr.appendChild(el("td", a.name || "—"));
    tr.appendChild(el("td", a.country || "—"));
    tr.appendChild(el("td", a.genre || "—"));
    const tdV = document.createElement("td");
    tdV.appendChild(el("span", a.verified ? "موثّق" : "عادي", a.verified ? "badge green" : "badge muted"));
    tr.appendChild(tdV);
    const tdA = document.createElement("td");
    const dBtn = el("button", "حذف", "btn red sm");
    dBtn.onclick = async () => {
      if (!(await confirmAction("حذف المطرب", "حذف «" + (a.name || "") + "»؟", "حذف"))) return;
      await deleteDoc(doc(db, "artists", a.id));
      logAudit("delete_artist", a.name || a.id);
      toast("تم حذف المطرب", "success");
    };
    tdA.appendChild(dBtn);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderSectionOrder() {
  const box = $("sectionOrderList");
  box.textContent = "";
  state.sectionOrder.forEach((key, idx) => {
    const row = el("div", "", "reorder-item");
    row.appendChild(el("div", (idx + 1) + ". " + (HOME_SECTION_LABELS[key] || key)));
    const btns = el("div", "", "row");
    const up = el("button", "▲", "btn secondary sm");
    up.disabled = idx === 0;
    up.onclick = () => {
      const arr = [...state.sectionOrder];
      [arr[idx - 1], arr[idx]] = [arr[idx], arr[idx - 1]];
      state.sectionOrder = arr;
      renderSectionOrder();
    };
    const dn = el("button", "▼", "btn secondary sm");
    dn.disabled = idx === state.sectionOrder.length - 1;
    dn.onclick = () => {
      const arr = [...state.sectionOrder];
      [arr[idx + 1], arr[idx]] = [arr[idx], arr[idx + 1]];
      state.sectionOrder = arr;
      renderSectionOrder();
    };
    btns.append(up, dn);
    row.appendChild(btns);
    box.appendChild(row);
  });
}

function renderAdmins() {
  const tbody = $("adminsTable");
  tbody.textContent = "";
  state.admins.forEach((a) => {
    const tr = document.createElement("tr");
    tr.appendChild(el("td", a.id));
    tr.appendChild(el("td", ROLE_LABELS[a.role] || a.role || "admin"));
    const tdA = document.createElement("td");
    const rm = el("button", "إزالة الصلاحية", "btn red sm");
    rm.onclick = async () => {
      if (a.id === currentAdmin.uid) return toast("لا يمكنك إزالة صلاحيتك أثناء جلستك الحالية.", "error");
      if (!(await confirmAction("إزالة مشرف", "إزالة صلاحيات الإدارة عن " + a.id + "؟", "إزالة"))) return;
      await deleteDoc(doc(db, "admins", a.id));
      logAudit("remove_admin", a.id);
      toast("تمت إزالة صلاحية المشرف", "success");
    };
    tdA.appendChild(rm);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderUsers() {
  const q = ($("userSearch").value || "").trim().toLowerCase();
  const tbody = $("usersTable");
  tbody.textContent = "";

  const sel = $("notifTarget");
  const prev = sel.value || "ALL";
  sel.textContent = "";
  const allOpt = el("option", "📢 جميع المستخدمين (" + state.users.length + ")");
  allOpt.value = "ALL";
  sel.appendChild(allOpt);
  state.users.forEach((u) => {
    const o = el("option", (u.email || u.id) + " (" + (u.role || "user") + ")");
    o.value = u.id;
    sel.appendChild(o);
  });
  sel.value = [...sel.options].some((o) => o.value === prev) ? prev : "ALL";

  state.users
    .filter((u) => !q || (u.email || "").toLowerCase().includes(q) || (u.id || "").toLowerCase().includes(q))
    .forEach((u) => {
      const tr = document.createElement("tr");
      const tdId = document.createElement("td");
      tdId.appendChild(el("div", u.email || "—"));
      tdId.appendChild(el("div", u.id, "topbar-sub"));
      tr.appendChild(tdId);
      tr.appendChild(el("td", ROLE_LABELS[u.role] || u.role || "user"));
      const tdP = document.createElement("td");
      tdP.appendChild(el("span", u.premiumActive ? "مفعّل" : "مجاني", u.premiumActive ? "badge gold" : "badge muted"));
      tr.appendChild(tdP);
      tr.appendChild(el("td", u.premiumPlan || "free"));
      const tdS = document.createElement("td");
      tdS.appendChild(el("span", u.suspended ? "معلّق" : "نشط", u.suspended ? "badge red" : "badge green"));
      tr.appendChild(tdS);
      const tdAct = document.createElement("td");
      const wrap = el("div", "", "row");
      const pBtn = el("button", u.premiumActive ? "إلغاء PRO" : "منح PRO", "btn gold sm");
      pBtn.onclick = async () => {
        await updateDoc(doc(db, "users", u.id), {
          premiumActive: !u.premiumActive,
          premiumPlan: !u.premiumActive ? "monthly" : "free",
          updatedAt: serverTimestamp(),
        });
        logAudit("toggle_premium", u.id);
        toast("تم تحديث الاشتراك");
      };
      const sBtn = el("button", u.suspended ? "فك التعليق" : "تعليق", "btn secondary sm");
      sBtn.onclick = async () => {
        await updateDoc(doc(db, "users", u.id), { suspended: !u.suspended, updatedAt: serverTimestamp() });
        logAudit("toggle_suspend", u.id);
        toast("تم تحديث حالة الحساب");
      };
      wrap.append(pBtn, sBtn);
      tdAct.appendChild(wrap);
      tr.appendChild(tdAct);
      tbody.appendChild(tr);
    });
}

function renderPayments() {
  const tbody = $("paymentsTable");
  tbody.textContent = "";
  if (!state.payments.length) {
    const tr = document.createElement("tr");
    const td = el("td", "لا توجد طلبات دفع حاليًا.", "topbar-sub");
    td.colSpan = 8;
    tr.appendChild(td);
    tbody.appendChild(tr);
    return;
  }
  state.payments.forEach((o) => {
    const tr = document.createElement("tr");
    tr.append(
      el("td", o.orderNumber || o.id),
      el("td", o.userEmail || o.userId || "—"),
      el("td", o.planType || "—"),
      el("td", (o.amountEgp || 0) + " ج.م"),
      el("td", o.paymentMethod || "—"),
      el("td", o.referenceNumber || "—")
    );
    const tdSt = document.createElement("td");
    tdSt.appendChild(el("span", o.status || "pending", o.status === "approved" ? "badge green" : o.status === "rejected" ? "badge red" : "badge gold"));
    tr.appendChild(tdSt);
    const tdA = document.createElement("td");
    if (o.status === "pending") {
      const wrap = el("div", "", "row");
      const ok = el("button", "قبول", "btn green sm");
      ok.onclick = async () => {
        await updateDoc(doc(db, "payment_orders", o.id), { status: "approved", adminNote: "مقبول من لوحة الإدارة", updatedAt: serverTimestamp() });
        await updateDoc(doc(db, "users", o.userId), { premiumActive: true, premiumPlan: o.planType || "monthly", updatedAt: serverTimestamp() });
        await setDoc(doc(db, "users", o.userId, "notifications", docId("ntf")), {
          title: "تم تفعيل اشتراك Gentle Premium",
          body: "تم قبول الطلب " + (o.orderNumber || "") + " وتفعيل باقة " + (o.planType || "monthly") + ".",
          read: false,
          createdAt: serverTimestamp(),
        });
        logAudit("approve_payment", o.orderNumber || o.id);
        toast("تم قبول الطلب وتفعيل الاشتراك", "success");
      };
      const no = el("button", "رفض", "btn red sm");
      no.onclick = async () => {
        await updateDoc(doc(db, "payment_orders", o.id), { status: "rejected", adminNote: "مرفوض", updatedAt: serverTimestamp() });
        logAudit("reject_payment", o.orderNumber || o.id);
        toast("تم رفض الطلب");
      };
      wrap.append(ok, no);
      tdA.appendChild(wrap);
    }
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderAds() {
  const tbody = $("adsTable");
  tbody.textContent = "";
  state.ads.forEach((a) => {
    const tr = document.createElement("tr");
    tr.append(
      el("td", a.title || "—"),
      el("td", a.advertiserName || "—"),
      el("td", a.adType || "image"),
      el("td", PLACEMENT_LABELS[a.placement] || "بانر الرئيسية"),
      el("td", (a.impressions || 0) + " / " + (a.clicks || 0))
    );
    const tdS = document.createElement("td");
    tdS.appendChild(el("span", a.active ? "نشط" : "متوقف", a.active ? "badge green" : "badge muted"));
    tr.appendChild(tdS);
    const tdA = document.createElement("td");
    const wrap = el("div", "", "row");
    const tBtn = el("button", a.active ? "إيقاف" : "تفعيل", "btn secondary sm");
    tBtn.onclick = () => updateDoc(doc(db, "ads", a.id), { active: !a.active, updatedAt: serverTimestamp() });
    const dBtn = el("button", "حذف", "btn red sm");
    dBtn.onclick = async () => {
      if (!(await confirmAction("حذف الإعلان", "حذف الحملة «" + (a.title || "") + "»؟", "حذف"))) return;
      await deleteDoc(doc(db, "ads", a.id));
      toast("تم حذف الإعلان", "success");
    };
    wrap.append(tBtn, dBtn);
    tdA.appendChild(wrap);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderPromos() {
  const tbody = $("promoTable");
  tbody.textContent = "";
  state.promoCodes.forEach((p) => {
    const tr = document.createElement("tr");
    tr.append(el("td", p.code || p.id), el("td", (p.discountPercent || 0) + "%"), el("td", p.planScope || "all"), el("td", (p.usedCount || 0) + " / " + (p.maxUses || "∞")));
    const tdS = document.createElement("td");
    tdS.appendChild(el("span", p.active ? "مفعّل" : "موقوف", p.active ? "badge green" : "badge muted"));
    tr.appendChild(tdS);
    const tdA = document.createElement("td");
    const wrap = el("div", "", "row");
    if (isOwner()) {
      const tog = el("button", p.active ? "إيقاف" : "تفعيل", "btn secondary sm");
      tog.onclick = () => updateDoc(doc(db, "promo_codes", p.id), { active: !p.active, updatedAt: serverTimestamp() });
      const del = el("button", "حذف", "btn red sm");
      del.onclick = async () => {
        if (!(await confirmAction("حذف كود الخصم", "حذف الكود " + p.code + "؟", "حذف"))) return;
        await deleteDoc(doc(db, "promo_codes", p.id));
        logAudit("delete_promo", p.code || p.id);
        toast("تم حذف كود الخصم");
      };
      wrap.append(tog, del);
    }
    tdA.appendChild(wrap);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderReports() {
  const tbody = $("reportsTable");
  tbody.textContent = "";
  if (!state.reports.length) {
    const tr = document.createElement("tr");
    const td = el("td", "لا توجد بلاغات حاليًا.", "topbar-sub");
    td.colSpan = 6;
    tr.appendChild(td);
    tbody.appendChild(tr);
    return;
  }
  state.reports.forEach((r) => {
    const tr = document.createElement("tr");
    tr.append(
      el("td", r.targetType === "copyright" ? "حقوق ملكية" : (r.targetType || "—")),
      el("td", (r.trackTitle || r.targetId || "—") + (r.rightsOwnerName ? " / " + r.rightsOwnerName : "")),
      el("td", r.reason || "—"),
      el("td", [r.contactInfo, r.evidenceUrl].filter(Boolean).join(" | ") || "—")
    );
    const tdS = document.createElement("td");
    tdS.appendChild(el("span", r.status || "open", r.status === "resolved" ? "badge green" : r.status === "dismissed" ? "badge muted" : "badge gold"));
    tr.appendChild(tdS);
    const tdA = document.createElement("td");
    const wrap = el("div", "", "row");
    if (r.status === "open") {
      const ok = el("button", "تم الحل", "btn green sm");
      ok.onclick = () => updateDoc(doc(db, "reports", r.id), { status: "resolved", updatedAt: serverTimestamp() });
      const dis = el("button", "إغلاق", "btn secondary sm");
      dis.onclick = () => updateDoc(doc(db, "reports", r.id), { status: "dismissed", updatedAt: serverTimestamp() });
      wrap.append(ok, dis);
    }
    tdA.appendChild(wrap);
    tr.appendChild(tdA);
    tbody.appendChild(tr);
  });
}

function renderImportLogs() {
  const tbody = $("importLogsTable");
  tbody.textContent = "";
  [...state.importLogs].sort((a, b) => tsToMillis(b.createdAt) - tsToMillis(a.createdAt)).slice(0, 40).forEach((l) => {
    const tr = document.createElement("tr");
    tr.append(el("td", l.sourcePlatform || "—"), el("td", l.contentType || "—"), el("td", l.title || "—"), el("td", String(l.addedCount || 0)), el("td", String(l.skippedDuplicates || 0)));
    const tdS = document.createElement("td");
    tdS.appendChild(el("span", l.status || "—", l.status === "success" ? "badge green" : l.status === "blocked" ? "badge red" : "badge gold"));
    tr.appendChild(tdS);
    tr.appendChild(el("td", l.message || "—"));
    tbody.appendChild(tr);
  });
}

function renderAuditLogs() {
  const tbody = $("auditLogsTable");
  tbody.textContent = "";
  [...state.auditLogs].sort((a, b) => tsToMillis(b.createdAt) - tsToMillis(a.createdAt)).slice(0, 80).forEach((l) => {
    const tr = document.createElement("tr");
    tr.append(el("td", l.adminId || "—"), el("td", l.action || "—"), el("td", l.target || "—"), el("td", fmtDateTime(l.createdAt)));
    tbody.appendChild(tr);
  });
}

function isDuplicateTrack(c) {
  const ext = (c.externalId || "").trim().toLowerCase();
  const src = (c.audioUrl || "").trim().toLowerCase();
  const key = ((c.title || "") + "|" + (c.artistName || "")).trim().toLowerCase();
  return state.tracks.some((t) => {
    if (ext && (t.externalId || "").trim().toLowerCase() === ext) return true;
    if (src && (t.audioUrl || "").trim().toLowerCase() === src && !src.startsWith("local://")) return true;
    return key.length > 2 && ((t.title || "") + "|" + (t.artistName || "")).trim().toLowerCase() === key;
  });
}

function attachListeners() {
  clearListeners();
  const sub = (col, handler) => unsubs.push(onSnapshot(collection(db, col), handler, () => {}));

  sub("tracks", (s) => { state.tracks = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderTracks(); renderStats(); });
  sub("albums", (s) => { state.albums = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderAlbums(); renderStats(); });
  sub("artists", (s) => { state.artists = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderArtists(); renderStats(); });
  sub("ads", (s) => { state.ads = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderAds(); renderStats(); });
  sub("import_logs", (s) => { state.importLogs = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderImportLogs(); });
  sub("audit_logs", (s) => { state.auditLogs = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderAuditLogs(); });
  sub("admins", (s) => { state.admins = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderAdmins(); });
  sub("promo_codes", (s) => { state.promoCodes = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderPromos(); });

  if (canSupport()) {
    sub("users", (s) => { state.users = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderUsers(); renderStats(); });
    sub("payment_orders", (s) => { state.payments = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderPayments(); renderStats(); });
    sub("reports", (s) => { state.reports = s.docs.map((d) => ({ id: d.id, ...d.data() })); renderReports(); renderStats(); });
  }

  unsubs.push(onSnapshot(doc(db, "app_config", "settings"), (s) => {
    if (!s.exists()) { renderSectionOrder(); return; }
    const c = s.data();
    state.appConfig = c;
    $("cfgBanner").value = c.announcementBanner || "";
    $("cfgBannerImage").value = c.bannerImageUrl || "";
    $("cfgInstapay").value = c.instapayHandle || "";
    $("cfgCash").value = c.cashInstructions || "";
    $("cfgVersion").value = c.appVersion || "1.0";
    $("cfgDownloadUrl").value = c.downloadUrl || "";
    $("cfgReleaseNotes").value = c.releaseNotes || "";
    $("cfgWeekly").value = c.weeklyPriceEgp ?? 29;
    $("cfgMonthly").value = c.monthlyPriceEgp ?? 79;
    $("cfgYearly").value = c.yearlyPriceEgp ?? 699;
    $("cfgInterval").value = c.adIntervalSongs ?? 3;
    $("cfgColor").value = c.primaryColorHex || "#a855f7";
    $("cfgMaintenance").checked = Boolean(c.maintenanceMode);
    $("cfgPrivacy").value = c.privacyPolicyAr || "";
    $("cfgTerms").value = c.termsAr || "";
    state.sectionOrder = Array.isArray(c.homeSectionOrder) && c.homeSectionOrder.length
      ? [...c.homeSectionOrder]
      : [...DEFAULT_HOME_SECTIONS];
    renderSectionOrder();
  }, () => {}));

  unsubs.push(onSnapshot(doc(db, "public_release", "latest"), (s) => {
    if (!s.exists()) return;
    const r = s.data();
    $("relAppName").value = r.appName || "GENTLE MUSIC – جنتل ميوزك";
    $("relVersion").value = r.appVersion || "1.0";
    $("relDate").value = r.apkUpdatedDate || new Date().toISOString().slice(0, 10);
    $("relApkUrl").value = r.apkUrl || "";
    $("relApkSize").value = r.apkSizeText || "";
    $("relNotes").value = r.releaseNotes || "";
    $("relScreenshots").value = Array.isArray(r.appScreenshots) ? r.appScreenshots.join("\n") : "";
    $("relPublished").checked = Boolean(r.published);
    const live = Boolean(r.published) && isValidHttpsUrl(r.apkUrl || "");
    $("relStatusBadge").textContent = live ? ("منشور: v" + (r.appVersion || "1.0")) : "قريبًا";
    $("relStatusBadge").className = live ? "badge green" : "badge gold";
  }, () => {}));
}

async function saveNewTrack(forceDraft) {
  const title = $("tTitle").value.trim();
  const artist = $("tArtist").value.trim();
  const rights = $("tRights").value.trim();
  const lic = forceDraft ? "pending" : $("tLicense").value;
  const confirmed = $("tLicenseOk").checked;
  const schedRaw = $("tScheduleAt").value;
  if (!title || !artist || !rights) return toast("أكمل اسم الأغنية والمطرب وصاحب الحقوق.", "error");
  try {
    let audioUrl = $("tUrl").value.trim();
    const audioFile = $("tAudioFile").files && $("tAudioFile").files[0];
    if (audioFile) audioUrl = await uploadMedia(audioFile, "licensed_audio", 50 * 1024 * 1024, $("audioUploadBar"), $("audioUploadStatus"));
    if (!audioUrl) audioUrl = "local://synth/" + docId("trk");
    if (!audioUrl.startsWith("https://") && !audioUrl.startsWith("local://synth/")) throw new Error("رابط الصوت يجب أن يبدأ بـ https:// أو local://synth/");

    let coverUrl = $("tCoverUrl").value.trim();
    const coverFile = $("tCoverFile").files && $("tCoverFile").files[0];
    if (coverFile) coverUrl = await uploadMedia(coverFile, "licensed_covers", 5 * 1024 * 1024, $("coverUploadBar"), $("coverUploadStatus"));
    if (coverUrl && !isValidHttpsUrl(coverUrl)) throw new Error("رابط الغلاف يجب أن يكون HTTPS.");

    const schedTs = schedRaw ? Timestamp.fromDate(new Date(schedRaw)) : null;
    const isFuture = schedTs && schedTs.toMillis() > Date.now();
    const published = !forceDraft && !isFuture && lic !== "pending" && confirmed;
    const id = docId("web");
    await setDoc(doc(db, "tracks", id), {
      title: title.slice(0, 120),
      artistName: artist.slice(0, 100),
      albumTitle: $("tAlbumTitle").value.trim().slice(0, 120),
      country: $("tCountry").value.trim().slice(0, 60) || "Egypt",
      genre: $("tGenre").value.trim().slice(0, 60) || "Pop",
      mood: $("tMood").value,
      mediaType: $("tType").value,
      durationSec: Math.max(0, Number($("tDuration").value || 180)),
      coverUrl: coverUrl || "",
      coverKey: "midnight",
      audioUrl,
      rightsHolder: rights.slice(0, 120),
      licenseStatus: lic,
      downloadAllowed: published && $("tDownloadOk").checked,
      playbackAllowed: $("tPlaybackOk").checked && lic !== "pending",
      featured: $("tFeatured").checked,
      sortOrder: Math.max(0, Number($("tSortOrder").value || 100)),
      scheduledPublishAt: schedTs,
      published,
      playCount: 0,
      trendScore: 0,
      accentHex: $("tAccent").value || "#a855f7",
      releaseYear: Number($("tYear").value || 2026),
      lyricsText: $("tLyrics").value.trim().slice(0, 12000),
      createdBy: currentAdmin.uid,
      sourcePlatform: $("tSourcePlatform").value.trim().slice(0, 40) || "admin_upload",
      sourceUrl: audioUrl.startsWith("https://") ? audioUrl : "",
      externalId: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    logAudit(published ? "publish_track" : (isFuture ? "schedule_track" : "save_draft_track"), title);
    $("tTitle").value = ""; $("tUrl").value = ""; $("tCoverUrl").value = ""; $("tLyrics").value = ""; $("tScheduleAt").value = "";
    $("tAudioFile").value = ""; $("tCoverFile").value = ""; $("tLicenseOk").checked = false;
    toast(published ? "تم نشر الأغنية المرخّصة ✓" : (isFuture ? "تمت جدولة النشر بنجاح" : "تم حفظ الأغنية كمسودة"), "success");
  } catch (e) {
    toast(e.message || "تعذر حفظ الأغنية", "error");
  }
}

function bindEvents() {
  document.querySelectorAll(".nav-btn").forEach((b) => b.addEventListener("click", () => switchTab(b.dataset.tab)));
  $("quickImportBtn").onclick = () => switchTab("import");
  $("quickUploadBtn").onclick = () => switchTab("tracks");
  $("menuToggle").onclick = () => { $("sidebar").classList.toggle("open"); $("drawerBackdrop").classList.toggle("open"); };
  $("drawerBackdrop").onclick = () => { $("sidebar").classList.remove("open"); $("drawerBackdrop").classList.remove("open"); };
  window.addEventListener("resize", () => { if (!$("tab-stats").classList.contains("hidden")) renderStats(); });

  $("statsDailyBtn").onclick = () => {
    statsMode = "daily";
    $("statsDailyBtn").classList.add("active");
    $("statsMonthlyBtn").classList.remove("active");
    renderStats();
  };
  $("statsMonthlyBtn").onclick = () => {
    statsMode = "monthly";
    $("statsMonthlyBtn").classList.add("active");
    $("statsDailyBtn").classList.remove("active");
    renderStats();
  };

  $("trackSearch").oninput = renderTracks;
  $("trackStatusFilter").onchange = renderTracks;
  $("userSearch").oninput = renderUsers;

  $("loginBtn").onclick = async () => {
    $("authError").classList.add("hidden");
    try { await signInWithPopup(auth, new GoogleAuthProvider()); }
    catch (e) { $("authError").textContent = "تعذر تسجيل الدخول: " + (e.message || e); $("authError").classList.remove("hidden"); }
  };
  $("logoutBtn").onclick = () => signOut(auth);

  $("addTrackBtn").onclick = () => saveNewTrack(false);
  $("saveDraftBtn").onclick = () => saveNewTrack(true);
  $("publishDueBtn").onclick = async () => {
    const due = state.tracks.filter((t) => !t.published && t.licenseStatus !== "pending" && t.scheduledPublishAt && tsToMillis(t.scheduledPublishAt) <= Date.now());
    if (!due.length) return toast("لا توجد مقاطع مجدولة مستحقة للنشر الآن.");
    for (const t of due) {
      await updateDoc(doc(db, "tracks", t.id), { published: true, updatedAt: serverTimestamp() });
      logAudit("publish_scheduled_track", t.title || t.id);
    }
    toast("تم نشر " + due.length + " مقطع مجدول ✓", "success");
  };

  $("closeEditTrackBtn").onclick = () => $("editTrackModal").classList.add("hidden");
  $("saveEditTrackBtn").onclick = async () => {
    if (!editingTrackId) return;
    const lic = $("etLicense").value;
    const pub = $("etPublished").checked && lic !== "pending";
    const audioUrl = $("etAudioUrl").value.trim();
    const coverUrl = $("etCoverUrl").value.trim();
    if (!audioUrl.startsWith("https://") && !audioUrl.startsWith("local://synth/")) return toast("رابط الصوت غير صالح.", "error");
    if (coverUrl && !isValidHttpsUrl(coverUrl)) return toast("رابط الغلاف يجب أن يكون HTTPS.", "error");
    const schedRaw = $("etScheduleAt").value;
    await updateDoc(doc(db, "tracks", editingTrackId), {
      title: $("etTitle").value.trim().slice(0, 120),
      artistName: $("etArtist").value.trim().slice(0, 100),
      rightsHolder: $("etRights").value.trim().slice(0, 120),
      licenseStatus: lic,
      sortOrder: Math.max(0, Number($("etSortOrder").value || 100)),
      scheduledPublishAt: schedRaw ? Timestamp.fromDate(new Date(schedRaw)) : null,
      audioUrl,
      coverUrl,
      published: pub,
      featured: $("etFeatured").checked,
      playbackAllowed: $("etPlayback").checked && lic !== "pending",
      downloadAllowed: pub && $("etDownload").checked,
      updatedAt: serverTimestamp(),
    });
    logAudit("edit_track", editingTrackId);
    $("editTrackModal").classList.add("hidden");
    toast("تم حفظ تعديلات الأغنية ✓", "success");
  };

  $("addAlbumBtn").onclick = async () => {
    const title = $("albTitle").value.trim();
    const artist = $("albArtist").value.trim();
    if (!title || !artist) return toast("أدخل اسم الألبوم والمطرب.", "error");
    try {
      let coverUrl = $("albCoverUrl").value.trim();
      const f = $("albCoverFile").files && $("albCoverFile").files[0];
      if (f) coverUrl = await uploadMedia(f, "licensed_covers", 5 * 1024 * 1024);
      if (coverUrl && !isValidHttpsUrl(coverUrl)) throw new Error("رابط الغلاف يجب أن يكون HTTPS.");
      await setDoc(doc(db, "albums", docId("alb")), {
        title: title.slice(0, 120), artistName: artist.slice(0, 100), country: $("albCountry").value.trim() || "Egypt",
        genre: $("albGenre").value.trim() || "Pop", releaseYear: Number($("albYear").value || 2026),
        sortOrder: Math.max(0, Number($("albSortOrder").value || 100)), featured: $("albFeatured").checked,
        coverUrl: coverUrl || "", coverKey: "egypt", published: $("albPublished").checked, createdAt: serverTimestamp(),
      });
      logAudit("add_album", title);
      $("albTitle").value = ""; $("albArtist").value = ""; $("albCoverUrl").value = ""; $("albCoverFile").value = "";
      toast("تم إضافة الألبوم ✓", "success");
    } catch (e) { toast(e.message || "تعذر إضافة الألبوم", "error"); }
  };

  $("addArtistBtn").onclick = async () => {
    const name = $("artName").value.trim();
    if (!name) return toast("أدخل اسم المطرب.", "error");
    try {
      let avatarUrl = $("artAvatarUrl").value.trim();
      const f = $("artAvatarFile").files && $("artAvatarFile").files[0];
      if (f) avatarUrl = await uploadMedia(f, "licensed_covers", 5 * 1024 * 1024);
      if (avatarUrl && !isValidHttpsUrl(avatarUrl)) throw new Error("رابط الصورة يجب أن يكون HTTPS.");
      await setDoc(doc(db, "artists", docId("art")), {
        name: name.slice(0, 100), country: $("artCountry").value.trim() || "Egypt", genre: $("artGenre").value.trim() || "Pop",
        bio: $("artBio").value.trim().slice(0, 600), avatarUrl: avatarUrl || "", coverKey: "egypt",
        verified: $("artVerified").checked, followersCount: 0, createdAt: serverTimestamp(),
      });
      logAudit("add_artist", name);
      $("artName").value = ""; $("artBio").value = ""; $("artAvatarUrl").value = ""; $("artAvatarFile").value = "";
      toast("تم إضافة المطرب ✓", "success");
    } catch (e) { toast(e.message || "تعذر إضافة المطرب", "error"); }
  };

  // Link Importer
  const showImp = (msg, cls = "") => { const b = $("impStatusBox"); b.className = "callout" + (cls ? " " + cls : ""); b.textContent = msg; b.classList.remove("hidden"); };
  $("impInspectBtn").onclick = async () => {
    const url = $("impUrl").value.trim();
    const info = detectLink(url);
    state.lastImportUrl = url;
    $("impPreviewCard").classList.add("hidden");
    $("impShareBtn").classList.toggle("hidden", !isValidHttpsUrl(url));
    showImp(info.message, info.supported ? "success" : (info.blocked ? "danger" : "warn"));
    if (info.blocked && currentAdmin) {
      await setDoc(doc(db, "import_logs", docId("imp")), {
        adminId: currentAdmin.uid, sourceUrl: url.slice(0, 800), sourcePlatform: info.platform, contentType: info.contentType || "track",
        status: "blocked", addedCount: 0, skippedDuplicates: 0, title: info.platform, message: info.message.slice(0, 500), createdAt: serverTimestamp(),
      }).catch(() => {});
    }
  };
  $("impPreviewBtn").onclick = async () => {
    const url = $("impUrl").value.trim();
    showImp("جارٍ جلب البيانات من المصدر الرسمي...");
    const res = await fetchImportPreview(url, { country: $("impCountry").value.trim() || "Egypt", spotifyToken: $("impSpotifyToken").value });
    if (!res.ok) return showImp(res.error, res.info.blocked ? "danger" : "warn");
    state.pendingPreview = res.preview;
    state.lastImportUrl = url;
    $("impShareBtn").classList.remove("hidden");
    showImp(res.preview.note, "success");
    $("impPrevTitle").textContent = res.preview.title;
    $("impPrevMeta").textContent = res.preview.sourcePlatform + " • " + res.preview.contentType + " • " + res.preview.tracks.length + " مقطع";
    const listBox = $("impPreviewList");
    listBox.textContent = "";
    res.preview.tracks.forEach((t) => {
      const dup = isDuplicateTrack(t);
      const row = el("div", "", "preview-item" + (dup ? " dup" : ""));
      row.appendChild(makeThumb(t.coverUrl, t.title));
      const d = el("div"); d.style.flex = "1";
      d.appendChild(el("div", t.title + " — " + t.artistName));
      d.appendChild(el("div", (t.albumTitle || "بدون ألبوم") + " • " + fmtDur(t.durationSec), "topbar-sub"));
      row.appendChild(d);
      row.appendChild(el("span", dup ? "مكرر" : (t.playbackAllowed ? "قابل للتشغيل" : "مرجع فقط"), dup ? "badge gold" : (t.playbackAllowed ? "badge green" : "badge muted")));
      listBox.appendChild(row);
    });
    $("impPreviewCard").classList.remove("hidden");
  };
  $("impShareBtn").onclick = async () => {
    const url = state.lastImportUrl || $("impUrl").value.trim();
    if (navigator.share) navigator.share({ title: "GENTLE MUSIC", url }).catch(() => {});
    else if (navigator.clipboard) { await navigator.clipboard.writeText(url); toast("تم نسخ الرابط", "success"); }
  };
  $("impConfirmAddBtn").onclick = async () => {
    const p = state.pendingPreview; if (!p) return;
    const confirmed = $("impConfirmLicense").checked;
    let added = 0, skipped = 0, failed = 0, drafts = 0; const ids = [];
    for (const t of p.tracks) {
      if (isDuplicateTrack(t)) { skipped++; continue; }
      const hasPlayableUrl = typeof t.audioUrl === "string" && t.audioUrl.startsWith("https://");
      const pub = hasPlayableUrl && t.licenseStatus !== "pending" && t.playbackAllowed === true && confirmed;
      const id = docId("imp_trk");
      try {
        await setDoc(doc(db, "tracks", id), {
          title: t.title, artistName: t.artistName, albumTitle: t.albumTitle || "", country: t.country || "Egypt", genre: t.genre || "Pop",
          mood: "Chill", mediaType: "song", durationSec: Number(t.durationSec || 0), coverUrl: t.coverUrl || "", coverKey: "midnight",
          // Keep pending audio URLs out of public-readable documents; show metadata only until rights are approved.
          audioUrl: pub ? t.audioUrl : "", rightsHolder: t.rightsHolder || p.artistName || "Pending rights review", licenseStatus: pub ? (t.licenseStatus || "pending") : "pending",
          downloadAllowed: false, playbackAllowed: pub, featured: false, sortOrder: 100,
          scheduledPublishAt: null, published: pub, playCount: 0, trendScore: 0, accentHex: "#a855f7", releaseYear: 2026, lyricsText: "",
          createdBy: currentAdmin.uid, sourcePlatform: p.sourcePlatform, sourceUrl: t.sourceUrl || p.sourceUrl, externalId: t.externalId || "",
          createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
        });
        ids.push(id); added++;
        if (!pub) drafts++;
      } catch (error) {
        console.error("GENTLE MUSIC import track save failed", error);
        failed++;
      }
    }
    if (p.contentType === "playlist" && ids.length) {
      await setDoc(doc(db, "playlists", docId("imp_pl")), {
        title: p.title, description: "قائمة مستوردة من " + p.sourcePlatform, ownerId: currentAdmin.uid, ownerName: "GENTLE MUSIC ADMIN",
        memberUids: [currentAdmin.uid], official: true, collaborative: false, mood: "Mix", coverKey: "midnight",
        trackIds: ids, sourceUrl: p.sourceUrl, sourcePlatform: p.sourcePlatform, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
      });
    }
    await setDoc(doc(db, "import_logs", docId("imp")), {
      adminId: currentAdmin.uid, sourceUrl: p.sourceUrl.slice(0, 800), sourcePlatform: p.sourcePlatform, contentType: p.contentType,
      status: failed ? "partial" : (added > 0 ? (skipped > 0 ? "partial" : "success") : "partial"), addedCount: added, skippedDuplicates: skipped,
      title: p.title.slice(0, 160), message: "تم حفظ " + added + " مقطع، منها " + drafts + " مسودة بانتظار رابط تشغيل، وتعذر حفظ " + failed + " مقطع.", createdAt: serverTimestamp(),
    });
    logAudit("import_link", p.title + " (+" + added + ")");
    $("impPreviewCard").classList.add("hidden"); state.pendingPreview = null;
    toast("تم حفظ " + added + " مقطع كبيانات، " + drafts + " منها مسودات بانتظار رابط التشغيل، وفشل " + failed + ".", failed ? "error" : "success");
  };

  // App Control
  $("saveAppControlBtn").onclick = async () => {
    const img = $("cfgBannerImage").value.trim();
    const dl = $("cfgDownloadUrl").value.trim();
    if (img && !isValidHttpsUrl(img)) return toast("رابط صورة البانر يجب أن يكون HTTPS.", "error");
    if (dl && !isValidHttpsUrl(dl)) return toast("رابط التحميل يجب أن يكون HTTPS.", "error");
    await setDoc(doc(db, "app_config", "settings"), {
      announcementBanner: $("cfgBanner").value.trim(), bannerImageUrl: img, appVersion: $("cfgVersion").value.trim() || "1.0",
      downloadUrl: dl, releaseNotes: $("cfgReleaseNotes").value.trim(), primaryColorHex: $("cfgColor").value || "#a855f7",
      maintenanceMode: $("cfgMaintenance").checked, updatedAt: serverTimestamp(),
    }, { merge: true });
    logAudit("update_app_control", "settings");
    toast("تم حفظ إعدادات التحكم في التطبيق ✓", "success");
  };
  $("saveSectionsBtn").onclick = async () => {
    await setDoc(doc(db, "app_config", "settings"), { homeSectionOrder: state.sectionOrder, updatedAt: serverTimestamp() }, { merge: true });
    logAudit("reorder_home_sections", state.sectionOrder.join(","));
    toast("تم حفظ ترتيب أقسام الرئيسية ✓", "success");
  };

  // Notifications
  $("sendNotifBtn").onclick = async () => {
    const title = $("notifTitle").value.trim(); const body = $("notifBody").value.trim();
    const target = $("notifTarget").value;
    if (!title || !body) return toast("أدخل عنوان ونص الإشعار.", "error");
    const uids = target === "ALL" ? state.users.map((u) => u.id) : [target];
    for (const uid of uids) {
      await setDoc(doc(db, "users", uid, "notifications", docId("ntf")), { title: title.slice(0, 120), body: body.slice(0, 500), read: false, createdAt: serverTimestamp() });
    }
    logAudit("send_notification", title);
    $("notifStatus").textContent = "تم الإرسال إلى " + uids.length + " مستخدم ✓";
    $("notifTitle").value = ""; $("notifBody").value = "";
    toast("تم إرسال الإشعارات ✓", "success");
  };

  // Moderators
  $("addModBtn").onclick = async () => {
    const uid = $("modUid").value.trim();
    const role = $("modRole").value;
    if (!uid || !/^[a-zA-Z0-9_-]+$/.test(uid)) return toast("أدخل UID صحيحًا.", "error");
    await setDoc(doc(db, "admins", uid), { uid, role, createdAt: serverTimestamp() });
    logAudit("assign_admin_role", uid + " -> " + role);
    $("modUid").value = "";
    toast("تم حفظ صلاحية المشرف ✓", "success");
  };

  // Pricing & Payment Settings
  $("savePricingBtn").onclick = async () => {
    await setDoc(doc(db, "app_config", "settings"), {
      weeklyPriceEgp: Number($("cfgWeekly").value || 29), monthlyPriceEgp: Number($("cfgMonthly").value || 79),
      yearlyPriceEgp: Number($("cfgYearly").value || 699), instapayHandle: $("cfgInstapay").value.trim(),
      cashInstructions: $("cfgCash").value.trim(), updatedAt: serverTimestamp(),
    }, { merge: true });
    logAudit("update_pricing", "settings");
    toast("تم حفظ الأسعار وبيانات الدفع ✓", "success");
  };

  // Ads & Promo Codes
  $("addAdBtn").onclick = async () => {
    const title = $("adTitle").value.trim(); const adv = $("adAdvertiser").value.trim();
    if (!title || !adv) return toast("أدخل عنوان الإعلان والمعلن.", "error");
    const mUrl = $("adMediaUrl").value.trim(); const tUrl = $("adTargetUrl").value.trim();
    if (mUrl && !isValidHttpsUrl(mUrl)) return toast("رابط الوسائط يجب أن يكون HTTPS.", "error");
    if (tUrl && !isValidHttpsUrl(tUrl)) return toast("رابط الوجهة يجب أن يكون HTTPS.", "error");
    await setDoc(doc(db, "ads", docId("ad")), {
      title: title.slice(0, 100), advertiserName: adv.slice(0, 100), adType: $("adType").value, placement: $("adPlacement").value,
      mediaUrl: mUrl, targetUrl: tUrl, budgetEgp: Number($("adBudget").value || 0),
      startDate: new Date().toISOString().slice(0, 10), endDate: "2027-12-31", impressions: 0, clicks: 0, active: true,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    });
    logAudit("add_ad", title);
    $("adTitle").value = ""; $("adAdvertiser").value = ""; $("adMediaUrl").value = ""; $("adTargetUrl").value = "";
    toast("تمت إضافة الإعلان ✓", "success");
  };
  $("saveAdIntervalBtn").onclick = async () => {
    await setDoc(doc(db, "app_config", "settings"), { adIntervalSongs: Math.max(1, Number($("cfgInterval").value || 3)), updatedAt: serverTimestamp() }, { merge: true });
    toast("تم حفظ فاصل الإعلانات ✓", "success");
  };
  $("addPromoBtn").onclick = async () => {
    const code = $("promoCode").value.trim().toUpperCase().replace(/[^A-Z0-9_-]/g, "");
    const pct = Math.min(100, Math.max(1, Number($("promoDiscount").value || 0)));
    if (code.length < 3) return toast("كود الخصم يجب أن يكون 3 أحرف أو أرقام على الأقل.", "error");
    await setDoc(doc(db, "promo_codes", code), {
      code, discountPercent: pct, active: true, maxUses: Math.max(0, Number($("promoMaxUses").value || 0)), usedCount: 0,
      planScope: $("promoScope").value, expiresDate: $("promoExpires").value || "2027-12-31",
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    });
    logAudit("create_promo", code);
    $("promoCode").value = "";
    toast("تم إنشاء كود الخصم " + code + " ✓", "success");
  };

  // Privacy & Terms
  $("saveLegalBtn").onclick = async () => {
    const priv = $("cfgPrivacy").value.trim();
    const terms = $("cfgTerms").value.trim();
    await setDoc(doc(db, "app_config", "settings"), {
      privacyPolicyAr: priv, termsAr: terms, updatedAt: serverTimestamp(),
    }, { merge: true });
    if (isOwner()) {
      await setDoc(doc(db, "public_release", "latest"), {
        privacyPolicyAr: priv, termsAr: terms, updatedAt: serverTimestamp(),
      }, { merge: true }).catch(() => {});
    }
    logAudit("update_legal_texts", "settings");
    toast("تم حفظ السياسات والنصوص ومزامنتها مع موقع التحميل ✓", "success");
  };

  // App Release Manager (synced to public_release/latest & app_config/settings)
  $("relShotFile").onchange = async (e) => {
    const f = e.target.files && e.target.files[0];
    if (!f) return;
    try {
      const url = await uploadMedia(f, "release_screenshots", 8 * 1024 * 1024, $("relShotBar"), $("relShotStatus"));
      const cur = $("relScreenshots").value.trim();
      $("relScreenshots").value = cur ? cur + "\n" + url : url;
      e.target.value = "";
      toast("تم رفع الصورة وإضافتها للقائمة — اضغط نشر لحفظها", "success");
    } catch (err) {
      toast(err.message || "تعذر رفع الصورة", "error");
    }
  };

  $("saveReleaseBtn").onclick = async () => {
    if (!isOwner()) return toast("إدارة إصدار التطبيق متاحة للمدير الرئيسي فقط.", "error");
    const btn = $("saveReleaseBtn");
    btn.disabled = true;
    try {
      let apkUrl = $("relApkUrl").value.trim();
      let apkSize = $("relApkSize").value.trim();
      const apkFile = $("relApkFile").files && $("relApkFile").files[0];
      if (apkFile) {
        if (!apkFile.name.toLowerCase().endsWith(".apk")) {
          throw new Error("يُسمح فقط برفع ملفات بصيغة .apk.");
        }
        if (apkFile.size > 200 * 1024 * 1024) {
          throw new Error("حجم ملف APK يتجاوز الحد المسموح (200 ميجابايت).");
        }
        const safeName = apkFile.name.replace(/[^a-zA-Z0-9._-]/g, "_").slice(-60);
        const task = uploadBytesResumable(storageRef(storage, "releases/" + Date.now() + "_" + safeName), apkFile, {
          contentType: "application/vnd.android.package-archive",
        });
        apkUrl = await new Promise((resolve, reject) => {
          task.on(
            "state_changed",
            (snap) => {
              const pct = Math.round((snap.bytesTransferred / Math.max(1, snap.totalBytes)) * 100);
              $("relApkBar").style.width = pct + "%";
              $("relApkStatus").textContent = "جارٍ رفع APK: " + pct + "%";
            },
            (err) => {
              $("relApkStatus").textContent = "تعذر الرفع — فعّل Firebase Storage وقواعد الكتابة للمديرين.";
              reject(err);
            },
            async () => {
              const u = await getDownloadURL(task.snapshot.ref);
              $("relApkStatus").textContent = "تم رفع ملف APK بنجاح ✓";
              resolve(u);
            }
          );
        });
        apkSize = (apkFile.size / (1024 * 1024)).toFixed(1) + " MB";
        $("relApkUrl").value = apkUrl;
        $("relApkSize").value = apkSize;
        $("relApkFile").value = "";
      }

      if (apkUrl && !isValidHttpsUrl(apkUrl)) {
        throw new Error("رابط ملف APK يجب أن يبدأ بـ https://.");
      }

      const screenshots = $("relScreenshots").value
        .split(/\r?\n/)
        .map((s) => s.trim())
        .filter((s) => s && isValidHttpsUrl(s))
        .slice(0, 10);

      const appName = $("relAppName").value.trim().slice(0, 80) || "GENTLE MUSIC – جنتل ميوزك";
      const version = $("relVersion").value.trim().slice(0, 40) || "1.0";
      const dateStr = $("relDate").value || new Date().toISOString().slice(0, 10);
      const notes = $("relNotes").value.trim().slice(0, 4000);
      const published = $("relPublished").checked && Boolean(apkUrl);

      await setDoc(doc(db, "public_release", "latest"), {
        appName,
        appVersion: version,
        apkUrl,
        apkSizeText: apkSize.slice(0, 40),
        apkUpdatedDate: dateStr,
        releaseNotes: notes,
        appScreenshots: screenshots,
        privacyPolicyAr: ($("cfgPrivacy").value || "").trim().slice(0, 10000),
        termsAr: ($("cfgTerms").value || "").trim().slice(0, 10000),
        published,
        updatedAt: serverTimestamp(),
      }, { merge: true });

      await setDoc(doc(db, "app_config", "settings"), {
        appVersion: version,
        downloadUrl: apkUrl,
        releaseNotes: notes,
        updatedAt: serverTimestamp(),
      }, { merge: true });

      logAudit("publish_app_release", "v" + version + (published ? " (LIVE)" : " (SOON)"));
      toast(published ? "تم نشر الإصدار v" + version + " على موقع التحميل ✓" : "تم حفظ بيانات الإصدار (يظهر «قريبًا» حتى تفعيل النشر وإضافة رابط APK)", "success");
    } catch (err) {
      toast(err.message || "تعذر حفظ الإصدار", "error");
    } finally {
      btn.disabled = false;
    }
  };

  // Backup Export & Restore
  $("exportBackupBtn").onclick = () => {
    const payload = buildBackupPayload(state, state.appConfig);
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json;charset=utf-8" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "gentle-music-backup-" + new Date().toISOString().slice(0, 10) + ".json";
    a.click();
    logAudit("export_backup", payload.tracks.length + " tracks");
    toast("تم تصدير النسخة الاحتياطية بنجاح ✓", "success");
  };
  $("restoreFileInput").onchange = async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    try {
      const json = JSON.parse(await file.text());
      parsedBackup = validateBackupPayload(json);
      const box = $("restorePreviewBox");
      box.textContent = "جاهز للاستعادة: " + parsedBackup.tracks.length + " أغنية • " + parsedBackup.albums.length + " ألبوم • " + parsedBackup.artists.length + " مطرب • " + parsedBackup.ads.length + " إعلان • " + parsedBackup.promo_codes.length + " كود خصم.";
      box.classList.remove("hidden");
      $("restoreBackupBtn").classList.remove("hidden");
    } catch (err) {
      parsedBackup = null;
      toast(err.message || "ملف غير صالح.", "error");
    }
  };
  $("restoreBackupBtn").onclick = async () => {
    if (!parsedBackup) return;
    if (!(await confirmAction("استعادة النسخة الاحتياطية", "سيتم دمج/استعادة عناصر المكتبة والإعدادات في قاعدة البيانات الحية. هل تريد المتابعة؟", "استعادة"))) return;
    try {
      for (const t of parsedBackup.tracks) {
        const id = /^[a-zA-Z0-9_-]+$/.test(t.id || "") ? t.id : docId("rst_trk");
        const clean = { ...t, published: t.licenseStatus !== "pending" && Boolean(t.published), createdAt: serverTimestamp(), updatedAt: serverTimestamp() };
        delete clean.id;
        await setDoc(doc(db, "tracks", id), clean, { merge: true });
      }
      for (const a of parsedBackup.albums) {
        const id = /^[a-zA-Z0-9_-]+$/.test(a.id || "") ? a.id : docId("rst_alb");
        const clean = { ...a, createdAt: serverTimestamp() }; delete clean.id;
        await setDoc(doc(db, "albums", id), clean, { merge: true });
      }
      for (const ar of parsedBackup.artists) {
        const id = /^[a-zA-Z0-9_-]+$/.test(ar.id || "") ? ar.id : docId("rst_art");
        const clean = { ...ar, createdAt: serverTimestamp() }; delete clean.id;
        await setDoc(doc(db, "artists", id), clean, { merge: true });
      }
      if (parsedBackup.app_config) {
        await setDoc(doc(db, "app_config", "settings"), { ...parsedBackup.app_config, updatedAt: serverTimestamp() }, { merge: true });
      }
      logAudit("restore_backup", parsedBackup.tracks.length + " tracks");
      $("restorePreviewBox").classList.add("hidden");
      $("restoreBackupBtn").classList.add("hidden");
      parsedBackup = null;
      toast("تمت استعادة النسخة الاحتياطية بنجاح ✓", "success");
    } catch (e) { toast(e.message || "تعذرت الاستعادة", "error"); }
  };
}

async function boot() {
  const cfg = await resolveFirebaseConfig();
  const app = initializeApp(cfg);
  auth = getAuth(app);
  db = getFirestore(app, DATABASE_ID);
  storage = getStorage(app);

  bindEvents();

  onAuthStateChanged(auth, async (user) => {
    clearListeners();
    currentAdmin = null;
    currentRole = "";
    if (!user) {
      $("adminShell").classList.add("hidden");
      $("authScreen").classList.remove("hidden");
      $("authChecking").classList.add("hidden");
      return;
    }
    $("authChecking").classList.remove("hidden");
    $("authError").classList.add("hidden");
    const check = await verifyServerAdmin(user);
    $("authChecking").classList.add("hidden");
    if (!check.ok) {
      $("authError").textContent = "هذا الحساب (" + (user.email || user.uid) + ") غير مصرّح له بدخول لوحة الإدارة.";
      $("authError").classList.remove("hidden");
      await signOut(auth);
      return;
    }
    currentAdmin = user;
    currentRole = check.role;
    $("adminRoleLabel").textContent = ROLE_LABELS[currentRole] || currentRole;
    $("adminEmailLabel").textContent = user.email || user.uid;
    applyRoleVisibility();
    $("authScreen").classList.add("hidden");
    $("adminShell").classList.remove("hidden");
    attachListeners();
    switchTab("stats");
  });
}

boot();
