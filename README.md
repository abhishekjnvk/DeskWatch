# DeskWatch

A lightweight, **ultra-battery-efficient** native Android Studio project designed to turn any old phone (Android 5.0+ / API 21+) into a minimalist Always-On Display desk clock, timer, and alarm.

## Features

### 1. Always-On Display (AOD)
- **Pure OLED pitch-black (`#000000`)** background so OLED/AMOLED pixels stay completely off.
- **Zero-polling clock updates**: driven by Android's OS-level `ACTION_TIME_TICK` broadcast (fires once per minute on the minute boundary — zero wasted CPU wakeups).
- **OLED burn-in protection**: gentle deterministic Lissajous pixel shift once per minute.
- **Responsive Portrait & Landscape desk-stand layouts** — landscape runs a bolder, larger clock face, and the battery sits in the top-right corner — with 14 watch faces (*Minimal Horizontal*, *Stacked Large*, *Bold Stand*, *Outline Hollow*, *Minimal Analog*, *Retro 7-Segment LED*, *Word Clock*, *Dot Matrix*, *Binary Dots*, *Radial Rings*, *Flip Clock*, *Serif Elegant*, *Split Digital*, *Day Progress*) and 5 dim accent colors (*Warm Amber*, *Pure White*, *Night Red*, *Soft Cyan*, *Dim Mint*).
- **Dedicated watch-face page** (`ClockFaceActivity`): a grid of live cards, each running the real `activity_main` layout through `ClockFaceRenderer`, so what you tap is exactly what the clock shows.
- **Rotation that ignores the system rotation lock**: Auto reads the accelerometer itself (`OrientationSensor`) and rotates the clock with the phone, even when Android's rotation lock is on.
- **Rotation everywhere, not just the clock**: timer, alarms, settings and watch faces each run the same accelerometer-hysteresis follower (`RotationFollower`) as the home screen, so every screen turns with the phone even with Android's rotation lock on — and each ships a layout for both orientations.
- **Quick gestures**:
  - **Tap anywhere** to reveal the floating dock (auto-hides after 5s).
  - **Swipe vertically** anywhere on the clock to adjust brightness live (saved automatically).
- **Night Mode Auto-Dim**: schedule an overnight window (e.g., `22:00 – 07:00`) that dims brightness further and optionally shifts the display to circadian-friendly dim red.
- **Battery in the corner**: the charge pill sits in the top-right corner of the screen so the clock itself stays uncluttered and never fights the dock.
- **Battery guardrails**: optional *Keep screen on only while charging* and *Low-battery auto-sleep (< 15%)*.
- **Native Screen Saver (`DreamService`)**: can automatically launch DeskWatch AOD whenever docked or charging.

### 2. Timer (Preset & Custom)
- **9 built-in presets**: `1m`, `3m`, `5m`, `10m`, `15m`, `Pomodoro (25m)`, `30m`, `45m`, `1h`.
- **Custom H / M / S timer** built from compact ± steppers with the duration spelled out in big digits above them (`DurationDraft` wraps 23→00 and 59→00), plus an optional label (e.g., *Tea*, *Focus*).
- **Two-pane landscape**: countdown and builder on the left, preset shelf on the right.
- **Delete any preset**: *Edit* puts a ✕ on every card (built-ins included) with an *Undo* snackbar, long-press works too, and *Restore* brings deleted built-ins back.
- **0% background CPU usage**: no foreground countdown service or wake lock! Persists `endElapsedRealtime` + `endWallClockMillis` and schedules exact wakeup via `AlarmManager`.
- **Live countdown on the AOD**: the timer pill shows `mm:ss` and switches to `h:mm:ss` once a timer runs past an hour (turn off *Timer seconds on AOD* for whole minutes), and the timer page adds a circular progress ring with the target end time underneath.

### 3. Alarm
- Create, edit, toggle, and delete multiple alarms, as a single column in portrait and two columns in landscape.
- Compact rows: big time on the left, switch and delete on the right, repeat and countdown under the time.
- One-time or repeating weekday bitmasks with quick chips (*Once*, *Weekdays*, *Weekends*, *Every day*).
- Custom ringtone selector (uses native system alarm tones — no bloated bundled audio).
- Configurable snooze (`5`, `10`, `15`, `30` min), vibration toggle, and **Gentle Wake** (smooth 30-second crescendo volume fade-in).
- **Doze-proof scheduling** via `AlarmManager.setAlarmClock(...)`, plus automatic restore after reboot or timezone changes (`BootReceiver`).
- Full-screen lockscreen-waking alert (`AlarmAlertActivity`) with auto-silence after 10 minutes so an unattended phone never drains flat.

---

## Battery-Efficiency Architecture

| Mechanism | Why it saves battery |
|---|---|
| `ACTION_TIME_TICK` broadcast | Wakes UI **once per minute** instead of polling timers or running 60fps loops |
| `showSeconds` OFF by default | Avoids 60× more CPU/screen redraws per minute |
| `ACTION_BATTERY_CHANGED` sticky broadcast | Event-driven battery readout with zero polling |
| True `#000000` OLED canvas | Turns off ~90%+ of display pixels on AMOLED panels |
| `AlarmManager.setAlarmClock` | Zero persistent background services or held WakeLocks for timers/alarms |
| `SharedPreferences` + JSON | Zero Room/SQLite/Compose/DI runtime overhead (tiny APK & minimal RAM) |
| No internet permission | Zero radios, zero analytics, zero wakeups |
| Auto-silence alert timeout (10m) | Prevents unattended ringing from killing an old battery |

---

## Open in Android Studio

1. Open the `DeskWatch` folder in **Android Studio** (Koala/Ladybug or newer).
2. Let Gradle sync (uses AGP `8.6.1`, Kotlin `2.0.21`, `compileSdk 35`, `minSdk 21`).
3. Connect your old phone via USB with Developer Options → USB Debugging enabled.
4. Click **Run** (`app` configuration).

### Command-line Build & Tests

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### Release build

Latest signed APK: **[DeskWatch v1.1.0](https://github.com/abhishekjnvk/DeskWatch/releases/latest)**

```bash
./gradlew assembleRelease      # -> app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # 22 unit tests
```

Release signing reads `keystore.properties` from the repository root; when the file is
absent the release build is left unsigned so CI and fresh clones still build.

```properties
storeFile=keystore/deskwatch-release.jks
storePassword=…
keyAlias=deskwatch
keyPassword=…
```

`keystore.properties`, `*.jks` and `*.keystore` are git-ignored — **keep them backed up
and never commit them.** Losing this key means you can no longer publish updates that
install over an existing release. Installing a release-signed APK over a debug build
fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; uninstall the old app first (this
clears its data).

---

## Tips for Maximizing Battery Life on an Old Phone
- Turn on **Airplane Mode** (keep Wi-Fi off if not needed) — cuts cellular radio drain dramatically.
- Disable or uninstall unused bloatware apps so background services stay quiet.
- Enable **DeskWatch → Settings → Ignore battery optimizations** and **Exact Alarm permission** on Android 12+.
- For OLED screens, keep **OLED burn-in pixel shift** enabled and keep AOD brightness low (5%–20%).
- Optional: enable **DeskWatch AOD** inside Android **Display → Screen saver (Daydream)** to activate automatically when placed on a charging dock.
