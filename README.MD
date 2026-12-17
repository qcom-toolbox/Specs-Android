# Specs for Android

An Android version of the [Specs](https://github.com/enzo-quirici/Specs) hardware information tool. Built with modern Android technologies to provide detailed insights into your device's hardware and system software.

![App Icon](app/src/main/res/drawable/app_icon.png)

## Features

- **CPU & GPU**: Detailed processor information, core counts, architecture, cluster configuration (Big.Little), real-time core frequencies, and GPU details (Vendor, Renderer, GL version).
- **Device**: Comprehensive device specs including Model, Manufacturer, Brand, Screen size/resolution/density, RAM monitoring, and Internal Storage tracking.
- **System**: Android version, API level, Build ID, Kernel version, and Java VM info.
- **Battery**: Real-time battery monitoring (Level, Status, Health, Temperature, Voltage, and Technology).
- **Thermal**: Every readable temperature sensor (all thermal zones, hwmon, power supplies, MediaTek `mtktz`) plus the system thermal status.
- **Sensors**: Full list of all hardware sensors available on the device.
- **Validate**: Same feature as the desktop [Specs](https://github.com/qcom-toolbox/specs): send the device's specs as JSON to a URL or save them to a `Specs_<name>.json` file. The payload has exactly the same fields as the desktop app (`os`, `version`, `cpu`, `cores`, `threads`, `gpu`, `vram`, `ram` in MB, `owner`, `denomination`, `device`), with the same name cleanup (`-` becomes a space, parentheses and clock speeds removed). `device` is `mobile` and `vram` is `0` (shared memory).
- **Material 3 UI**: Material You colours, large collapsing app bar, card-based overview with RAM/storage/battery at a glance, live per-core frequency bars, searchable sensor list.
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

One-time setup of the key (keep the `.jks` file and passwords safe: if you lose them, existing installs can't be updated):

```bash
keytool -genkeypair -v -keystore specs.jks -alias specs -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 specs.jks   # on macOS: base64 -i specs.jks
```

Then in the GitHub repository go to **Settings → Secrets and variables → Actions** and add:

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | the base64 output above |
| `SIGNING_STORE_PASSWORD` | the keystore password |
| `SIGNING_KEY_ALIAS` | `specs` |
| `SIGNING_KEY_PASSWORD` | the key password (same as the store password if you didn't set a different one) |

To sign local builds with the same key, export the same variables (`SIGNING_KEYSTORE_FILE=/path/to/specs.jks`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`) before running Gradle.

Vendor logos (Snapdragon, MediaTek, Adreno, Mali, …) come from the desktop [Specs](https://github.com/qcom-toolbox/specs) app.
