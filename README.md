# App Analysis

**App Analysis** is a real-time Android (10–17) system diagnostic, process monitor, and hardware profiler with root (`su`) deep-control support and an **iOS Swift companion module** (`ios/`).

## Visual Architecture & Experience Modes
- **Three Switchable Appearance Modes** (Settings → Appearance Mode):
  - **Liquid Glass (Default on Android 12+)**: Powered by `Kyant0/AndroidLiquidGlass` (`io.github.kyant0:backdrop` & `io.github.kyant0:shapes`) with real-time backdrop refraction, Gaussian blur, vibrancy, specular gyro highlights (`HighlightStyle.Default`), `LiquidBottomTabs` capsule navigation, `LiquidButton`, `LiquidToggle`, `LiquidSlider`, and `Glasmio`-ported critically damped spring motion (`GlasmioAlertMotion`, `GlasmioSheetMotion`).
  - **Material 3 Expressive**: `MaterialExpressiveTheme` + `MotionScheme.expressive()`, `androidx.graphics.shapes` `Morph` organic badges, bold display typography, and optional Android 12+ Material You dynamic wallpaper theming.
  - **Legacy Mode (Default on Android 10–11, Low-RAM, or Battery Saver)**: Classic flat Material 3 with zero shaders, zero blur, minimal animation, and `< 30 MB` RAM footprint.
- **60 / 30 / 10 Color System**: Near-black (`#0B0B0C`) / crisp ceramic light (`#F7F7F9`) base (60%), neutral glass containers & off-white typography (30%), and Signal Red (`#FF3B30`) primary accent (10%) alongside preserved semantic telemetry indicators (**Blue** = RAM, **Red** = Active Internet/Data, **Yellow** = Cache, **Green** = Healthy).
- **Hardware-Adaptive Quality & 3D Gyro**:
  - Automatic tier scaling: API 33+ full AGSL lens refraction → API 31–32 frosted blur → API 29–30 crisp flat surfaces, plus live FPS step-down if frame rate drops below 42 FPS.
  - Hardware sensor (`TYPE_GAME_ROTATION_VECTOR` / `TYPE_ROTATION_VECTOR` / `TYPE_ACCELEROMETER`) 3D parallax (`gyro3dLayer`), specular rim light tracking, and **4.5s procedural Canvas launch motion graphic** (skippable & replayable).

## Key Features (Android)
- **Real-Time Process & Resource Monitor**:
  - Hides inactive/0 MB apps in the default **Active Apps** view.
  - One-click **Force Stop** per process, **Kill** for inactive background processes, and **Quick RAM Boost** respecting pinned/protected apps.
  - Multi-select batch actions (**Clear Cache**, **Clear RAM**, **Force Stop**, **Uninstall**) with Glasmio spring dialogs and a **3-step Triple-Confirmation** security gate for Uninstall.
- **Root (`su`) & Standard Mode Support**:
  - Rooted devices unlock direct `dumpsys meminfo`, `am force-stop`, `am kill`, cache wiping, `pm uninstall`, `dumpsys batterystats`, and protected `/sys/class/thermal` & `/sys/class/power_supply` telemetry.
  - Non-rooted devices (Android 10–17) use `ActivityManager`, `UsageStatsManager`, `StorageStatsManager`, `NetworkStatsManager`, `TrafficStats`, `BatteryManager`, and `CameraManager`.
- **Diagnostics Dashboard & Floating HUD**:
  - Live System Health radial gauges, **Display Over Other Apps** floating HUD pill, **Real-Time Status Notification**, **Battery Health** gauge, **Thermal Sensors** sparkline, **Internet Speed & Ping** test, and **Top Resource Consumers**.
- **Device Specs Inspector**:
  - SoC / Chipset, live CPU core clocks, RAM & ZRAM, Storage, Camera sensors, Display refresh rate & HDR, Android version, Kernel, SELinux, and Sensors.

## Open-Source Credits
- **Kyant0 / AndroidLiquidGlass** (`Apache-2.0`): `com.kyant.backdrop`, `com.kyant.shapes`, interactive highlight & damped drag physics.
- **NEORUAA / Glasmio** (`Apache-2.0`): Critically damped alert & rubber-band sheet motion curves ported to Kotlin.
- **Google Fonts** (`SIL OFL 1.1`): Bundled *Plus Jakarta Sans* & *JetBrains Mono*.

## Cross-Platform & CI/CD
- **Android Build**: `gradle testDebugUnitTest assembleDebug`
- **iOS Companion Package**: `swift build --package-path ios && swift test --package-path ios`
