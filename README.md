# App Analysis v2

**App Analysis** is a real-time Android (10–17) system diagnostic, process monitor, and hardware profiler with **Shizuku ADB/Root bridge** support, optional **`su` root** deep control, and an **iOS Swift companion module** (`ios/`).

## Visual Architecture & Three Design Modes
- **Three Switchable Experience Modes** (Settings → Appearance Mode & Advanced):
  - **Ultra Liquid Glass — Maximalist (Default on Android 12+)**: Powered by `Kyant0/AndroidLiquidGlass` (`io.github.kyant0:backdrop` & `io.github.kyant0:shapes`) with real-time backdrop refraction, Gaussian blur, vibrancy, specular gyro highlights (`HighlightStyle.Default`), customizable surface opacity & blur intensity, `LiquidBottomTabs` capsule navigation, `LiquidButton`, `LiquidToggle`, `LiquidSlider`, and `Glasmio`-ported critically damped spring motion (`GlasmioAlertMotion`, `GlasmioSheetMotion`).
  - **Minimalist**: Separate flat studio precision system with `MinimalistTypography`, `MinimalistShapes`, crisp `1.dp` hairline borders, zero heavy shaders or blurs, and zero-tonal-elevation chrome.
  - **Legacy Mode (Advanced / Compatibility at bottom of Settings; Default on Android 10–11, Low-RAM, or Battery Saver)**: Original v1.0 Material 3 visual identity with zero shaders and `< 30 MB` RAM footprint, sharing all v2 features, Shizuku diagnostics, and system monitors.
- **Motion System & 60 / 30 / 10 Palette**:
  - Centralized `AppMotionSystem` (`EXPRESSIVE`, `CUSTOM_LIQUID_GLASS`, `STANDARD`) with animation intensity scaling and OS `reduceMotion` compliance.
  - Selectable 60/30/10 palettes (**Signal Red**, **Expressive Violet**, **Google Clean**, **Cyber Cyan**, **Emerald Pulse**, **Material You**) plus semantic indicators (**Blue** = RAM, **Red** = Network, **Amber** = Cache, **Green** = Healthy).

## Real Shizuku & Root (`su`) Integration
- **Shizuku Bridge (`dev.rikka.shizuku` 13.1.5 + AIDL `UserService`)**: Connects without full root (`uid=2000` ADB or `uid=0` Root) for elevated `/proc/meminfo`, `/proc/stat`, `/proc/loadavg`, `/sys/class/thermal`, `dumpsys meminfo`, `dumpsys batterystats`, direct `am force-stop`, `am kill`, and `pm trim-caches`.
- **Root (`su`) Hub**: Preserved and enhanced for Magisk / KernelSU / APatch devices.
- **System Capabilities Hub (`System` tab)**: Shows live active privilege tier, Shizuku/Root controls, and an interactive Capability Matrix with one-tap permission remediation.

## Diagnostics, Reports & Audio Studio
- **Customizable Intelligence Dashboard**: Reorderable, hideable cards with adjustable density (`Comfortable`, `Balanced`, `Compact`), smart debounced diagnostic alerts, Monitoring Profiles (`Balanced`, `Performance`, `Battery-Conscious`, `Diagnostic Deep`), CPU per-core clocks, ZRAM/Swap `/proc/meminfo` breakdown, OS `PowerManager` thermal state, Wi-Fi link details & ping check, Storage intelligence, Battery health & sparkline, and Top Consumers.
- **Diagnostic Report Studio**: Privacy-safe `.txt` and `.json` report export with configurable sections, scrollable live preview, SAF file save, and Android Share Sheet.
- **Sound Studio (`SoundPool`)**: Silent by default and respects device mute/vibrate mode. Drop optional `.mp3` audio cues in `app/src/main/assets/sfx/` (`sfx_tap_glass.mp3`, `sfx_tab_switch.mp3`, `sfx_refresh_pulse.mp3`, `sfx_boost_complete.mp3`, `sfx_alert_warning.mp3`, `sfx_shizuku_connected.mp3`) to activate tactile UI cues.

## Open-Source Credits
- **Kyant0 / AndroidLiquidGlass** (`Apache-2.0`): `com.kyant.backdrop`, `com.kyant.shapes`, interactive highlight & damped drag physics.
- **NEORUAA / Glasmio** (`Apache-2.0`): Critically damped alert & rubber-band sheet motion curves ported to Kotlin.
- **RikkaApps / Shizuku-API** (`Apache-2.0`): `dev.rikka.shizuku:api` & `provider` privileged binder bridge.
- **Google Fonts** (`SIL OFL 1.1`): Bundled *Plus Jakarta Sans* & *JetBrains Mono*.

## Cross-Platform & CI/CD
- **Android Build**: `gradle testDebugUnitTest assembleDebug`
- **iOS Companion Package**: `swift build --package-path ios && swift test --package-path ios`
