# WireGuard Desktop (Windows 10/11, x64)

Rust + [Slint](https://slint.dev) client with the same design as the Android app.
It drives the official signed **WireGuard NT** driver (`wireguard.dll` is embedded
in the exe at build time), so the result is a single `.exe`.

- Import a `.conf` file or paste one; one `[Peer]` per config.
- Connect / disconnect, live speed chart, session timer.
- Per-config volume limit with auto-disconnect, daily usage history.
- Dark / light / system theme. Data lives in `%APPDATA%\WgDesktop`.
- Needs administrator rights (creates a network adapter); the app asks via UAC.

## Build

Push a tag named `desktop-vX.Y.Z` (or run the *Desktop (Windows x64)* workflow
manually). CI downloads the driver, tests, builds `x86_64-pc-windows-msvc`
and attaches `WireGuard-Desktop-x64.exe` / `.zip` to the release.

Local build on Windows:

```powershell
# put wireguard.dll (amd64) from https://download.wireguard.com/wireguard-nt/ into desktop/assets/
cd desktop
cargo build --release
```

The UI uses Slint's software renderer, so it also works on machines/VMs
without OpenGL. Fonts: Poppins (SIL OFL, see `assets/fonts/OFL.txt`).
