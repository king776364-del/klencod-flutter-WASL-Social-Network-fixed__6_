# بناء APK — دليل سريع

## الطريقة المضمونة: GitHub Actions (workflow موجود في المشروع)
1. ارفع المشروع إلى GitHub.
2. تبويب **Actions** ← اختر **android-build** ← **Run workflow**.
3. بعد 5–10 دقائق نزّل الملف `android-release` من أسفل صفحة التشغيل:
   فيه `app-release.apk` و`app-release.aab`.

الـ workflow مثبّت على فلاتر **3.50.3**، ويشغّل قبل البناء:
`pub get` ثم `gen-l10n` ثم `analyze` ثم `test`، ثم يبني APK و AAB، ويحفظ Gradle
في الكاش حتى لا يُعاد تنزيله في كل مرة. ولتوقيع الإصدار أضف keystore في Secrets
ثم عدّل `android/app/build.gradle.kts`.

## إذا كنت تبني من زر المنصّة (KlenCod أو غيرها)

### الخطأ: `Minimum supported Gradle version is 8.9.0. Current version is 8.7`
هذا يعني أن المنصّة استخدمت نسخة Gradle أقدم من التي يطلبها Android Gradle
Plugin الموجود في مشروعها هي، وليس الموجود في هذا المشروع.

الترتيب الصحيح للإصدارات في هذا المشروع:

| المكوّن | النسخة |
|---|---|
| Flutter | 3.47.2 (نسخة منصّة KlenCod) |
| Android Gradle Plugin | **8.13.2** — الحد الأدنى الذي يفرضه فلاتر 3.47.2 هو 8.11.1 |
| Gradle | 8.14 (الحد الأدنى الذي يطلبه AGP 8.13.2 هو 8.13) |
| Kotlin | 2.2.20 |
| Compile / Target SDK | 36 (min SDK 24) |
| JDK | 17 |

سبب اختيار هذه الأرقام: منصّة KlenCod تشغّل **Gradle 8.14** و**JDK 17**، وأي AGP
من جيل 9 يحتاج Gradle 9.5 فلا يعمل عندها. AGP 8.9.3 يعمل على Gradle 8.14 وJDK 17،
ويبني `compileSdk 36` بلا مشاكل.

فأي بناء يجب أن يستخدم `android/gradlew` (الـ wrapper) لا نسخة Gradle المثبّتة
على السيرفر. تأكد من:
- أن ملف `android/gradlew` قابل للتنفيذ (`chmod +x android/gradlew`) — سكربتات
  البناء تشغّله بـ `bash android/gradlew` إن فقد صلاحية التنفيذ عند الرفع.
- أن أمر البناء هو `flutter build apk --release` من **جذر** المشروع.
- أن المنصّة لا تعيد توليد مجلد `android/` بنفسها؛ لو فعلت، اضبط نسخة Flutter عندها
  على 3.50.3 أو أخبر الدعم عندها أن يرفع Gradle إلى 9.5.0.

### إن توقّف التحميل عند 0% `Installing Gradle distribution`
سيرفر البناء لا يستطيع تنزيل Gradle كاملًا (بطء/حجب على `services.gradle.org`).
الحلول بالترتيب:
1. استخدم الـ workflow الموجود هنا (فيه كاش Gradle) بدل البناء المباشر.
2. أو شغّل البناء مرة أخرى — الكاش يجعل المحاولة الثانية أسرع.
3. أو نزّل `gradle-9.5.0-bin.zip` يدويًا وفكّه في `~/.gradle/wrapper/dists/`.

## تلميحات
- `android/gradle.properties` مضبوط على `-Xmx3G` حتى يعمل الـ daemon على سيرفر
  7 جيجا رام.
- التوزيعة المستخدمة `-bin` لا `-all` (نصف حجم التنزيل، ونفس Gradle).
- لو ظهر «SDK not found» على سيرفرك: تأكد من وجود `ANDROID_HOME` و`flutter doctor -v`.


## خطأ 429 Too Many Requests من Maven Central
```
Could not GET 'https://repo.maven.apache.org/maven2/...' Received status code 429
```
هذا ليس خطأ في المشروع: خوادم Maven Central تحدّ الطلبات القادمة من سيرفرات
GitHub/KlenCod لأن آلاف المهام تتقاسم نفس عناوين IP. المشروع الآن محصّن ضدها:
- ملف `android/wasl-mirror.init.gradle` يضع مرآة Maven Central الرسمية من جوجل
  (`maven-central.storage-download.googleapis.com`) قبل المستودعات الأصلية،
  ويُطبَّق تلقائيًا عبر `gradlew` (مع `try/catch` فلا يمكن أن يُفشل البناء).
- `android/gradle.properties` يرفع عدد محاولات التنزيل إلى 8 مع فواصل زمنية
  ومهلة اتصال 120 ثانية.

الحل الأسرع دائمًا: أعد تشغيل البناء — الخطأ عابر بطبيعته، والكاش يجعل كل محاولة
لاحقة أسرع.


## التوقيع (مهم للتثبيت)
المشروع يحتوي مفتاح إصدار جاهزًا: `android/app/wasl-release.jks`
(alias: `wasl`، كلمة المرور: `wasl-release-2026`)، ويستخدمه البناء تلقائيًا.
هذا يجعل كل APK موقّعًا وقابلًا للتثبيت.

قبل النشر على Google Play: أنشئ مفتاحك الخاص (`keytool`) واستبدل الملف — لأن أي
تحديث مستقبلي يجب أن يُوقّع بنفس المفتاح.

## إذا ظهر «The apk needs to be signed» أو «الحزمة غير صالحة»
1. تأكد من حجم الملف: APK فلاتر الحقيقي **7–20 م.ب**. لو كان أقل من 2 م.ب فالملف
   ناقص التحميل — أعد تنزيله من صفحة تشغيل الـ workflow (ملف الـ Artifact كاملًا).
2. ثبّت الملف بعد اكتمال التنزيل فقط (لا تفتحه من داخل مدير التنزيل مباشرة).
