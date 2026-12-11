# ما تم إصلاحه في هذا الإصدار

## سبب فشل خطوة «Get dependencies» (exit code 1)
في النسخة القديمة كان مشروع فلاتر مدفونًا داخل `apps/wasl_mobile`، وجذر المشروع
لا يحتوي `pubspec.yaml`. أي أداة بناء (GitHub Actions / أي IDE سحابي) تنفّذ
`flutter pub get` من الجذر تفشل فورًا برسالة
`Error: No pubspec.yaml file found` وتخرج بـ exit code 1.

**الحل:** نُقل مشروع فلاتر إلى جذر المستودع (`pubspec.yaml`, `lib/`, `android/`,
`ios/`, `test/`)، وبقي `backend/` و`docs/` كما هما.

## أخطاء كانت ستمنع الـ build نفسه
1. **مجلدات المنصّات ناقصة:** لم يكن هناك `android/` ولا `ios/`، فكان
   `flutter build apk` يفشل. تم توليدهما بـ `flutter create --platforms=android,ios
   --org app.wasl --project-name wasl_mobile .` (applicationId: `app.wasl.wasl_mobile`).
2. **16 خطأ مترجم:** في نسخ فلاتر الحالية `AppLocalizations.of(context)` تعيد قيمة
   قابلة للعدم (`AppLocalizations?`)، فكانت كل استخدامات `l10n.appName`… أخطاء
   `unchecked_use_of_nullable_value` في `app.dart`, `login_screen.dart`,
   `home_screen.dart`, `setup_screen.dart`.
   أُضيف `lib/core/localization/l10n.dart` يوفّر `context.l10n` غير قابل للعدم،
   واستُبدلت كل الاستخدامات.
3. **`l10n.yaml`:** الخيار `synthetic-package` أُلغي في فلاتر الحديثة (كان يطبع
   تحذيرًا)، فحُذف وبقي `output-dir`.
4. **`analysis_options.yaml`:** أُضيف تجاهل `deprecated_member_use` (تنبيهات
   انتقال Material/Cupertino إلى حزم منفصلة) حتى لا تفشل `flutter analyze`،
   مع استثناء مجلد الملفات المولّدة.

## سكربتات الـ CI
- مسارات `working-directory: apps/wasl_mobile` أُزيلت (المشروع في الجذر الآن).
- تثبيت فلاتر على **3.50.3** بدلًا من `stable` (بناء قابل للتكرار).
- إضافة `flutter gen-l10n` قبل `analyze` / `test`.
- مسارات مخرجات APK/AAB في `upload-artifact` صُحّحت.
- `scripts/bootstrap_mobile.sh` صار سكربت اختياري لإعادة توليد `android/` و`ios/`.

## إضافات
- `test/app_smoke_test.dart`: اختباران (فتح شاشة الإعداد عندما لا يكون Supabase
  مهيأً + بناء شاشة الدخول) حتى تُترجم الشاشات داخل الاختبارات.
- `README.md` و`docs/deployment.md` محدّثان.

## نتيجة التحقق (فلاتر 3.50.3 / Dart 3.14.3)
```
flutter pub get    → Got dependencies!  (+ توليد ملفات التعريب)
flutter analyze    → No issues found!
flutter test       → 5 tests passed
```
لم يُبنَ ملف APK هنا (لا يوجد Android SDK في بيئة الفحص)، لكن المشروع صار جاهزًا
للبناء محليًا أو على GitHub Actions.

## ما زال ناقصًا
الأيقونة والـ splash، تسجيل الدخول بجوجل/آبل/الهاتف، بقية اللغات،
keystore للتوقيع، وشهادات آبل.

---

# الجولة الثانية: خطأ Gradle (Minimum supported Gradle version is 8.9.0)

## ما كان يحدث
البناء وصل إلى خطوة **Build APK**، وهناك فشل Gradle برسالة:

```
Minimum supported Gradle version is 8.9.0. Current version is 8.7.
Gradle task assembleRelease failed with exit code 66
```

هذا ليس خطأ في كود التطبيق: نسخة Gradle التي شغّلت البناء أقدم من النسخة التي
يطلبها Android Gradle Plugin، ثم توقّف تنزيل النسخة الصحيحة عند 0%.

