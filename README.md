# FPSWire

FPSWire is a root-first Android FPS and hardware telemetry monitor. It supports KernelSU/KernelSU Next, Magisk, APatch and Shizuku-backed shell access where the device exposes the required SurfaceFlinger and sysfs interfaces.

## High-refresh FPS monitoring

- FPS is calculated from SurfaceFlinger actual-present frame timestamps. The parser does not clamp values to 60, 120, 144 or 165 FPS.
- A regression test covers 185 FPS and rates above it (including 240 FPS).
- The detailed telemetry probe runs once per second. The lightweight SurfaceFlinger frame-window sampler runs at 250 ms so the compositor's rolling 128-frame latency buffer does not silently lose intervals during long gaming sessions.
- 1% low, 0.1% low and stutter counts are calculated from frame intervals when the device exposes SurfaceFlinger timestamps.
- The dashboard graph auto-scales in 60-FPS steps, so 185 FPS is shown on a 240-FPS range instead of being clipped by a fixed 120/180 scale. The measured rate is the rate reported by the Android compositor. It is not a promise that every phone can physically display 185 unique frames per second. A 120 Hz panel such as the POCO F3 GT cannot visibly refresh 185 times per second; the phone, game, Android frame-rate policy and compositor determine the rate that can actually be presented.

If root/Shizuku access or the SurfaceFlinger layer is unavailable, the public-API fallback reports Android UI/display callback pace and labels it as UI FPS. That fallback is not game-render FPS.

## Gaming overlay

The floating overlay is intentionally compact to avoid hiding controls or gameplay. It starts with three readings (FPS, CPU temperature and GPU temperature), a small size and a translucent background.

Five overlay presets are available:

1. Minimal pill
2. Slim bar
3. Micro stack
4. Glass capsule
5. Corner HUD

The overlay can be dragged, its position is saved, and settings include opacity, text size, size scale, metric selection/order, position lock and touch-through mode. Touch-through makes the overlay non-touchable so game controls behind it can receive taps; disable it before dragging the overlay.

## App appearance

Five separate app appearance themes are available: Cyber Gaming, Pro Monitor, Liquid Glass, Clean Studio and Tactical HUD. The selected style is saved across app restarts.

## Game sessions and reports

Session history can include average FPS, 1% and 0.1% lows, stutters, thermal-throttle events, peak temperature, estimated battery drain and average power. Sessions can be compared, exported to CSV, shared as an image card or exported as PDF. Game profiles can store an overlay preset and automatic-recording preference.

## Build

The project uses Kotlin, Jetpack Compose and Gradle. GitHub Actions runs unit tests and builds a debug APK on pushes to `main`.
