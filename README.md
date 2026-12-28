<p align="center">
  <img src="desktopApp/icons/app.png" alt="OpenEQ icon" width="96">
</p>

<h1 align="center">OpenEQ</h1>

<p align="center">
  Parametric EQ studio for IEMs and USB, Bluetooth, or LAN DACs on Android and desktop, with AutoEQ, offline AI taste presets, and hardware safety checks.
</p>

<p align="center">
  <a href="https://github.com/raghavsatyadev/OpenEQ/releases/tag/v0.3.2"><img src="https://img.shields.io/github/v/release/raghavsatyadev/OpenEQ?style=flat-square&color=1b6b46" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/platforms-Android%20%7C%20Windows%20%7C%20Linux-3b4cca?style=flat-square" alt="Platforms">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-d97706?style=flat-square" alt="MIT license"></a>
</p>

<p align="center">
  <a href="https://github.com/raghavsatyadev/OpenEQ/releases/latest"><strong>Download v0.3.2</strong></a>
  &middot;
  <a href="#install">Install</a>
  &middot;
  <a href="#supported-hardware">Supported hardware</a>
  &middot;
  <a href="THIRD_PARTY_NOTICES.md">Third-party notices</a>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/studio-desktop-dark.jpg">
    <img src="docs/media/studio-desktop-light.jpg" alt="OpenEQ desktop Studio showing the split frequency response graph and parametric EQ editor" width="92%">
  </picture>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/studio-phone-dark.jpg">
    <img src="docs/media/studio-phone-light.jpg" alt="OpenEQ Android Studio with frequency response graph and Band 1 editor" width="23%">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/taste-tuner-dark.jpg">
    <img src="docs/media/taste-tuner-light.jpg" alt="AI Taste Tuner displaying Subtle, Balanced, and Bold presets" width="23%">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/iem-picker-dark.jpg">
    <img src="docs/media/iem-picker-light.jpg" alt="AutoEq IEM picker searching Blessing with source attributions" width="23%">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/export-qr-dark.jpg">
    <img src="docs/media/export-qr-light.jpg" alt="Export and Share EQ dialog with QR code and share link" width="23%">
  </picture>
</p>

<p align="center">
  <img src="docs/media/demo.gif" alt="Short walkthrough dragging a band node to trigger a safety boost warning, then switching to Devices and Library" width="23%">
</p>

## Install