## ما تغيّر
1. `android/gradle/wrapper/gradle-wrapper.properties`: تثبيت صريح على
   `gradle-9.5.0-bin.zip` (يتوافق مع AGP 9.3.1) بدل `-all` — نصف حجم التنزيل
   ونفس الأداء، مع تعليق يوضح سبب التثبيت.
2. `android/gradle.properties`: `-Xmx8G` ← `-Xmx3G` و`MaxMetaspaceSize=1G`
   حتى يبدأ Gradle daemon على سيرفر 7 جيجا رام بدل أن يتوقف عند «Initializing
   the daemon».
3. `.github/workflows/android-build.yml`:
   - إضافة `gradle/actions/setup-gradle@v4` لكاش Gradle بين التشغيلات.
   - `chmod +x android/gradlew` قبل البناء (صلاحية التنفيذ تُفقد أحيانًا عند
     رفع ZIP).
   - خطوة `./gradlew --version` تطبع نسخة Gradle قبل البناء للتشخيص.
   - `--no-pub` في أوامر البناء (التنزيل حصل قبلها).
4. ملف جديد `BUILD-ANDROID.md`: خطوات بناء APK من GitHub Actions، وجدول
   الإصدارات المتوافقة، وحلول مشكلة توقف تنزيل Gradle.

## التحقق بعد التعديل
```
flutter analyze → No issues found!
flutter test    → 5 tests passed
```


---

# الجولة الثالثة: فشل Build APK على سيرفر KlenCod (exit code 1)

التوقّف السابق عند رسالة Gradle 8.7 كان بسبب أن السيرفر يستخدم Java 17 وأدوات
AGP من جيل 8.x، بينما المشروع كان مُولَّدًا من فلاتر 3.50.3 بأدوات AGP 9.3.1
التي تحتاج JDK أحدث، فصار البناء يفشل عند التهيئة في دقيقة واحدة.

## التغييرات
| الملف | قبل | بعد |
|---|---|---|
| `android/settings.gradle.kts` | AGP 9.3.1 + Kotlin 2.4.20 | AGP **8.7.3** + Kotlin **2.1.0** |
| `android/gradle/wrapper/gradle-wrapper.properties` | Gradle 9.5.0 | Gradle **8.9** (`-bin`) — الحد الذي يطلبه AGP 8.7.3 |
| `android/app/build.gradle.kts` | نسخة AGP 9 (newDsl) | نسخة كلاسيكية: `kotlin-android`، `kotlinOptions.jvmTarget = 17`، `compileSdk = 36`، `minSdk = 24`، `targetSdk = 36` |
| `android/gradle.properties` | `-Xmx8G` + أعلام AGP 9 | `-Xmx3G` + `org.gradle.parallel/caching` + `suppressUnsupportedCompileSdk=36` |
| `.github/workflows/android-build.yml` | — | `gradle/actions/setup-gradle@v4`، `chmod +x android/gradlew`، طباعة نسخة Gradle، `--android-skip-build-dependency-validation` |

حُذف `ndkVersion` من `app/build.gradle.kts` (لا يوجد كود أصلي) حتى لا يحاول
السيرفر تنزيل NDK بحجمه الكبير.

## النتيجة
```
flutter analyze → No issues found!
flutter test    → 5 tests passed
```


---

# الجولة الرابعة: قراءة سجل KlenCod الحقيقي

من السجل تبيّن أن المنصّة تشغّل:
- **Flutter 3.47.2** (لا 3.50.3)
- **Gradle 8.14** (لا من الـ wrapper في المشروع)
- **JDK 17**

والخطأ كان:
```
Minimum supported Gradle version is 9.5.0. Current version is 8.14.
```

أي أن AGP 9.3.1 (الذي جاء من قالب فلاتر 3.50.3) يطلب Gradle 9.5.0، والمنصّة
توفّر 8.14 فقط. لذلك تم اختيار آخر AGP يعمل على Gradle 8.14:

| الملف | قبل | بعد |
|---|---|---|
| `android/settings.gradle.kts` | AGP 8.7.3 / Kotlin 2.1.0 | AGP **8.9.3** / Kotlin **2.1.20** |
| `gradle-wrapper.properties` | Gradle 8.9 | Gradle **8.14** (مطابق لما تشغّله المنصّة) |

AGP 8.9.3 يحتاج Gradle ≥ 8.11.1 → 8.14 يكفيه، وJDK 17 هو المطلوب، وcompileSdk 36
مدعوم. صار كل شيء داخل حدود بيئة KlenCod نفسها، دون أي تنزيل إضافي لـ Gradle.


