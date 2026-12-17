# بیلد و انتشار

- اپ اندروید نیتیو: Kotlin + Jetpack Compose + Media3/ExoPlayer، بسته `ir.nava.player`، minSdk 26، targetSdk 35.
- بیلد فقط روی GitHub Actions (`main`)؛ کانتینر محلی بیلد سنگین نمی‌گیرد.
- نسخه فعلی در `app/build.gradle.kts` (آخرین: 2.11.1 / versionCode 33).
- امضا با کلید ثابت در `signing/nava-release.p12` و `keystore.properties` تا نسخه‌ها روی هم نصب شوند.
- Release با تگ `latest` و تنها فایل `nava-player.apk`؛ لینک مستقیم:
  https://github.com/hadinet1400/nava-player/releases/download/latest/nava-player.apk
- APK در فضای پروژه/سرور ذخیره نمی‌شود؛ فقط لینک دانلود داده می‌شود.
- ورک‌فلو آرتیفکت‌ها و اجراهای قدیمی را پاک می‌کند تا فقط آخرین بیلد بماند.
- خطای کامپایل از annotations چک‌ران خوانده می‌شود (لاگ Actions دسترسی ادمین می‌خواهد).

- Media3 1.5.1: `SonicAudioProcessor.setPitch` مقدار برنمی‌گرداند؛ `Composition.Builder` متد `addSequence` ندارد و باید لیست sequenceها به سازنده داده شود. افکت‌های `Contrast` و `RgbAdjustment` در 1.5.1 موجودند.
