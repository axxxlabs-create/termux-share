# AxAI URL Bookmarks 2.2.0

Standalone Android URL receiver and bookmark manager. Share HTTP(S) URLs from Android apps or add them in the bookmark manager. Tap a saved URL to open it in a browser, tap its image to preview it, and use the Edit or Delete button on each card. Metadata is collected with Jsoup and stored in local SQLite; no Termux or database server required.

The Android application ID is `com.axxxlabs.urlbookmarks`. This is a separate app from the existing Termux receiver and older AxAI Link Receiver: installing it does not replace either app. Android keeps each app's saved data separate; existing bookmarks are not migrated automatically.

## Import saved links

Use **Import bookmarks** to select an `axai-bookmarks-v1` JSON backup created by the accompanying Termux exporter. This app imports all entries and metadata in one transaction without altering existing entries. Import a backup only once: importing it again creates duplicates. Star selections in the old app are not included. The import limit is 20 MiB and 50,000 items.

Debug APKs built in different GitHub Actions runs can have different signing keys. Android will reject an update if the installed app has a different signing certificate. Never uninstall an app containing data you need without first backing it up.

## Build

GitHub Actions builds one debug APK on pushes to main or by manual workflow dispatch. With Gradle 8.9, Java 17 and Android SDK 35 installed, run `gradle :app:assembleDebug`. The output is `app/build/outputs/apk/debug/app-debug.apk`. Download the `AxAI-URL-Bookmarks` artifact from the workflow run and extract its APK before installing it.
