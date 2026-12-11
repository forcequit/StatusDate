# StatusDate

Minimal Kotlin Android app that **replaces the top status bar** on Google Pixel phones (Android 15–17 tested on Pixel 9a) with:

| Left of centre camera cutout | Right of centre camera cutout |
| --- | --- |
| **Time** + **Date** | Outdoor **temp** + Beaufort **wind** + **Battery %** |

No root. No API key. No Google Play Services. Weather from [Open-Meteo](https://open-meteo.com/). The overlay is non-interactive so the notification shade still pulls down normally.

Example: `09:06  Fri 11 Dec` ··· `9°  F7 W  84%`

---

## Install on Pixel (no PC or ADB needed)

1. Open this repo’s **[Releases](../../releases)** page in **Chrome** on your Pixel and download **`StatusDate.apk`**.
2. Tap the downloaded APK to install (allow Chrome to install unknown apps if prompted).
3. Open **StatusDate** and follow the in-app **2-step setup** card:
   1. **App Info → ⋮ → Allow restricted settings** (required once for sideloaded apps on Android 13+).
   2. **Accessibility → StatusDate → turn ON “Use StatusDate”**, and leave **StatusDate shortcut OFF** (avoids a floating button).

That’s it — the full-width bar should cover the system status icons.

### Optional Termux one-liner

```bash
curl -LO https://github.com/forcequit/StatusDate/releases/latest/download/StatusDate.apk \
  && termux-open StatusDate.apk
```

---

## Build from source

Requirements: JDK 17+, Android SDK (platform 35).

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew test assembleRelease
# → app/build/outputs/apk/release/*.apk  (R8-minified, installable)
```

Optional release signing via environment variables:

```bash
export SIGNING_STORE_FILE=/path/to/keystore.jks
export SIGNING_STORE_PASSWORD=...
export SIGNING_KEY_ALIAS=...
export SIGNING_KEY_PASSWORD=...
./gradlew assembleRelease
```

If those are unset, the release build falls back to the debug signing config so you always get an installable APK.

GitHub Actions (`.github/workflows/release.yml`) builds and attaches `StatusDate.apk` when you push a `v*` tag.

---

## Privacy

- The Accessibility Service does **not** read screen content; it only draws the overlay.
- Location is used only in device-location mode when coarse location is granted.
- Weather/wind requests go directly to Open-Meteo over HTTPS.

## License

MIT
