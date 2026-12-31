# AxAI URL Bookmarks 2.1.0

Standalone Android URL receiver and bookmark manager. Share HTTP(S) URLs from Android apps or add them in the bookmark manager. Tap a saved URL to open it in a browser, tap its image to preview it, and use the Edit or Delete button on each card. Metadata is collected with Jsoup and stored in local SQLite; no Termux or database server required.

The Android application ID is `com.axxxlabs.urlbookmarks`. This is a separate app from the existing Termux receiver and older AxAI Link Receiver: installing it does not replace either app. Android keeps each app's saved data separate; existing bookmarks are not migrated automatically.

## Build

GitHub Actions builds one debug APK on pushes to main or by manual workflow dispatch. With Gradle 8.9, Java 17 and Android SDK 35 installed, run `gradle :app:assembleDebug`. The output is `app/build/outputs/apk/debug/app-debug.apk`. Download the `AxAI-URL-Bookmarks` artifact from the workflow run and extract its APK before installing it.
