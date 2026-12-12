<p align="center">
  <img src="./assets/readme/01-hero.svg" alt="WG Client: WireGuard made simple. An open-source WireGuard client for Android. Scan, connect, track." width="100%">
</p>

<p align="center">
  <a href="https://github.com/imhamiddev/wireguard-android-client/releases/latest"><b>Download the APK</b></a> ·
  <a href="https://github.com/imhamiddev/wireguard-android-client/releases">All releases</a> ·
  <a href="https://github.com/imhamiddev/wireguard-android-client/issues">Report an issue</a>
</p>

<p align="center">
  <img src="./assets/readme/02-features.svg" alt="Features: import by QR code, file or paste; data volume tracking; split tunneling; live download and upload speed; daily usage; light and dark themes in English and Persian." width="100%">
</p>

<p align="center">
  <img src="./assets/readme/03-how-it-works.svg" alt="How it works: 1. Import a config. 2. Connect with one tap. 3. Track speed and usage." width="100%">
</p>

## Quick start

1. Download `wireguard-android-client-universal.apk` from the [latest release](https://github.com/imhamiddev/wireguard-android-client/releases/latest) and install it (Android 8.0 or newer).
2. Open the app, tap **Add config**, and choose **Scan QR code**, **Import from file**, or **Paste config**.
3. Tap the power button to connect. Edit a config to set its data volume or enable split tunneling.

### Data volume

WireGuard configs carry no quota, so the app looks for a limit in a comment line that contains a keyword such as
`data`, `volume`, `traffic` or `quota`, followed by an amount in MB, GB or TB:

```ini
# Data: 50 GB
[Interface]
PrivateKey = <your-private-key>
Address = 10.0.0.2/32
```

If nothing is found, you enter the volume manually when adding the config, and the app counts usage from then on.
Remaining data is computed from the traffic the app sees through the tunnel (download + upload), so it can differ
slightly from your provider's own accounting.

<p align="center">
  <img src="./assets/readme/04-tech.svg" alt="Technology: Kotlin, Jetpack Compose, Material 3, the wireguard-android tunnel library, ZXing and GitHub Actions. Android 8.0 or newer, four ABIs, phone and tablet layouts." width="100%">
</p>

## Build from source

Requires JDK 17 and the Android SDK.

```bash
git clone https://github.com/imhamiddev/wireguard-android-client.git
cd wireguard-android-client
./gradlew assembleRelease
```

CI builds the universal APK on every push to `main`. Pushing a tag such as `v1.0.1` publishes a GitHub release with the APK.

To sign releases with your own key, add these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Without them, the APK is signed with a throwaway debug key.

## Notes

- The artwork in this README is illustrative; it is not a screenshot of the app.
- Split tunneling changes apply on the next connection (the app reconnects automatically if you edit the active config).

## Licenses

This project is released under the [MIT License](./LICENSE). The Vazirmatn font is licensed under the SIL OFL 1.1
(see [`FONT-LICENSE-Vazirmatn-OFL.txt`](./FONT-LICENSE-Vazirmatn-OFL.txt)). WireGuard is a registered trademark of
Jason A. Donenfeld.

<p align="center">
  <img src="./assets/readme/05-footer.svg" alt="Open source, MIT license, by imhamiddev." width="100%">
</p>
