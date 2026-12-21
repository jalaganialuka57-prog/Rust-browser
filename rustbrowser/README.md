# HARA Browser

A lightweight Android browser with a blue HARA start page, address/search bar, Google web search, tabs, bookmarks, and a built-in WebView.

## Build

1. Open this `rustbrowser` folder in Android Studio.
2. Install the Android SDK platform 34 and a compatible Android Gradle Plugin/Kotlin toolchain.
3. Let Android Studio sync Gradle, then select **Run** to install on an Android device.

The Android app no longer requires a separately compiled Rust native library to launch or perform web searches. Searches are sent to Google, so results are available across the public web instead of depending on a locally generated crawler index.

## Project layout

- `app/` — Android application (Kotlin, WebView, start page, icon)
- `crawler/` — optional Rust crawler prototype
- `rust/` — original Rust/JNI prototype, retained for future experimentation
