# Scroll Timer

## What it is
An Android app that floats a live timer over **TikTok** and **Instagram** while you're in them. The timer shows the time spent in both apps **combined today**, counted from midnight. That includes time from before the app was installed, because it replays the phone's usage history.

- It ticks every second.
- It's dark grey until 30 minutes, orange from 30 minutes, and red from 60 minutes.
- You can drag it anywhere and it remembers where you put it.
- It's hidden whenever another app is open.
- It resets at midnight and restarts after a reboot or an app update.

## Status
| | |
|---|---|
| Builds | ✅ `assembleDebug` succeeds (only a deprecation warning) |
| Tested on a real phone | ❌ **Not yet.** No device was connected while building it. |
| Git | Repo initialised on `main`, one commit. **Not pushed yet.** |
| GitHub | Not created yet. The `gh` CLI is installed and signed in as `panthare1`. |

To push:
```powershell
gh repo create scroll-timer --private --source . --push
```

## Build
You need the Android SDK (found at `%LOCALAPPDATA%\Android\Sdk`) and a JDK 17 or newer. Android Studio's bundled JBR works.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
# output: app\build\outputs\apk\debug\app-debug.apk
```

- `local.properties`, which holds the SDK path, is git-ignored. On a new machine, create it or open the project in Android Studio.
- Toolchain versions: Gradle 9.4.1, Android Gradle Plugin 9.2.1 (with its built-in Kotlin support, so there's no separate Kotlin plugin), compileSdk 36.1, minSdk 26, targetSdk 36.
- The app has **no library dependencies**. It uses only the plain Android framework (`android.app.Activity`, no AndroidX).

## Install on a phone
- **With a cable:** `adb install -r app\build\outputs\apk\debug\app-debug.apk`. adb is at `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`.
- **Without a cable:** copy the APK to the phone and open it.

On first launch the user has to grant two permissions:
1. **Usage access**, to see which app is in the foreground.
2. **Display over other apps**, to draw the timer.

The notification permission is requested on Android 13 and later. It's only used for the required "running" notification.

## Code map
```
app/src/main/
├── AndroidManifest.xml          permissions, specialUse foreground service, boot receiver
└── java/com/scrolltimer/
    ├── TimerService.kt          all the real logic (see below)
    ├── MainActivity.kt          setup screen: permission buttons + on/off toggle
    └── BootReceiver.kt          restarts the service on boot / app update
```

### How `TimerService` works
- **Foreground service.** Type `specialUse`, with a minimum-importance notification. Returns `START_STICKY`.
- **Polling.** Runs once a second, and only while the screen is on. A screen on/off broadcast receiver pauses and resumes it.
- **Usage events.** Each tick reads `UsageStatsManager.queryEvents(lastEventTime + 1, now)`. The very first tick reads from midnight, which rebuilds today's total.
- **State machine.** It tracks `foregroundPkg` and `foregroundSince`:
  - `ACTIVITY_RESUMED` of a different package ends the current session and starts a new one.
  - `ACTIVITY_PAUSED` or `ACTIVITY_STOPPED` of the current package ends the session.
  - Screen off, keyguard shown and device shutdown all end the session.
  - When a session in a tracked app ends, its time is added to `accumulatedMs`.
- **Displayed total.** `accumulatedMs` plus the time in the current session, if that session is in a tracked app.
- **Midnight.** The total resets to zero. A session that's still open keeps going and counts from 00:00.
- **Overlay.** A single `TextView` added with `TYPE_APPLICATION_OVERLAY` and `FLAG_NOT_FOCUSABLE`, shown or hidden by changing its visibility. Its drag position is saved in the SharedPreferences file `overlay`.
- **Settings.** The on/off toggle is stored in the SharedPreferences file `settings`, key `enabled`, which defaults to `true`.

### Things you can change (top of `TimerService.kt`)
- `TRACKED_PACKAGES`: the apps that count. Currently `com.zhiliaoapp.musically` and `com.ss.android.ugc.trill` (both TikTok) and `com.instagram.android`.
- `WARN_MINUTES` and `ALARM_MINUTES`: the colour thresholds.

If you add a package, also add it to the `<queries>` block in the manifest. That isn't strictly needed for usage events, but it keeps things consistent.

## Known risks / things to check first
1. **Test on a real device.** Verify that:
   - the timer appears and hides correctly;
   - today's total matches Settings → Digital Wellbeing (it should be close);
   - switching between screens inside Instagram doesn't reset or double-count the timer.
2. **Background killing.** On Xiaomi, Samsung and Huawei the battery setting for the app may need to be **Unrestricted**, or the service gets killed.
3. **Event delay.** Usage events can arrive a second or two late, so the timer may appear or hide slightly after the app switch.
4. **Event time ordering.** Event processing assumes events are stored in time order. Each query starts at the newest timestamp already seen and skips the events at that millisecond that were already handled.
5. **Deprecation warning.** `unsafeCheckOpNoThrow` is deprecated in compileSdk 36. It still works, but could be replaced with `checkOpRawNoThrow` / `noteOp` variants later.
6. **Unsigned release builds.** The release build is signed with the debug key, which is fine for sideloading but not for the Play Store.

## Ideas not done yet
- Separate totals per app instead of one combined number.
- Count total screen time instead of only the tracked apps.
- Choose the tracked apps and thresholds in the setup screen instead of in code.
- A vibration or "you've hit X minutes" nudge at each threshold.
- A small history or chart of previous days.
