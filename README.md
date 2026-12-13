# EasyShare Local (Kotlin Android Project)

A local peer-to-peer file transfer Android app written in **Kotlin + Jetpack Compose**, modeled after the local file transfer flow of vivo EasyShare (peer discovery, direct local link, file selection/streaming over TCP socket, progress tracking, and local storage saving without cloud/mobile data).

## Build APK via GitHub Actions (No Local Android Studio Required)

1. Extract `EasyShareKotlin` from the zip archive.
2. Create a new repository on GitHub and upload the contents of `EasyShareKotlin` (make sure `.github/workflows/build-apk.yml` is included).
3. Push to `main` (or trigger **Actions -> Build Android APK -> Run workflow**).
4. Once the workflow finishes, download **`app-debug.apk`** from the workflow **Artifacts** section and install it on your Android device.

## Notes on Real-Device Testing
- For Wi-Fi Direct peer discovery, enable Wi-Fi and grant `NEARBY_WIFI_DEVICES` (Android 13+) or `ACCESS_FINE_LOCATION` (Android 12 and below).
- You can also connect both phones to the same local Wi-Fi router/hotspot and enter the receiver device's local IP address directly.
