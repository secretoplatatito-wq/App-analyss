# App Analysis

**App Analysis** is a lightweight (< 30 MB RAM footprint) real-time system diagnostic and resource monitor built primarily for **Android (10–17)** with root (`su`) deep-control support and an **iOS Swift companion module** (`ios/`).

## Key Features (Android)
- **Real-Time Process & Resource Monitor**:
  - Hides inactive/0 MB apps in the default **Active RAM** view.
  - Color-coded telemetry: **Blue** = RAM (MB/GB & %), **Red** = Active Internet / Data usage, **Yellow** = Cache.
  - One-click **Force Stop** per process and **Kill** button for inactive background processes.
  - Multi-select batch actions (**Clear Cache**, **Clear RAM**, **Force Stop**, **Uninstall**) with confirmation prompts and a **3-step Triple-Confirmation** security gate for Uninstall.
- **Root (`su`) & Standard Mode Support**:
  - Rooted devices unlock direct `dumpsys meminfo`, `am force-stop`, `am kill`, cache wiping, `pm uninstall`, `dumpsys batterystats`, and protected `/sys/class/thermal` & `/sys/class/power_supply` telemetry.
  - Non-rooted devices (Android 10–17) use `ActivityManager`, `UsageStatsManager`, `StorageStatsManager`, `NetworkStatsManager`, `TrafficStats`, `BatteryManager`, and `CameraManager`.
- **Diagnostics Dashboard**:
  - Apple-style **Battery Health** gauge (health %, cycle count, full vs design capacity, voltage, current draw).
  - Live **Phone & Thermal Zone Temperatures** (°C / °F).
  - Real-time **Internet Download/Upload Speed** sparkline.
  - **Top Resource Consumers** (RAM, Internet, Cache, Storage, Battery).
- **Device Specs Inspector**:
  - SoC / Chipset, live CPU core clocks, RAM & ZRAM, Storage, Camera sensors (MP, aperture, focal length), Display refresh rate & HDR, Android version, Kernel, SELinux, and Sensors.
- **Settings**:
  - Simple **Dark Mode** selector (System / Light / Dark), scan interval (1s / 2s / 5s), °C/°F toggle, root mode toggle, and live App Analysis RAM footprint readout.

## Cross-Platform & CI/CD
- **Android Build**: `./gradlew testDebugUnitTest assembleDebug`
- **iOS Companion Package**: `swift build --package-path ios && swift test --package-path ios` (focuses on device memory, thermal state, storage, and battery status within iOS sandbox rules).
- **CI/CD & Releases**: Configured in `.github/workflows/ci-cd.yml` to run Android unit tests, build Debug/Release APKs and Release AABs, verify the iOS Swift package, and automatically publish downloadable APKs/AABs to **GitHub Releases** on every push to `main`/`master`, version tag (`v*`), or manual workflow run. For production Play signing, add `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` to GitHub repository secrets (otherwise CI signs with a temporary build key).
