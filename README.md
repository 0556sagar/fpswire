# FPSWire

FPSWire is a root-first Android FPS and hardware telemetry monitor. It supports KernelSU/KernelSU Next, Magisk, APatch and Shizuku-backed shell access where the device exposes the required SurfaceFlinger and sysfs interfaces.

## High-refresh FPS monitoring

- Render-ready FPS is calculated from SurfaceFlinger's frameReadyTime timestamps; displayed FPS is calculated separately from actualPresentTime. The first is when a frame is ready to be presented, the second is when it became visible. This allows the app to show (for example) 185 render-ready FPS separately from a 120Hz display-present rate, instead of claiming the screen displayed 185 unique frames. The parser does not clamp values to 60, 120, 144 or 165 FPS.
- Regression tests cover 185 render-ready FPS, 120 displayed FPS and rates above 185 FPS (including 240 FPS).
- The detailed hardware telemetry pass runs every 2 seconds and batches CPU, GPU, thermal, battery, RAM and foreground reads in one shell command. The lightweight SurfaceFlinger frame-window sampler runs every 450 ms; Android's frame tracker keeps 128 records, so this interval leaves room for up to about 185 frames/second plus command latency.
- 1% low, 0.1% low and stutter counts are calculated from frame intervals. The 1% low remains unavailable until at least 100 frame intervals exist; 0.1% low remains unavailable until at least 1,000 intervals exist, rather than presenting a single worst frame as a statistically meaningful 0.1% result.
- The dashboard graph auto-scales in 60-FPS steps, so 185 render-ready FPS is shown on a 240-FPS range instead of being clipped by a fixed 120/180 scale. A 120 Hz panel such as the POCO F3 GT cannot visibly refresh 185 times per second, so render-ready and displayed FPS are shown as separate measurements.

If root/Shizuku access or the SurfaceFlinger layer is unavailable, the public-API fallback reports Android UI/display callback pace and labels it as UI FPS. That fallback is not game-render FPS.

## Gaming overlay

The floating overlay is intentionally compact to avoid hiding controls or gameplay. It starts with three readings (FPS, CPU temperature and GPU temperature), a small size and a translucent background.

Thirteen overlay layouts are available, including the original designs and expanded presets:

1. Minimal pill
2. Classic pill (original multi-row layout)
3. Slim bar
4. Micro stack
5. Glass capsule
6. Corner HUD
7. Neon grid
8. Terminal
9. Vertical stack
10. Dual focus
11. Retro HUD
12. Outline bar
13. Legacy RTSS (detailed device-and-metrics layout)

Every layout can be selected globally and saved as a per-game preset. Game preset selectors use a two-column layout so options remain visible on narrow screens.

The overlay can be dragged, its position is saved, and settings include opacity, text size, size scale, metric selection/order, position lock and touch-through mode. Touch-through makes the overlay non-touchable so game controls behind it can receive taps; disable it before dragging the overlay.

## App appearance

Five separate app appearance themes are available: Cyber Gaming, Pro Monitor, Liquid Glass, Clean Studio and Tactical HUD. The selected style is saved across app restarts.

## Game sessions and reports

Session history can include average FPS, 1% and 0.1% lows, stutters, thermal-throttle events, peak temperature, estimated battery drain and average power. Sessions can be compared, exported to CSV, shared as an image card or exported as PDF. Game profiles can store an overlay preset and automatic-recording preference.

## Build

The project uses Kotlin, Jetpack Compose, Android Gradle Plugin 8.7.2 and Gradle 8.9. GitHub Actions runs unit tests, Android Lint and a debug APK build on pushes to `main`. Release builds receive a matching incremented Android `versionCode` and semantic `versionName`.
