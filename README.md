<div align="center">

# DeskWatch

**Turn an old Android phone into a battery-sipping always-on desk clock.**
14 OLED watch faces · timer · alarms · no background polling, no internet permission.

![Android 5.0+ (API 21)](https://img.shields.io/badge/Android-5.0%2B%20%C2%B7%20API%2021-3DDC84?logo=android&logoColor=white)
![Kotlin 2.0.21](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)
![No internet permission](https://img.shields.io/badge/permissions-none%20%C2%B7%20no%20internet-2B2B2B)
![Latest release](https://img.shields.io/badge/release-v1.1.0-D9943B)

<img src="docs/screenshots/clock-landscape-bold-stand.webp" width="820" alt="DeskWatch in landscape on a desk stand showing the Bold Stand watch face">

<img src="docs/screenshots/watch-face-minimal-horizontal.webp" width="158" alt="Minimal Horizontal watch face">
<img src="docs/screenshots/watch-face-retro-seven-segment.webp" width="158" alt="Retro 7-Segment LED watch face">
<img src="docs/screenshots/watch-face-minimal-analog.webp" width="158" alt="Minimal Analog watch face">
<img src="docs/screenshots/watch-face-word-clock.webp" width="158" alt="Word Clock watch face">
<img src="docs/screenshots/watch-face-radial-rings.webp" width="158" alt="Radial Rings watch face">

<sub>Real screenshots from a 1080×2400 device at 10:08 — face tiles cropped to the display area.</sub>

[**Download the latest APK**](https://github.com/abhishekjnvk/DeskWatch/releases/latest) · [Build from source](#build-from-source) · [Watch faces](#watch-faces) · [Battery architecture](#battery-efficiency-architecture)

</div>

---

DeskWatch is a small native Android app (Kotlin, no Compose, no DI, no network) that gives a
retired phone a second life as a bedroom desk clock. It wakes the UI **once a minute** via
`ACTION_TIME_TICK`, paints true `#000000` so OLED pixels stay off, and hands timers and alarms
to `AlarmManager` so nothing keeps running in the background.

## Contents

- [Watch faces](#watch-faces)
- [Screens](#screens)
- [Always-on display](#always-on-display)
- [Timer](#timer)
- [Alarms](#alarms)
- [Battery-efficiency architecture](#battery-efficiency-architecture)
- [Install & build](#install--build)
- [Release signing](#release-signing)
- [Project structure](#project-structure)
- [Tips for an old phone](#tips-for-maximising-battery-life-on-an-old-phone)

---

## Watch faces

Fourteen faces, one tap apart. Every card in the in-app picker is the real `activity_main`
layout rendered through `ClockFaceRenderer`, so the preview is exactly what the clock shows.

| | | |
|:---:|:---:|:---:|
| <img src="docs/screenshots/watch-face-minimal-horizontal.webp" width="240" alt="Minimal Horizontal watch face"><br>**Minimal Horizontal**<br><sub>Extra-light digits on one line — the most restrained face, and the default.</sub> | <img src="docs/screenshots/watch-face-stacked-large.webp" width="240" alt="Stacked Large watch face"><br>**Stacked Large**<br><sub>Hours above minutes, cropped large enough to read from across the room.</sub> | <img src="docs/screenshots/watch-face-bold-stand.webp" width="240" alt="Bold Stand watch face"><br>**Bold Stand**<br><sub>Medium-weight digits sized for a landscape desk stand.</sub> |
| <img src="docs/screenshots/watch-face-outline-hollow.webp" width="240" alt="Outline Hollow (OLED Saver) watch face"><br>**Outline Hollow (OLED Saver)**<br><sub>Only thin digit outlines are lit, so the panel stays nearly dark.</sub> | <img src="docs/screenshots/watch-face-minimal-analog.webp" width="240" alt="Minimal Analog watch face"><br>**Minimal Analog**<br><sub>Hands and tick marks only, with an accent second hand.</sub> | <img src="docs/screenshots/watch-face-retro-seven-segment.webp" width="240" alt="Retro 7-Segment LED watch face"><br>**Retro 7-Segment LED**<br><sub>Calculator-style segments, with the unlit segments kept as faint ghosts.</sub> |
| <img src="docs/screenshots/watch-face-word-clock.webp" width="240" alt="Word Clock watch face"><br>**Word Clock**<br><sub>The time spelled out: *ten · oh · eight*.</sub> | <img src="docs/screenshots/watch-face-dot-matrix.webp" width="240" alt="Dot Matrix watch face"><br>**Dot Matrix**<br><sub>Digits drawn as dots — the lowest-lit digital face.</sub> | <img src="docs/screenshots/watch-face-binary-dots.webp" width="240" alt="Binary Dots watch face"><br>**Binary Dots**<br><sub>BCD columns (2-4-3-4 dots, read bottom-up) for people who like a puzzle at 3 a.m.</sub> |
| <img src="docs/screenshots/watch-face-radial-rings.webp" width="240" alt="Radial Rings watch face"><br>**Radial Rings**<br><sub>An accent minute arc ringing large digits; the seconds arc appears with *Show seconds*.</sub> | <img src="docs/screenshots/watch-face-flip-clock.webp" width="240" alt="Flip Clock watch face"><br>**Flip Clock**<br><sub>Split-flap cards with a seam through the middle.</sub> | <img src="docs/screenshots/watch-face-serif-elegant.webp" width="240" alt="Serif Elegant watch face"><br>**Serif Elegant**<br><sub>Serif numerals for a calmer, less technical looking dial.</sub> |
| <img src="docs/screenshots/watch-face-split-digital.webp" width="240" alt="Split Digital watch face"><br>**Split Digital**<br><sub>Hour and minute pulled apart by a hairline divider.</sub> | <img src="docs/screenshots/watch-face-day-progress.webp" width="240" alt="Day Progress watch face"><br>**Day Progress**<br><sub>The clock plus a bar showing how much of the day has already gone.</sub> |  |

Five dim accent colours (*Warm Amber*, *Pure White*, *Night Red*, *Soft Cyan*, *Dim Mint*) tint the
lit parts of any face. After dark, night mode can force the display to dim red instead.

<img src="docs/screenshots/watch-face-gallery-landscape.webp" width="820" alt="Watch face picker in landscape, three columns wide">

<sub>The picker on a stand: three columns in landscape, two in portrait, all previews live.</sub>

## Screens

| | |
|:---:|:---:|
| <img src="docs/screenshots/screen-timer-portrait.webp" width="250" alt="Timer screen with a running Pomodoro"><br>**Timer**<br>Presets, a custom H/M/S builder and a live ring with the target end time. | <img src="docs/screenshots/screen-alarms-portrait.webp" width="250" alt="Alarms screen with weekday and weekend alarms"><br>**Alarms**<br>Compact rows with repeat summary, countdown and a skip-next action. |
| <img src="docs/screenshots/screen-settings-portrait.webp" width="250" alt="Settings screen"><br>**Settings**<br>Face, accent colour, format, brightness, night window and burn-in guard. | <img src="docs/screenshots/watch-face-gallery-portrait.webp" width="250" alt="Watch face picker"><br>**Watch face**<br>A grid of live previews — tap one to apply it. |

<img src="docs/screenshots/screen-timer-landscape.webp" width="820" alt="Timer screen in landscape with countdown on the left and presets on the right">

Every screen follows the phone: each one runs the same accelerometer hysteresis follower, so the
timer, alarms, settings and picker rotate with the device (and each has its own landscape
layout — the timer becomes two panes, the picker three columns).

## Always-on display

- **Pure OLED black (`#000000`)** canvas so OLED/AMOLED pixels are genuinely off.
- **Zero-polling clock**: updates are driven by the OS `ACTION_TIME_TICK` broadcast, on the minute
  boundary. No `Handler` loop, no `Timer`, no wake locks. *Show seconds* is off by default because
  it costs 60× more redraws; when it is on, the ticker is scoped to the visible screen only.
- **Rotation that ignores the system rotation lock**: auto mode reads the accelerometer itself
  (`OrientationSensor` + `RotationFollower` with hysteresis) instead of trusting Android's
  rotation lock.
- **OLED burn-in guard**: deterministic pixel shift once per minute — *Lissajous Orbit*, *5×5 Grid
  Walk* or *Quadrant Sweep*, at subtle/standard/wide range, with optional alpha breathing.
- **Gestures**: tap anywhere for the floating dock (auto-hides after 5 s); swipe vertically
  anywhere on the clock to set brightness (saved automatically); double-tap for a quick timer.
- **Night auto-dim**: an overnight window (e.g. `22:00 – 07:00`) that dims further and can shift
  the display to circadian-friendly dim red.
- **Battery in the corner**: the charge pill sits top-right, out of the clock's way; the next alarm
  shows underneath as a pill.
- **Battery guardrails**: *keep screen on only while charging*, *low-battery auto-sleep (< 15%)*,
  optional *LCD peek timeout* that blacks the panel after inactivity, plus temperature warnings and
  an 80% charge reminder.
- **Native screensaver (`DreamService`)**: DeskWatch can start itself when the phone is docked or
  charging (Android *Screen saver* settings).

## Timer

- **9 built-in presets**: `1m` `3m` `5m` `10m` `15m` `Pomodoro (25m)` `30m` `45m` `1h`.
- **Custom H / M / S** built from compact ± steppers, with the duration spelled out in large digits
  above them (`DurationDraft` wraps 23→00 and 59→00) and an optional label such as *Tea* or *Focus*.
- **Manage presets**: *Edit* puts a ✕ on every card (built-ins included) with an *Undo* snackbar;
  long-press works too, and *Restore* brings deleted built-ins back.
- **Pomodoro chain**: after a Pomodoro run you can start a break of 0–60 minutes.
- **No background CPU**: no foreground countdown service and no wake lock. DeskWatch persists
  `endElapsedRealtime` + `endWallClockMillis` and schedules an exact `AlarmManager` wakeup.
- **On the AOD**: the timer pill counts down `mm:ss`, switching to `h:mm:ss` past an hour (turn off
  *Timer seconds on AOD* for whole minutes only).

## Alarms

- Create, edit, toggle and delete multiple alarms — one column in portrait, two in landscape.
- One-time or repeating weekday bitmasks, with quick chips for *Once*, *Weekdays*, *Weekends*,
  *Every day*; *Skip next* for a single missed morning.
- Custom ringtone picker (native system alarm tones — nothing bundled), configurable snooze
  (`5` `10` `15` `30` min), vibration and **Gentle Wake** (30-second volume crescendo).
- **Doze-proof scheduling** through `AlarmManager.setAlarmClock(...)`, restored automatically after
  a reboot or timezone change (`BootReceiver`).
- Full-screen lockscreen-waking alert (`AlarmAlertActivity`), with volume-button actions and
  auto-silence after 10 minutes so an unattended phone never drains flat.

## Battery-efficiency architecture

| Mechanism | Why it saves battery |
|---|---|
| `ACTION_TIME_TICK` broadcast | Wakes the UI **once per minute** instead of polling timers or running a 60 fps loop |
| `showSeconds` off by default | Avoids 60× more CPU and screen redraws per minute |
| `ACTION_BATTERY_CHANGED` sticky broadcast | Event-driven battery readout with zero polling |
| True `#000000` OLED canvas | Turns off most display pixels on AMOLED panels |
| `AlarmManager.setAlarmClock` | No persistent background services and no held wake locks for timers or alarms |
| `SharedPreferences` + JSON | No Room, SQLite, Compose or DI runtime — tiny APK, minimal RAM |
| No internet permission | Zero radios, zero analytics, zero surprise wakeups |
| 10-minute alert auto-silence | An unattended, ringing phone cannot flatten the battery |

## Install & build

**Fastest path:** download the signed APK from the
[latest release](https://github.com/abhishekjnvk/DeskWatch/releases/latest) and install it on the
phone (`adb install app-release.apk`, or copy it across and open it).

### Build from source

Requirements: Android Studio (Koala/Ladybug or newer) with JDK 17, or a terminal with the Android
SDK installed.

```bash
git clone https://github.com/abhishekjnvk/DeskWatch.git
cd DeskWatch
./gradlew assembleDebug        # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # 22 unit tests over the pure-Kotlin logic
```

To run it from Android Studio: open the folder, let Gradle sync (AGP `8.6.1`, Kotlin `2.0.21`,
`compileSdk 35`, `minSdk 21`), connect the phone with USB debugging enabled, and press **Run**.

### Release signing

```bash
./gradlew assembleRelease      # -> app/build/outputs/apk/release/app-release.apk
```

Release builds read `keystore.properties` from the repository root; when that file is missing the
release build is simply left unsigned, so CI and fresh clones still build.

```properties
storeFile=keystore/deskwatch-release.jks
storePassword=…
keyAlias=deskwatch
keyPassword=…
```

`keystore.properties`, `*.jks` and `*.keystore` are git-ignored — **keep them backed up and never
commit them.** Losing the key means you can no longer publish updates that install over an existing
release. Installing a release-signed APK over a debug build fails with
`INSTALL_FAILED_UPDATE_INCOMPATIBLE`; uninstall the old app first (which clears its data).

## Project structure

```
app/src/main/java/com/deskwatch/app/
├── ui/                 MainActivity (AOD), TimerActivity, AlarmActivity,
│                       SettingsActivity, ClockFaceActivity, AlarmAlertActivity
│   ├── ClockFaceRenderer.kt     one renderer for the clock, the picker and the screensaver
│   └── views/                   analog, 7-segment, dot matrix, binary, radial, flip, day progress
├── core/               OrientationSensor, RotationFollower, BurnInShifter, TimeFormatters,
│                       WordClockFormatter, DurationDraft, StorageHelper, ImmersiveHelper
├── data/               Prefs, AlarmStore, TimerStore (SharedPreferences + JSON)
├── alarm/              AlarmScheduler, AlarmTimeCalculator, AlarmReceiver, BootReceiver
├── timer/              TimerScheduler, TimerReceiver
└── dream/              DeskWatchDreamService (Android screen saver)
```

Screenshots in [`docs/screenshots`](docs/screenshots) are real device captures; re-capture them
by running the app and taking a screenshot — no mockups involved.

## Tips for maximising battery life on an old phone

- Turn on **Airplane Mode** and leave Wi-Fi off — cutting the cellular radio is the single biggest
  win on a retired phone.
- Disable or uninstall unused bloatware so background services stay quiet.
- Grant **ignore battery optimizations** and the **exact alarm** permission from DeskWatch settings
  on Android 12+.
- On OLED panels keep the **burn-in pixel shift** on and AOD brightness low (5 %–20 %).
- Optional: pick **DeskWatch AOD** in Android's *Display → Screen saver* so it starts by itself on a
  charging dock.
