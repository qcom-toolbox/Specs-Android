# Specs for Android

An Android version of the [Specs](https://github.com/enzo-quirici/Specs) hardware information tool. Built with modern Android technologies to provide detailed insights into your device's hardware and system software.

![App Icon](app/src/main/res/drawable/app_icon.png)

## Features

- **CPU & GPU**: Detailed processor information, core counts, architecture, cluster configuration (Big.Little), real-time core frequencies, and GPU details (Vendor, Renderer, GL version).
- **Device**: Comprehensive device specs including Model, Manufacturer, Brand, Screen size/resolution/density, RAM monitoring, and Internal Storage tracking.
- **Vendor OS**: detects the manufacturer's skin and its version: One UI, Nothing OS, HyperOS / MIUI, OxygenOS / ColorOS / realme UI, OriginOS / Funtouch OS, HarmonyOS / EMUI, MagicOS, HiOS / XOS, ZUI, Flyme, LineageOS, crDroid. Shown in System info, in a Vendor OS block and in a combined Android & vendor OS block.
- **System**: Android version, API level, Build ID, Kernel version, and Java VM info.
- **Battery**: Real-time battery monitoring (Level, Status, Health, Temperature, Voltage, and Technology).
- **Thermal**: Android's SELinux blocks normal apps from reading exact CPU temperatures, so Specs uses the official APIs, which need no root or Shizuku: the exact battery °C from `BatteryManager`, the system thermal status from `PowerManager.getCurrentThermalStatus()` (Normal → Shutdown), and the throttling headroom with a 10 s forecast from `PowerManager.getThermalHeadroom(10)` (Android 11+). Raw kernel sensors (thermal zones, hwmon, power supplies, MediaTek `mtktz`) are listed too when the device allows reading them.
- **Sensors**: Full list of all hardware sensors available on the device.
- **Validate**: Same feature as the desktop [Specs](https://github.com/qcom-toolbox/specs): send the device's specs as JSON to a URL or save them to a `Specs_<name>.json` file. The payload has exactly the same fields as the desktop app (`os`, `version`, `cpu`, `cores`, `threads`, `gpu`, `vram`, `ram` in MB, `owner`, `denomination`, `device`), with the same name cleanup (`-` becomes a space, parentheses and clock speeds removed). `device` is `mobile` and `vram` is `0` (shared memory).
- **Customisable home page**: a launcher-style 4-column grid. Long-press a block to pick it up and drag it, and the others make room; drag the corner handle to resize a block live to any size from 1×1 to 4×4 (it snaps to the grid as you go), or remove it. Blocks: device header, phone picture, brand logo, processor, core frequencies, graphics, memory, storage, battery, temperature, thermal stress, display, camera, Android, network, uptime, Validate. The phone picture and brand logo are imported from your gallery; until a logo is added, the brand's initials are shown.
- **Much more info**: CPU core types (Cortex / Kryo), governor, instruction sets; detailed memory (zRAM, swap, cache); storage type and file system; display (ppi, aspect ratio, refresh rates, HDR, wide colour); every camera (MP, sensor size, aperture, focal length, OIS, RAW); connectivity (Wi-Fi standards and bands, Bluetooth 5 features, NFC, UWB, SIM / eSIM); hardware features; hardware / software media codecs; Widevine DRM level; Treble, A/B slots, verified boot, SELinux, uptime, battery design capacity.
- **Appearance**: System / Light / Dark, AMOLED black, Material You or 11 colour palettes, card opacity slider, **liquid glass** mode (frosted translucent cards and a floating tab bar made of real liquid glass: the content behind it is blurred, colour-boosted and refracted at the edges like a lens, using [Kyant's backdrop library](https://github.com/Kyant0/AndroidLiquidGlass); blur needs Android 12+, refraction Android 13+) and an animated colourful backdrop.
- **Edge-to-Edge**: Fully supports modern Android display standards, including Android 15 and 16.

## Screenshots

*(Coming Soon)*

## Technical Details

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3
- **Architecture**: MVVM (ViewModel, StateFlow)
- **Minimum SDK**: 23 (Android 6.0 Marshmallow)
- **Target SDK**: 37 (Android 16)

## Development

The project is structured into three main layers:
1. **Data Layer (`HardwareProvider`)**: Interacts with Android system APIs and reads from `/proc` and `/sys` filesystems to retrieve hardware data.
2. **ViewModel Layer (`MainViewModel`)**: Manages the application state and handles periodic data refreshes for dynamic information.
3. **UI Layer (`MainActivity`)**: A single-activity architecture using Compose for all screens and navigation.

## License

This project is licensed under the same terms as the original Specs repository.

## Builds & signing key

Every push runs [`.github/workflows/build.yml`](.github/workflows/build.yml). It builds a **debug** APK and a **release** APK, signs both with the **same key**, and publishes them as a GitHub **pre-release** (`build-<number>`). The version code is the workflow run number, so each new build installs over the previous one without uninstalling.

By default every build (CI and local) is signed with the public key committed in [`keystore/specs-public.jks`](keystore/specs-public.jks) (password `specs-public`, alias `specs`). No setup is needed. Because the key is public, anyone could sign an APK that installs over yours: only install builds from this repository's releases.

### Switching to a private key later (optional)

```bash
keytool -genkeypair -v -keystore specs.jks -alias specs -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 specs.jks   # on macOS: base64 -i specs.jks
```

Add these in **Settings → Secrets and variables → Actions**: `SIGNING_KEYSTORE_BASE64` (the base64 output), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Builds then use that key instead. Phones need to uninstall once when the key changes; after that updates install normally again. Keep the `.jks` file and passwords safe.

Vendor logos (Snapdragon, MediaTek, Adreno, Mali, …) come from the desktop [Specs](https://github.com/qcom-toolbox/specs) app.
