# الركن الكوري للإسبيرات | Al-Rukn Korean Spare Parts

تطبيق أندرويد أصلي (Native Android) مبني بلغة **Kotlin** و **Jetpack Compose (Material 3)** لإدارة العمليات المالية والحسابات والديون والتقارير والنسخ الاحتياطي لمحل قطع غيار السيارات. يعمل التطبيق **محلياً بالكامل بدون إنترنت** ولا يعتمد على أي خوادم خارجية.

## التقنيات المستخدمة
- **Kotlin** + **Jetpack Compose** + **Material Design 3**
- **خط Cairo المحلي** (`app/src/main/res/font/cairo.ttf`) مع دعم كامل للغة العربية واتجاه **RTL**
- **Room Database** مع Foreign Keys و Indexes و `@Transaction` ومهاجرة غير تدميرية (`Migration`)
- **Coroutines & StateFlow** + **MVVM** (`ViewModel` + `FinanceRepository`)
- **Navigation Compose** للتنقل بين 18 شاشة متكاملة
- **DataStore Preferences** لحفظ تفضيلات المظهر وآخر حساب وعملة مستخدمة
- **تشفير النسخ الاحتياطية**: `PBKDF2WithHmacSHA256` + `AES-256-GCM` مع تحقق **SHA-256**

## بنية المشروع
- `app/src/main/java/com/example/domain/`: النماذج (`Models.kt`, `Enums.kt`) وأدوات الحساب الدقيق (`MoneyFormatter.kt` باستخدام `BigDecimal` والوحدات الصغرى `Long` دون `Float`/`Double`) و`DateTimeUtils.kt`.
- `app/src/main/java/com/example/data/local/db/`: قاعدة بيانات Room (`AppDatabase`), الكيانات (`AccountEntity`, `CurrencyEntity`, `PersonEntity`, `TransactionEntity`, `DebtEntity`, `DebtPaymentEntity`, `SettingEntity`), والـ DAOs.
- `app/src/main/java/com/example/data/local/backup/`: نظام النسخ الاحتياطي والاستعادة (`BackupManager`, `BackupCrypto`) عبر **Storage Access Framework (SAF)**.
- `app/src/main/java/com/example/data/local/export/`: تصدير التقارير محلياً إلى **PDF** و **CSV (متوافق مع Excel)** عبر `ReportExporter`.
- `app/src/main/java/com/example/data/repository/`: `FinanceRepository` لإدارة جميع العمليات المالية والديون والحسابات بعمليات ذرية (Transactional).
- `app/src/main/java/com/example/ui/`: الثيم والألوان والخطوط (`ui/theme`), المكونات المشتركة (`ui/components`), التنقل (`ui/navigation`), وجميع الشاشات والـ ViewModels (`ui/screens`).

## البناء والاختبار
لبناء حزمة Debug APK وتشغيل الاختبارات محلياً:
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```
