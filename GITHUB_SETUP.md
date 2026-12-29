# دليل نشر GENTLE MUSIC على GitHub وبناء APK تلقائيًا

هذا الدليل يوضّح كل خطوة لإخراج مشروع **GENTLE MUSIC – جنتل ميوزك** على **GitHub** مع:
- تطبيق Android الأصلي بجميع مميزاته (`app/`).
- لوحة الأدمن المستقلة (`admin-web/`).
- موقع التحميل المستقل (`download-web/` مع `index.html` في جذر المجلد).
- بناء ملف APK تلقائيًا عبر **GitHub Actions** ورفعه إلى **GitHub Releases**.
- ربط زر **«تنزيل APK»** تلقائيًا بآخر إصدار حقيقي دون أي روابط وهمية.

---

## 1. رفع المشروع إلى GitHub

يمكنك الضغط على زر **GitHub** في AI Studio لربط المستودع ومزامنة الملفات مباشرةً، أو عبر Git من الطرفية:

```bash
git init
git add .
git commit -m "Prepare GENTLE MUSIC for GitHub, Actions APK build, and download-web"
git branch -M main
git remote add origin https://github.com/USERNAME/REPO.git
git push -u origin main
```

> **ملاحظة أمان:** ملف `.gitignore` يمنع رفع المفاتيح الخاصة (`*.jks`, `*.keystore`, `.env`, `local.properties`) وسجلات التصحيح (`*-debug.log`) ومجلدات البناء الضخمة (`app/build/`, `.build-outputs/`, `APK_DOWNLOAD/`) حتى يبقى المستودع نظيفًا وآمنًا. ملفات APK تُنشر تلقائيًا داخل **GitHub Releases**.

---

## 2. تفعيل البناء التلقائي لملف APK (GitHub Actions + Releases)

يوجد ملف Workflow جاهز في:
`.github/workflows/build-android-apk.yml`

يعمل تلقائيًا عند:
- أي `push` على فرع `main` أو `master`.
- دفع وسم إصدار مثل `v1.0.1` (`git tag v1.0.1 && git push origin v1.0.1`).
- التشغيل اليدوي من تبويب **Actions ← Build Android APK & Publish Release ← Run workflow**.

**ما الذي يفعله تلقائيًا؟**
1. يثبّت JDK 21 وAndroid SDK وGradle.
2. يفك تشفير `debug.keystore.base64` (أو يولّد مفتاح debug قياسي في بيئة CI) دون تعديل `app/build.gradle.kts`.
3. يشغّل `./gradlew :app:assembleDebug` لبناء **ملف APK حقيقي**.
4. يولّد بصمات التحقق `SHA256SUMS.txt`.
5. يبني أيضًا **APK رسمي موقّع** (`app-release.apk`) تلقائيًا إذا أضفت أسرار التوقيع أدناه.
6. ينشر الملفات في **GitHub Releases** ويضبط الإصدار كـ **Latest**.

---

## 3. تفعيل موقع التحميل `download-web/` على GitHub Pages

1. من مستودعك على GitHub افتح: **Settings ← Pages**.
2. تحت **Build and deployment ← Source** اختر **GitHub Actions**.
3. عند أي تحديث داخل `download-web/` سيعمل `.github/workflows/deploy-download-web.yml` وينشر الموقع تلقائيًا على:
   `https://USERNAME.github.io/REPO/`

**الربط التلقائي بآخر إصدار APK:**
- عند النشر على **GitHub Pages**، يكتشف `download-web/app.js` اسم المستخدم والمستودع تلقائيًا، ويجلب آخر ملف `.apk` من `GitHub Releases`.
- عند النشر على **Firebase Hosting** أو نطاق مخصص، افتح `download-web/config.js` واكتب:
  ```js
  export const GITHUB_CONFIG = {
    owner: "USERNAME",
    repo: "REPO",
  };
  ```
- إذا لم يُنشر أي إصدار APK حقيقي بعد، يظهر للمستخدمين **«قريبًا»** بدل أي رابط وهمي.
- إذا نُشر إصدار من لوحة الأدمن (`public_release/latest`) برابط HTTPS، تكون له الأولوية لتحديث الموقع فورًا.

---

## 4. الأسرار الاختيارية في GitHub (Settings ← Secrets and variables ← Actions)

| اسم السر | الحالة | الغرض |
| :--- | :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | اختياري (مطلوب للـ Release الموقّع) | محتوى ملف `my-upload-key.jks` محوّلًا إلى Base64 |
| `STORE_PASSWORD` | اختياري | كلمة مرور Keystore |
| `KEY_PASSWORD` | اختياري | كلمة مرور المفتاح (`keyAlias = "upload"`) |
| `GOOGLE_SERVICES_JSON` | اختياري | محتوى `app/google-services.json` إذا أردت إزالته من المستودع |

> **لا تضع أي أسرار أو كلمات مرور داخل الكود أو داخل ملفات الموقع.**

---

## 5. الإعدادات والخدمات الخارجية المطلوبة (Firebase Console)

1. **Firestore & Auth**: مربوطة بمشروع `gen-lang-client-0023277448` وقاعدة بيانات `ai-studio-android-gentlemu-e269cfc1-f1d7-452f-9451-48df438312fe`.
2. **Google Sign-In (SHA-1 / SHA-256)**: أضف بصمات مفتاح Debug وRelease في **Firebase Console ← Project settings ← Android app (`com.aistudio.gentlemusic.vnxkqr`)** حتى يعمل تسجيل دخول Google بسلاسة على الهواتف.
3. **Authorized Domains**: أضف نطاق **GitHub Pages** (`USERNAME.github.io`) ونطاق **Firebase Hosting** ضمن **Authentication ← Settings ← Authorized domains**.
4. **Firebase Storage (اختياري)**: فعّله من Console إذا أردت رفع الأغاني والصور وملفات APK مباشرةً من لوحة الأدمن (بعض المناطق تتطلب خطة Blaze).
5. **Firebase Hosting للوحة الأدمن** (`admin-web/`): راجع `admin-web/README_HOSTING.md` و`download-web/README_HOSTING.md`.
6. **خدمات إضافية للإنتاج**: **FCM** لإشعارات الخلفية، و**Cloud Functions** للجدولة التلقائية في الخلفية، و**Spotify Developer Token** (مؤقت في الذاكرة فقط) لقوائم Spotify الكاملة.
7. **التراخيص**: تأكد من ترخيص جميع الأغاني والصور قبل نشرها للمستخدمين.

---

## 6. ملاحظة حول المستودعات الخاصة (Private Repos)

إذا كان مستودع GitHub **خاصًا (Private)** فلن يستطيع الزوار تنزيل ملفات GitHub Releases دون تسجيل دخول؛ لذلك اجعل المستودع **عامًا (Public)** أو انشر ملفات APK عبر **Firebase Storage** من لوحة الأدمن (**«إدارة إصدار التطبيق»**).
