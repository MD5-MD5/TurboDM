# TurboDM — Multi-Connection Download Accelerator for Android

A production-ready native Android download accelerator built with **Kotlin**, **Jetpack Compose**, **Material 3** (Light, Dark, and AMOLED themes), **Room**, **OkHttp**, and **Kotlin Coroutines**.

## Zero-Setup GitHub Actions APK Build

This repository includes `.github/workflows/build-apk.yml`. No local Android SDK or `gradle-wrapper.jar` is required.

1. Create a new GitHub repository and push this entire project to the `main` branch.
2. GitHub Actions automatically runs **Build TurboDM APK** using Temurin JDK 17 and Gradle 8.11.1.
3. Open the **Releases** tab on your GitHub repository from your Android phone and tap `TurboDM-v1.0.X-debug.apk` to download and install.

## Architecture Highlights

- **Two-Tab Material 3 Navigation**:
  - **Browser Tab**: Full-featured WebView with URL/Google search bar, Back/Forward/Stop/Reload/Home, Bookmarks, popup & redirect blocker, and 100% automatic download interception (with cookies, `Referer`, and `User-Agent`). No system-wide link intent filters or clipboard monitors are registered.
  - **Downloads Tab**: Active, Paused, Queued, and Completed downloads with real-time speed, downloaded/total size, ETA, active thread count, per-chunk segment progress bar, and Pause/Resume/Cancel/Open/Delete actions.
  - **Settings Screen**: Default connections (1–32, default 16), max simultaneous downloads (1–5, default 2), Wi-Fi only mode, optional speed limiter, popup & redirect blocker toggle (on by default), and Light / Dark / AMOLED theme selector.
- **IDM-Style 32-Connection Engine**:
  - Probes each URL (`HEAD`, falling back to `Range: bytes=0-0`) with the browser's exact cookies, `Referer`, and `User-Agent`.
  - Splits range-capable files into up to 32 parallel byte-range chunks written into pre-allocated files via `RandomAccessFile` (or seamlessly falls back to a single stream when ranges or content length are unavailable).
  - Continuously persists chunk byte offsets in Room DB so pausing, network drops, Wi-Fi/cellular switches, or process restarts resume from exact offsets.
  - Executes inside a compliant Android 14/15/16 `ForegroundService` (`foregroundServiceType="dataSync"`) with live progress notification and Pause/Cancel controls.
  - Saves completed files into public `Downloads/TurboDM/{Videos,Music,APKs,Documents,Archives,Other}` via `MediaStore` on Android 10+ (and legacy `Downloads/TurboDM/` + `MediaScannerConnection` on Android 8–9).
