# Polo 6R Launcher — Android 11 / TS7

Native Android launcher starter project designed for a 1280×720 landscape head unit.

## Included in this first source build
- Landscape, full-screen dashboard layout designed on a 1280×720 canvas.
- GPS speed display using Android `LocationManager` (km/h).
- Animated road streaks, perspective lane markings, wheel rotation and body movement driven by GPS speed.
- Shortcuts to Wi-Fi settings, Bluetooth settings, Android settings, Maps, YouTube, Music and Phone.
- Prayer-time panel placeholder for a later calculation/provider integration.

## Important limitations
- This is **source code**, not a compiled APK. Build it with Android Studio (JDK 17, Android SDK 35, Android Gradle Plugin 8.7.3).
- GPS speed requires location permission and a GPS fix; indoors it may show `--`.
- The vehicle graphic is a vector-style illustration, not a live 3D model.
- Android 10+ restricts direct programmatic Wi-Fi/Bluetooth toggling for ordinary apps, so the controls open the system settings panels.
- Prayer times are intentionally shown as `--:--` until a trusted calculation method and location source are configured; no fabricated prayer schedule is displayed.
- YouTube, Maps, radio and media playback depend on apps installed on the TS7 firmware.
- The exact hardware CAN/OBD vehicle-speed signal is not assumed. GPS speed is used for this first version; OBD-II integration can be added if the adapter/protocol is known.

## Build
1. Open this folder in Android Studio.
2. Install Android SDK Platform 35 and JDK 17 if prompted.
3. Sync Gradle.
4. Select `app` and Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install `app-debug.apk` on the TS7.
6. To set it as the home launcher: Android Settings > Apps > Default apps > Home app > Polo 6R Launcher.

## Next engineering steps
1. Verify screen density and touch calibration on the TS7.
2. Configure reliable prayer-time calculations for the device's actual location and chosen calculation convention.
3. Replace generic radio/video shortcuts with the TS7's actual vendor app package names.
4. Add optional OBD-II speed input and compare it with GPS speed.
5. Add a proper Polo 6R 3D/animated asset if desired.