Download the installer or APK for your device from [GitHub Releases](https://github.com/raghavsatyadev/OpenEQ/releases/tag/v0.3.2).

| Platform | File | Notes |
| --- | --- | --- |
| Android 10+ (modern phones) | `OpenEQ-v0.3.2-arm64-v8a.apk` | Pick this file for almost all current phones. |
| Android 10+ (older 32-bit) | `OpenEQ-v0.3.2-armeabi-v7a.apk` | Older ARMv7 devices. |
| Android 10+ (x86 / x86_64) | `OpenEQ-v0.3.2-x86_64.apk`, `OpenEQ-v0.3.2-x86.apk` | Emulators and x86 tablets. |
| Windows | `OpenEQ-v0.3.2.msi` or `OpenEQ-v0.3.2.exe` | Per-user install (no admin rights required). |
| Linux (amd64) | `OpenEQ-v0.3.2-amd64.deb` | Debian/Ubuntu package. |
| Checksums | `SHA256SUMS.txt` | Verify any downloaded file. |

Tip: [ReleaseDeck](https://github.com/raghavsatyadev/ReleaseDeck) can keep OpenEQ updated on Android and Windows.

Sideloaded Android GitHub Release builds check GitHub Releases for updates automatically. Google Play (`Prod`) builds keep self-update disabled.

1. Download `OpenEQ-v0.3.2-arm64-v8a.apk` on Android, or the `.msi`, `.exe`, or `.deb` package on desktop.
2. On Android, allow installing from your browser or file manager when prompted, then open OpenEQ.
3. Complete the 4-step onboarding to choose Beginner, Intermediate (Easy EQ), or Advanced controls. You can change the level later in Settings.

## What It Does

- **Interactive 20 Hz to 20 kHz graph:** Drag `PK`, `LSQ`, `HSQ`, `LPF`, `HPF`, and `NO` filter nodes directly on a logarithmic frequency response canvas. Toggle measured, target, EQ, delta fill, and L/R channel overlays. Cycle normalization between 500 Hz, 1000 Hz, and midrange.
- **Parametric EQ and Easy EQ:** Edit frequency, gain, and Q with sliders and fine `-`/`+` steppers, toggle individual bands, and keep auto-preamp enabled. Intermediate mode adds 3-slider Easy EQ (Bass, Tilt, Brightness).
- **AutoEQ target fitting:** Fit any loaded curve to Harman IE 2019v2, tiltable Diffuse Field (ISO 11904-1), IEF-neutral style, or Flat with configurable band count, maximum frequency, tilt, bass/treble shelves, and ear gain.
- **AutoEq IEM database:** Ships a searchable index of 4,291 measurements across 33 sources covering 2,953 IEM models (Crinacle entries excluded). OpenEQ downloads the selected CSV curve on demand and keeps the source credit on every entry.
- **AI Taste Tuner:** Enter a plain-English description or tap one of 6 quick pills to generate 3 safe takes (Subtle, Balanced, Bold) with mini response charts for live auditioning. Uses Gemini Nano on supported Android devices, optional encrypted BYOK (Gemini, OpenAI-compatible, Claude) or local Ollama, or a built-in offline acoustic engine.
- **Live A/B Audio Demo player:** Test changes with pink noise, a 20 Hz to 16 kHz sine tone, a 12-second log sweep, or a local uncompressed WAV file (up to 100 MB) and an instant EQ bypass switch. Playback starts at -18 dBFS behind a soft limiter and clipping indicator.
- **Import, export, and QR sharing:** Read and write EqualizerAPO / Squiglink `.txt`, Wavelet 127-band GraphicEQ (auto-fitted to PEQ on import), Poweramp JSON, and FR `.txt`/`.csv` files. Share presets as a normal web link or QR code. The link opens in OpenEQ, or shows the curve and bands in any browser when the app is not installed. The EQ sits after the `#`, so it is never sent to a server. Older `openeq://` links still work. Loading or importing opens a before/after review dialog with Undo.
- **Light and dark themes:** Adaptive phone bottom bar and wide desktop split layout (`NavigationRail` plus 58%/42% Studio desk) with light/dark theme switching and predictive back navigation.

## Supported Hardware

OpenEQ includes 23 protocol handlers ported from [devicePEQ](https://github.com/jeromeof/devicePEQ) (0BSD) and talks directly to hardware without Chrome WebHID limits.

- **Transports:** USB HID (`UsbManager` / `hid4java`), USB Serial (`usb-serial-for-android` / `jSerialComm`), Bluetooth SPP, Bluetooth BLE GATT (`kable-core`), and LAN HTTP (`Ktor` CIO).
- **Catalog:** 76 explicit HID models across 15 chip groups (plus name-matched Qudelix), 10 serial/SPP models, 3 BLE families, and 2 LAN streamers (WiiM and Luxsin X9) across 22 brands including FiiO, CrinEar, Moondrop, WalkPlay, KT Micro, Kiwi Ears, Tanchjim, Topping, Fosi Audio, JDS Labs, Qudelix, Nothing, EarFun, Edifier, Audeze, Airoha, ddHiFi, JCally, NiceHCK, Truthear, WiiM, and Luxsin.
- **Device controls:** Preset slots, DAC reconstruction filters, gain/amp mode, balance, mic gain/denoise, and battery readouts where the device supports them. Experimental and write-only devices show explicit badges and warnings before writes.

## Safety, Privacy & Permissions

- **Hardware and hearing checks:** Validates biquad pole stability at 44.1, 48, and 96 kHz, finite bounds, net peak headroom, single-band boosts, extreme cuts, sub-bass excursion, high-Q ringing, and device constraints before pushing. Auto-preamp is on by default, dangerous pushes ask for confirmation, and OpenEQ snapshots the connected slot before editing so Restore Backup and Clear EQ take one tap.
- **Local encrypted storage:** No analytics, ads, or tracking. Saved profiles, FR curves, device history, and optional BYOK API keys stay on your device in an encrypted Room 3 database (`sealite`) with the key held in Android Keystore, Windows DPAPI, or Linux Secret Service.
- **Permissions (all optional; the EQ studio works without any of them):**
  - USB host: detects and writes to USB DACs when plugged in.
  - Bluetooth connect / scan (location only on Android 11 and below): discovers and links Bluetooth DACs and headsets.
  - Internet and local network: downloads AutoEq measurement curves on demand, calls your configured BYOK or Ollama endpoint, and talks to WiiM or Luxsin streamers on your LAN.

<details>
<summary>Build from source &amp; developer notes</summary>

Requires JDK 21 and Android SDK 37. AppKit `0.2.34` resolves from JitPack (or `mavenLocal`). On Windows, pass `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`.

```bash
git clone https://github.com/raghavsatyadev/OpenEQ.git
cd OpenEQ
./gradlew :androidApp:assembleDevDebug --no-daemon -Pkotlin.compiler.execution.strategy=in-process
./gradlew :desktopApp:run --no-daemon -Pkotlin.compiler.execution.strategy=in-process
```

Modules: `:shared` (KMP Android + Desktop), `:androidApp` (`DevDebug`, `ProdRelease`, `GitRelease`), `:desktopApp` (Compose Desktop Windows/Linux packaging).
Desktop builds use a separate MSI package version (`1.1.1`) because Windows Installer requires major version > 0; Android uses `0.3.2` (code 5). macOS `Dmg` is configured in Gradle but not built in CI.

</details>

## Related Projects

- [OpenPlayer](https://github.com/raghavsatyadev/OpenPlayer): offline-first Android music player for local files and self-hosted libraries.
- [ReleaseDeck](https://github.com/raghavsatyadev/ReleaseDeck): keeps GitHub-released apps updated on Android and Windows.
- [AppKit](https://github.com/raghavsatyadev/AppKit): the shared Compose Multiplatform modules OpenEQ is built with.

## Credits & License

- Licensed under the [MIT License](LICENSE).
- Target curves and the on-demand IEM picker index (`iem_index.txt`) come from [AutoEq](https://github.com/jaakkopasanen/AutoEq) by Jaakko Pasanen (MIT).
- Hardware catalogs and USB, serial, Bluetooth, and LAN protocols are ported from [devicePEQ](https://github.com/jeromeof/devicePEQ) by Jerome O'Flaherty (0BSD).
- Full attribution text is in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
