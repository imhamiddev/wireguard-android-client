# WireGuard Android Client

A modern, lightweight WireGuard client for Android built with Kotlin + Jetpack Compose on top of the
official [`wireguard-android` tunnel library](https://git.zx2c4.com/wireguard-android).

## Features

- Import configs by **QR scan**, **file** (`.conf`) or **paste**
- **Data volume**: detected from comments in the config when present (e.g. `# Data: 50 GB`); otherwise you
  enter it once while importing and the app tracks consumption from then on
- **Split tunneling**: only selected apps use the VPN, or all apps except the selected ones
- Live **download / upload speed** with a smooth sparkline (also in the notification)
- **Daily data usage**, 7-day chart and per-config totals
- Smooth animations and micro-interactions (pulsing connect button, spring press feedback, staggered lists)
- **Dark / Light** theme (or follow system)
- **English** and **فارسی** (RTL, Vazirmatn font, Jalali dates)
- **Universal**: one APK for arm64-v8a, armeabi-v7a, x86 and x86_64; responsive layout for phones and tablets
  (navigation bar on phones, navigation rail + two panes on wide screens)

## Notes

- WireGuard configs carry no quota information, so remaining data is computed by the app from the traffic it
  counts through the tunnel (RX + TX). Provider-side accounting may differ slightly.
- Minimum Android version: 8.0 (API 26).

## Build

```bash
./gradlew assembleRelease   # JDK 17
```

CI builds the universal APK on every push; tagging `vX.Y.Z` publishes a GitHub release with the APK.

To sign releases with your own key, add these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Without them the APK is signed with a throwaway debug key.

## Licenses

MIT for this project. Vazirmatn font is licensed under the SIL OFL 1.1 (see `FONT-LICENSE-Vazirmatn-OFL.txt`).
WireGuard is a registered trademark of Jason A. Donenfeld.