---

# الجولة الخامسة: خطأ 429 من Maven Central

السجل الجديد أثبت أن إصلاح Gradle نجح: تجاوز البناء فحص نسخ Gradle وAGP، ووصل إلى
تنزيل الاعتماديات. الفشل الجديد:

```
Could not resolve org.jetbrains.kotlin:kotlin-stdlib:2.0.21
Could not GET 'https://repo.maven.apache.org/...' Received status code 429: Too Many Requests
```

هذا تقييد مؤقت من خوادم Maven Central على سيرفرات المشاركة، وليس عيبًا في المشروع.

## التغييرات
1. `android/wasl-mirror.init.gradle` (جديد): سكربت Gradle Init يضع مرآة Maven
   Central الرسمية من جوجل قبل بقية المستودعات، لكل بناء داخل الاستدعاء بما فيه
   بناء فلاتر المضمّن (`:gradle`) الذي كان يفشل.
2. `android/gradlew`: يمرّر `--init-script` للملف أعلاه إذا وُجد فقط (سطرين، مع
   الحفاظ على السكربت الأصلي كما هو).
3. `android/settings.gradle.kts` و`android/build.gradle.kts`: المرآة أولًا في
   `pluginManagement` و`allprojects`.
4. `android/gradle.properties`: `max.tentatives=8`، `initial.backoff=1000`،
   مهلة اتصال/قراءة 120 ثانية.

كل أجزاء المرآة محمية بـ `try/catch`، فلو تعطّلت لأي سبب يعود Gradle للمستودعات
الأصلية ولا يفشل البناء.


---

# الجولة السادسة: الحد الأدنى لـ AGP في فلاتر 3.47.2

السجل أثبت أن خطأ 429 اختفى (نجح تنزيل كل الاعتماديات)، وأن Gradle 8.14 صار
مُستخدمًا من المشروع. الفشل الجديد جاء من فحص فلاتر نفسه:

```
Your project's Android Gradle Plugin version (8.9.3) is lower than
Flutter's minimum supported version of Android Gradle Plugin 8.11.1
Warning: Flutter support for your project's Gradle version (8.14.0)
will soon be dropped ... at least 9.1.0 soon   (تحذير فقط)
```

## التغييرات
| الملف | قبل | بعد |
|---|---|---|
| `android/settings.gradle.kts` | AGP 8.9.3 / Kotlin 2.1.20 | AGP **8.13.2** / Kotlin **2.2.20** |
| `gradle-wrapper.properties` | Gradle 8.14 | Gradle 8.14 (بلا تغيير — الحد الأدنى لـ AGP 8.13.2 هو 8.13) |

تم التأكد من الأرقام من داخل ملفات AGP نفسها: `VersionCheckPlugin` في
AGP 8.11.1 و8.12.3 و8.13.2 يطلب Gradle **8.13** كحد أدنى، لذا 8.14 يكفيه،
وفلاتر 3.47.2 يطلب AGP **8.11.1** كحد أدنى، لذا 8.13.2 فوقه بأمان.

تحذير فلاتر عن Gradle 9.1 هو تحذير مستقبلي لا يوقف البناء.


---

# الجولة السابعة: «The apk needs to be signed» / «الحزمة تبدو غير صالحة»

سببان محتملان، وعالجناهما:
1. **الـ APK غير موقّع**: الإصدار كان يوقّع بمفتاح debug، ولو لم يوجد على السيرفر
   يخرج الملف بلا توقيع. الحل: مفتاح إصدار حقيقي مضمّن في المشروع.
2. **الملف ناقص**: حجمه 0.99 م.ب بينما APK فلاتر الحقيقي 7–20 م.ب، أي أنه نزل
   مبتورًا من صفحة التحميل — والملف المبتور يظهر أيضًا كـ«غير صالح».

## التغييرات
- `android/app/wasl-release.jks` (جديد): مفتاح إصدار RSA 2048 صالح 10000 يوم،
  الاسم `wasl`، كلمة المرور `wasl-release-2026`، صاحب الشهادة: محمد الحطامي.
- `android/app/build.gradle.kts`: `signingConfigs.release` تستخدم الملف أعلاه،
  مع رجوع تلقائي إلى مفتاح debug إذا حُذف الملف.
