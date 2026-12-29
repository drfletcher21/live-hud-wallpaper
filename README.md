# Live HUD Wallpaper

![Live HUD firmament-mode preview illustration](docs/preview.svg)

*Preview illustration of the firmament mode layout.*

A generative Android **live wallpaper** by **Dirty Irwin Media Group**: animated HUD panels, radar and waveform traces, and a firmament mode — a slowly rotating star field around a marked Polaris, labeled constellations, dome rings, and an ice-ring horizon.

## Features

- Animated HUD panels: contours/route, radar sweep, waveforms, spectrum
- **Firmament mode** cycles in every 24 seconds: 220 stars rotating around **POLARIS \* N**, Ursa Major / Cassiopeia / Orion labels, dome rings, ice-ring horizon
- Real clock/date and real battery level + charging state (no permissions required)
- Simulated telemetry is explicitly labeled **// SIM** — decorative data never pretends to be a sensor reading
- Animates only while the wallpaper is visible
- No permissions. Min SDK 26 (Android 8+), target SDK 34
- Header: DIRTY IRWIN MEDIA · Footer: *IT'S ALWAYS WEDNESDAY IN FLETCHADELPHIA ;^)*

## Install (sideload)

1. Build the APK (below) or use a release APK if provided.
2. On the device, open **Files > Downloads** and tap the APK there (not a chat app's Open button).
3. Allow "Install unknown apps" for Files if asked; choose "Install anyway" past Play Protect if prompted.
4. Open the app and tap **Set as live wallpaper**, or long-press the home screen → Wallpaper → Live wallpapers.

## Build

Dependency-free native build — a single Java app compiled with `aapt2`, `javac`, `d8`, `zipalign`, and `apksigner` from Android build-tools 34. Sign with your own keystore; never commit signing keys (see `.gitignore`).

Source layout: `src/com/fletch/livehud/` (wallpaper service + launcher activity), `res/`, `AndroidManifest.xml`.

## License

GPL-3.0 — see [LICENSE](LICENSE). This project is copyleft: anyone may add to the code, and everything added stays open under the same GPL-3.0 license. Contributions welcome via fork + pull request — see [CONTRIBUTING.md](CONTRIBUTING.md).

*Dirty Irwin Media Group*
