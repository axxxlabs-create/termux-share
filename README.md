# Ax Link Receiver 2.0.0

Standalone Android URL receiver and bookmark manager. Share HTTP(S) URLs from Android apps or add them in the bookmark manager. Metadata is collected with Jsoup and stored in local SQLite; no Termux or database server required.

## Build

GitHub Actions builds one debug APK on pushes to main. With Gradle 8.9, Java 17 and Android SDK 35 installed, run `gradle :app:assembleDebug`. The output is `app/build/outputs/apk/debug/app-debug.apk`.
