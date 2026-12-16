# Water Alert Egypt

Native Android application built with Kotlin and Jetpack Compose.

## Current starter scope
- English, dark navy/cyan interface.
- Foreground location permission and best-effort device location.
- Honest no-live-data state until a verified incident feed is connected.
- Notification permission/channel setup.
- GitHub Actions APK build.

## Important data note
GPS identifies an approximate device location only. It cannot detect water flow or prove that a water outage is occurring. The starter app does not fabricate incidents. A trusted official/public incident ingestion source and backend must be connected before real outage alerts can be issued.

## Build
Push to `main` or run the **Build Android APK** workflow manually. The debug APK is uploaded as a workflow artifact.
