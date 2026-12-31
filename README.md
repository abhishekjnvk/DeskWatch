# DeskWatch

A lightweight, **ultra-battery-efficient** native Android Studio project designed to turn any old phone (Android 5.0+ / API 21+) into a minimalist Always-On Display desk clock, timer, and alarm.

## Features

### 1. Always-On Display (AOD)
- **Pure OLED pitch-black (`#000000`)** background so OLED/AMOLED pixels stay completely off.
- **Zero-polling clock updates**: driven by Android's OS-level `ACTION_TIME_TICK` broadcast (fires once per minute on the minute boundary — zero wasted CPU wakeups).
- **OLED burn-in protection**: gentle deterministic Lissajous pixel shift once per minute.
- **Responsive Portrait & Landscape desk-stand layouts** with 3 clock styles (*Minimal Horizontal*, *Stacked Large*, *Bold Stand*) and 5 dim accent colors (*Warm Amber*, *Pure White*, *Night Red*, *Soft Cyan*, *Dim Mint*).
- **Quick gestures**:
  - **Tap anywhere** to reveal the floating dock (auto-hides after 5s).
  - **Swipe vertically** anywhere on the clock to adjust brightness live (saved automatically).
- **Night Mode Auto-Dim**: schedule an overnight window (e.g., `22:00 – 07:00`) that dims brightness further and optionally shifts the display to circadian-friendly dim red.
- **Battery guardrails**: optional *Keep screen on only while charging* and *Low-battery auto-sleep (< 15%)*.
- **Native Screen Saver (`DreamService`)**: can automatically launch DeskWatch AOD whenever docked or charging.

### 2. Timer (Preset & Custom)
- **9 built-in presets**: `1m`, `3m`, `5m`, `10m`, `15m`, `Pomodoro (25m)`, `30m`, `45m`, `1h`.
- **Custom H / M / S timer** with optional label (e.g., *Tea*, *Focus*).
- **Save custom presets** (long-press any saved custom preset to delete).
- **0% background CPU usage**: no foreground countdown service or wake lock! Persists `endElapsedRealtime` + `endWallClockMillis` and schedules exact wakeup via `AlarmManager`.
- **Timer Ultra-Low-Power AOD mode**: optionally displays target end time (`Ends 15:30`) on the AOD screen instead of 1-second redraws.

### 3. Alarm
- Create, edit, toggle, and delete multiple alarms.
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

---

## Tips for Maximizing Battery Life on an Old Phone
- Turn on **Airplane Mode** (keep Wi-Fi off if not needed) — cuts cellular radio drain dramatically.
- Disable or uninstall unused bloatware apps so background services stay quiet.
- Enable **DeskWatch → Settings → Ignore battery optimizations** and **Exact Alarm permission** on Android 12+.
- For OLED screens, keep **OLED burn-in pixel shift** enabled and keep AOD brightness low (5%–20%).
- Optional: enable **DeskWatch AOD** inside Android **Display → Screen saver (Daydream)** to activate automatically when placed on a charging dock.
