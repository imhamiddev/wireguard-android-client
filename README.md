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

- **Alerts:** a notification at 80% and again at 100%. Optionally the app disconnects when the volume is used up.
- **Resets:** per config, monthly on a chosen day (31 clamps to the last day of shorter months) or every N days.

### Split tunneling

- **By app:** only the selected apps use the VPN, or everything except them.
- **By domain or IP:** enter one rule per line. Examples: `example.com`, `8.8.8.8`, `192.168.0.0/16`, `2001:db8::/32`.
  The app rewrites each peer's `AllowedIPs` (everything except your rules, or only your rules).
  Domains are resolved to IP addresses every time you connect, so sites behind rotating CDN addresses may need a reconnect.

### Kill switch and Quick Settings tile

Android's own **Always-on VPN** with **Block connections without VPN** is the only reliable kill switch. Settings has a
shortcut to the system VPN screen; when Always-on starts the VPN, the selected config connects automatically.
Add the **WG Client** tile from the Quick Settings editor to connect and disconnect from the notification shade.

### Latency

**Test latency** pings every config's endpoint while disconnected. While connected it measures round-trip time,
jitter and loss through the tunnel.

### Updates

The app checks GitHub Releases at most once a day (can be turned off), downloads the APK only after you tap
**Download**, verifies it against the release's `SHA256SUMS.txt`, and then hands it to the Android installer.
Updates only install over builds signed with the same key.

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

CI runs the unit tests and builds the universal APK on every push to `main`. Pushing a tag such as `v1.0.1` publishes a GitHub release with the APK.

To sign releases with your own key, add these repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Without them, the APK is signed with a throwaway debug key.

## Notes

- The artwork in this README is illustrative; it is not a screenshot of the app.
- Editing the active config reconnects it automatically so split-tunnel and route changes take effect.
- In "only selected apps" mode the app itself is also routed through the tunnel, so latency tests and update checks measure the VPN path.
- The kill switch itself is an Android system feature; the app can guide you there but cannot enable it for you.
- Unit tests cover the routing math, reset schedules, volume detection, latency parsing and version comparison (`./gradlew testDebugUnitTest`).

## Licenses

This project is released under the [MIT License](./LICENSE). The Vazirmatn and Poppins fonts are licensed under the SIL OFL 1.1
(see [`FONT-LICENSE-Vazirmatn-OFL.txt`](./FONT-LICENSE-Vazirmatn-OFL.txt) and [`FONT-LICENSE-Poppins-OFL.txt`](./FONT-LICENSE-Poppins-OFL.txt)). WireGuard is a registered trademark of
Jason A. Donenfeld.

<p align="center">
  <img src="./assets/readme/05-footer.svg" alt="Open source, MIT license, by imhamiddev." width="100%">
</p>
