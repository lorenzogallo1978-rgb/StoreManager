# 🏪 إدارة المحل — Store Manager

تطبيق أندرويد متكامل لإدارة المحل التجاري (مبيعات، مشتريات، مخزون، ديون، صندوق، أرباح وتقارير، فواتير PDF وواتساب وطباعة حرارية) يعمل بدون إنترنت (Offline-first) وباللغة العربية (RTL).

## التقنيات المستخدمة
- **اللغة والواجهة:** Kotlin 2.0.21 · Jetpack Compose · Material 3 (مع الوضع الليلي)
- **المعمارية:** MVVM + Clean Architecture + Repository Pattern + UseCases
- **قاعدة البيانات والإعدادات:** Room (19 جدولاً + Seeder) · DataStore Preferences
- **الاعتماديات والأداء:** Hilt (KSP) · Coroutines & Flow · Paging 3 · WorkManager
- **الميزات الإضافية:** CameraX + ML Kit (الباركود) · PdfDocument + ZXing QR · BiometricPrompt + PIN · ESC/POS بلوتوث
