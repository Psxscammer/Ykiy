# Delta Key Express V2

Native Android Kotlin source project.

## User flow
1. Copy a fresh HTTPS Get Key URL from Delta.
2. Paste it into the app and tap GET KEY to open the browser.
3. Complete Delta's required checkpoint steps.
4. Return to the app, copy the issued key from Delta, and paste it into the app.
5. Save or copy the key.

The app does not mint keys, create sessions, bypass checkpoints, solve verification, or scrape key pages. Delta controls key validity and expiry.

## Build
Use JDK 17 and Android SDK 35, or the included GitHub Actions workflow to build the debug APK.