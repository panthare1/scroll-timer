# Scroll Timer

An Android app that puts a small floating timer over **TikTok** and **Instagram**. The timer shows how much time you have spent in those apps **today, added together**. It ticks up every second while you scroll and disappears as soon as you leave.

The app is small: three Kotlin files, no extra libraries and no internet access. This README explains every feature and walks through almost every line of code in plain language, so you can check exactly what the app does.

---

## Contents

**Part 1: Using the app**
1. [What it does](#1-what-it-does)
2. [What it does *not* do (privacy)](#2-what-it-does-not-do-privacy)
3. [Installing it](#3-installing-it)
4. [The permissions, and why each one is needed](#4-the-permissions-and-why-each-one-is-needed)
5. [Using it day to day](#5-using-it-day-to-day)
6. [Troubleshooting](#6-troubleshooting)
7. [Known limitations](#7-known-limitations)

**Part 2: How it works**

8. [The big idea, without code](#8-the-big-idea-without-code)
9. [Words you'll see (glossary)](#9-words-youll-see-glossary)

**Part 3: The code, line by line**

10. [Map of the project files](#10-map-of-the-project-files)
11. [Build files](#11-build-files)
12. [AndroidManifest.xml: the app's ID card](#12-androidmanifestxml-the-apps-id-card)
13. [MainActivity.kt: the setup screen](#13-mainactivitykt-the-setup-screen)
14. [BootReceiver.kt: restarting after a reboot](#14-bootreceiverkt-restarting-after-a-reboot)
15. [TimerService.kt: the engine](#15-timerservicekt-the-engine)

**Part 4: For developers**

16. [Building, installing and releasing](#16-building-installing-and-releasing)
17. [Changing which apps are tracked, or the colours](#17-changing-which-apps-are-tracked-or-the-colours)
18. [Ideas not done yet](#18-ideas-not-done-yet)

---

# Part 1: Using the app

## 1. What it does

| Feature | What you see | How it works, in short |
|---|---|---|
| **Floating timer** | Text like `⏱ 12:34 today` floats on top of TikTok or Instagram. It has a **transparent background**, so only the numbers show, with a soft dark outline that keeps them readable on any video or photo. | The app is allowed to draw over other apps (the same permission chat bubbles use). |
| **One combined total** | Time in TikTok *and* Instagram is added into one number. 10 min of TikTok plus 5 min of Instagram shows `15:00`. | Every tracked app's time goes into the same running sum. |
| **Counts the whole day, even before you installed it** | If you install it at 3 pm, it already shows your time since midnight. | Android keeps a private log of which app was opened and when. The app reads that log from midnight. |
| **Live, every second** | The seconds tick up while you scroll. | The app checks once a second. |
| **Colour warnings** | The numbers are **white** under 30 min, **orange** from 30 min and **red** from 60 min. | It compares the total with two thresholds. |
| **Drag it anywhere** | Hold the timer and drag it. It stays where you leave it, even after a restart. | The position is saved on the phone. |
| **Never lost off-screen** | If the timer ends up off the edge (after rotating the phone, for example) it snaps back into view. | Its position is checked against the screen size. |
| **Hidden everywhere else** | Open any other app, the home screen or the lock screen and the timer disappears. | It's only shown while a tracked app is in front. |
| **Resets at midnight** | At 00:00 the timer goes back to `0:00`. If you're scrolling at midnight, it keeps counting from 00:00. | It notices the date has changed. |
| **Survives restarts** | After a reboot or an app update it starts again on its own. | It listens for the "phone finished booting" and "app updated" signals. |
| **On/off switch** | The setup screen has a "Turn timer off / on" button. | The choice is saved and respected after reboots too. |
| **Battery friendly** | You shouldn't notice it in battery stats. | It stops checking while the screen is off. |
| **A quiet notification** | A silent, low-priority "Scroll timer is watching" notification. | Android requires apps that keep running in the background to show one. Tap it to open the setup screen. |

## 2. What it does *not* do (privacy)

- **It has no internet access.** The app never asks for the `INTERNET` permission, so Android won't let it send anything anywhere. Everything stays on your phone.
- **It doesn't see what you watch, read or type.** Android's usage log only says things like *"Instagram's screen X came to the front at 14:02:07"*. It holds no content, messages or videos.
- **It saves almost nothing.** Only two small things are stored, both in the app's private storage:
  1. whether the timer is switched on or off;
  2. where you dragged the timer to (two numbers: x and y).

  It doesn't even store your daily totals. It recalculates them from Android's log each time.
- **No accounts, no ads, no analytics, no libraries from other companies.**
- **No backups.** `allowBackup="false"` means its data isn't copied to Google backups.

## 3. Installing it

1. On your phone, open the repo's **Releases** page on GitHub (sign in first if the repo is private).
2. Open the newest release and tap the `.apk` file under **Assets** to download it.
3. Open the downloaded file. Android asks whether your browser may install apps. Allow it, then tap **Install**.
4. Google Play Protect may say the app is unknown. That's normal for apps that aren't from the Play Store. Choose **Install anyway**.
5. Open **Scroll Timer** and follow section 4.

**Updating:** install the newer APK the same way, over the old one. Your settings stay.

## 4. The permissions, and why each one is needed

The setup screen has two buttons. You must turn on both in Android's settings:

| Button | What you turn on | Why the app needs it | Without it |
|---|---|---|---|
| **1. Allow usage access** | Settings → *Usage access* → Scroll Timer → on | So the app can read Android's log of *which app is in front, and since when*. That's how it knows you're in TikTok and how long you've been there. | The app can't know which app is open. Nothing works. |
| **2. Allow display over other apps** | Settings → *Display over other apps* → Scroll Timer → on | So the timer can float on top of TikTok and Instagram. | The app counts, but can't show you anything. |

On Android 13 and newer it also asks once to **show notifications**. If you say no, the app still works; you just won't see its notification.

The full list from the app's manifest (section 12), in plain words:

| Permission | Plain meaning |
|---|---|
| `PACKAGE_USAGE_STATS` | Read which app is in front (the "usage access" above). |
| `SYSTEM_ALERT_WINDOW` | Draw on top of other apps (the "display over other apps" above). |
| `FOREGROUND_SERVICE` | Keep running in the background with a notification. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Newer Android versions ask *why* you run in the background. This app's reason is "special use: an on-screen timer". |
| `POST_NOTIFICATIONS` | Show that background notification (Android 13+). |
| `RECEIVE_BOOT_COMPLETED` | Be told when the phone finishes starting, so the timer can restart. |

## 5. Using it day to day

- Open TikTok or Instagram. The timer appears within about a second.
- Drag it out of the way if it covers something.
- Leave the app and the timer disappears. Come back and it carries on from the same total.
- To pause it completely, open Scroll Timer and tap **Turn timer off**. Tap again to turn it back on.

## 6. Troubleshooting

| Problem | Fix |
|---|---|
| The timer never shows up | Open Scroll Timer. Both buttons should have a ✓. If not, tap the one without a ✓ and turn it on. Also check that the status says "Running". |
| It works for a while, then stops until I open Scroll Timer | Your phone's battery saver is killing it. That's common on Xiaomi, Samsung, Huawei, OnePlus and Oppo. Go to **Settings → Apps → Scroll Timer → Battery** and choose **Unrestricted** (sometimes called "No restrictions" or "Don't optimise"). |
| The total is a little different from Digital Wellbeing | A small difference is normal. The two count slightly differently, for example around the moment you lock the screen. |
| The timer covers a button | Drag it somewhere else. It remembers the new place. |
| It appears or hides a second late | Android writes its usage log with a short delay. This is expected. |

## 7. Known limitations

- **Battery savers** on some phone brands may stop the app (see above).
- **About a one-second delay**, because Android's log isn't instant.
- **Split screen:** if two apps are on screen at once, only the one you touched last counts as "in front".
- **Scrolling across midnight right after the phone restarts:** if Scroll Timer restarts after midnight while TikTok has been open since *before* midnight, it may not show until you switch apps once.
- **Debug-signed APK:** the APK is signed with a developer test key. That's fine for installing yourself, but not for the Play Store. An APK built on a different computer can't install over this one without uninstalling first.

---

# Part 2: How it works

## 8. The big idea, without code

Imagine Android keeps a **diary** behind the scenes. Every time a screen of any app comes to the front or goes away, it writes a line:

```
14:02:07.120  Instagram  FeedScreen      came to front   (RESUMED)
14:09:30.004  Instagram  FeedScreen      going away      (PAUSED)
14:09:30.050  Instagram  CommentsScreen  came to front   (RESUMED)
14:09:30.400  Instagram  FeedScreen      fully hidden    (STOPPED)
14:11:00.000  Instagram  CommentsScreen  going away      (PAUSED)
14:11:00.020  Launcher   HomeScreen      came to front   (RESUMED)
```

Scroll Timer is a bookkeeper reading that diary:

1. **Once a second** it reads any new lines since last time.
2. It remembers **which app is in front right now**, and **since when**.
3. When a tracked app (TikTok/Instagram) leaves the front, the bookkeeper adds that stretch of time to **today's total**.
4. While a tracked app is in front, the timer on screen shows:
   **today's total + how long you've been in the current stretch**.
5. On its first run (and after a reboot or a change of time zone) it reads the diary **from midnight**. That's why it knows about time spent before it was started.

Applying this to the diary above:
- 14:02:07 → Instagram's feed comes to the front. A stretch starts.
- 14:09:30 → the feed goes away. **+7 min 23 s** is added. The comments screen of Instagram comes to the front, so a new stretch starts at once.
- The feed's "fully hidden" line at 14:09:30.4 is about a screen that's **no longer the one in front**, so it's **ignored**. Without that rule, opening comments would wrongly stop the timer.
- 14:11:00 → comments go away. **+1 min 30 s** is added. The home screen comes to the front. It isn't tracked, so the timer hides.
- Today's total: **8 min 53 s**.

It also ends the stretch when the **screen turns off**, the **lock screen appears** or the **phone shuts down**.

The program is split into three parts:

```
 ┌───────────────┐   starts    ┌───────────────────────────────────────┐
 │ MainActivity  │───────────▶ │ TimerService (keeps running)          │
 │ setup screen  │             │  • every second: read diary           │
 └───────────────┘             │  • update today's total               │
 ┌───────────────┐   starts    │  • show / hide / recolour the timer   │
 │ BootReceiver  │───────────▶ │  • pause while the screen is off      │
 │ after reboot  │             └───────────────────────────────────────┘
 └───────────────┘
```

## 9. Words you'll see (glossary)

| Word | Meaning |
|---|---|
| **Kotlin** | The programming language the app is written in. |
| **Android framework** | The building blocks Android provides to every app (screens, buttons, notifications…). This app uses only these, with no extra libraries. |
| **Package name** | An app's unique ID. TikTok is `com.zhiliaoapp.musically`, Instagram is `com.instagram.android`, this app is `com.scrolltimer`. |
| **Activity** | One screen of an app. Instagram's feed and its comments can be separate activities. |
| **Usage event** | One line in Android's "diary" (section 8): which activity of which app did what, and when. |
| **Resumed / Paused / Stopped** | Usage events meaning a screen *came to the front* / *is leaving the front* / *is fully hidden*. |
| **Service** | Part of an app that runs without a screen of its own. |
| **Foreground service** | A service Android lets keep running, on condition that it shows a notification so you know. |
| **Overlay** | A small window drawn on top of other apps. Here, it's the timer. |
| **Broadcast / receiver** | Android announcing system news ("screen turned off", "phone finished booting"), and the code that listens for it. |
| **Intent** | A message that says "open this screen" or "start this service". |
| **SharedPreferences** | A tiny private settings file where an app can save small values. |
| **Handler** | A tool for saying "run this code again in 1 second". |
| **Timestamp / millisecond** | Time stored as the number of milliseconds since 1 January 1970. 1 second = 1000 ms. |
| **dp / sp** | Size units that look the same on any screen. dp is for sizes; sp is for text, and also follows your font-size setting. |
| **SDK / API level** | The Android version number for programmers. API 26 = Android 8.0, API 36 = Android 16. |
| **Gradle** | The tool that turns the source code into an installable `.apk` file. |
| **APK** | The installable app file. |

---

# Part 3: The code, line by line

## 10. Map of the project files

```
timer/
├── README.md                     this file
├── settings.gradle.kts           tells Gradle which parts the project has
├── build.gradle.kts              project-wide build settings
├── gradle.properties             build tool options
├── gradlew, gradlew.bat          scripts that run Gradle (Mac/Linux, Windows)
├── gradle/wrapper/               downloads the right Gradle version automatically
├── .gitignore                    files Git should NOT save
├── .gitattributes                line-ending rules for Git
└── app/
    ├── build.gradle.kts          build settings for the app itself
    └── src/main/
        ├── AndroidManifest.xml   the app's ID card: permissions and parts
        └── java/com/scrolltimer/
            ├── MainActivity.kt   the setup screen
            ├── BootReceiver.kt   restarts the timer after a reboot or update
            └── TimerService.kt   the engine: reads the diary, draws the timer
```

## 11. Build files

These files don't change what the app does. They tell the build tool **how to turn the code into an APK**.

### `settings.gradle.kts`
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
```
- Where to download **build tool add-ons** (plugins) from: Google's, Maven Central's and Gradle's own online stores.

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
```
- Where to download **code libraries** from, if the app ever uses any. It currently uses none.
- `FAIL_ON_PROJECT_REPOS` means "only this list is allowed". Individual parts of the project can't quietly add other download sources.

```kotlin
rootProject.name = "ScrollTimer"
include(":app")
```
- The project's name, and the fact that it has one part, the folder `app`.

### `build.gradle.kts` (top folder)
```kotlin
plugins {
    id("com.android.application") version "9.2.1" apply false
}
```
- Says which version of the **Android build plugin** to use (9.2.1).
- `apply false` means: make it available, but don't use it here. The `app` folder uses it.

### `app/build.gradle.kts`
```kotlin
plugins {
    id("com.android.application")
}
```
- "This folder is an Android app." The plugin also handles Kotlin, so no separate Kotlin plugin is needed.

```kotlin
android {
    namespace = "com.scrolltimer"
```
- The code's home "address". It matches the `package com.scrolltimer` line at the top of each Kotlin file.

```kotlin
    compileSdk {
        version = release(36) { minorApiLevel = 1 }
    }
```
- Build against the newest Android building blocks: Android 16, API level 36.1.

```kotlin
    defaultConfig {
        applicationId = "com.scrolltimer"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
    }
```
- `applicationId`: the app's unique ID on the phone.
- `minSdk = 26`: works on **Android 8.0 and newer**.
- `targetSdk = 36`: written for, and follows the rules of, Android 16.
- `versionCode`: a whole number that **must go up with every release**, or Android refuses to install the update.
- `versionName`: the friendly version shown to people.

```kotlin
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}
```
- For the "release" build:
  - `isMinifyEnabled = false`: don't shrink or scramble the code. The APK stays easy to inspect.
  - `signingConfig = debug`: sign it with the developer test key. Every APK must be signed. This key is fine for installing yourself, not for the Play Store.

### `gradle.properties`
```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
```
- Let the build tool use up to 2 GB of memory, and read files as UTF-8, so symbols like `⏱` and `✓` work.
- `android.useAndroidX=true` is a standard setting for Android's newer support libraries. This app doesn't use any, so it has no effect.

### `gradlew`, `gradlew.bat`, `gradle/wrapper/*`
- The **Gradle wrapper**. Run `gradlew` and it downloads the exact Gradle version written in `gradle-wrapper.properties` (9.4.1) and builds with it. Everyone gets the same build without installing Gradle by hand.
- `gradlew` is for Mac/Linux; `gradlew.bat` is for Windows. `gradle-wrapper.jar` is the small program that does the download.

### `.gitignore`
```
.gradle/
build/
local.properties
.idea/
*.iml
*.apk
```
- Files Git should **not** save: temporary build output, the per-computer file holding your Android SDK location (`local.properties`), Android Studio's settings, and built APKs. APKs are published as GitHub Release files instead.

### `.gitattributes`
```
gradlew text eol=lf
*.bat text eol=crlf
*.jar binary
```
- Line-ending rules. Windows and Mac/Linux end lines differently, and scripts break if they get the wrong kind. `binary` means "never touch this file's bytes".

## 12. `AndroidManifest.xml`: the app's ID card

Android reads this file to learn what the app is made of and what it's allowed to do.

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
```
- Standard opening. The two `xmlns` lines define the `android:` and `tools:` prefixes used below.

```xml
    <uses-permission
        android:name="android.permission.PACKAGE_USAGE_STATS"
        tools:ignore="ProtectedPermissions" />
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
```
- The six permissions, explained in [section 4](#4-the-permissions-and-why-each-one-is-needed).
- `tools:ignore="ProtectedPermissions"` silences a build warning. Usage access is normally for system apps, but users are allowed to grant it to any app by hand in Settings, which is what you do.
- Note what's **missing**: there's no `INTERNET` permission, so the app cannot go online.

```xml
    <queries>
        <package android:name="com.zhiliaoapp.musically" />
        <package android:name="com.ss.android.ugc.trill" />
        <package android:name="com.instagram.android" />
    </queries>
```
- Since Android 11, apps can't see which other apps are installed unless they list them. This lists the three tracked apps. Reading usage events works without it; it's here for consistency.

```xml
    <application
        android:label="Scroll Timer"
        android:icon="@android:drawable/ic_menu_recent_history"
        android:theme="@android:style/Theme.DeviceDefault.Light.NoActionBar"
        android:allowBackup="false">
```
- `label`: the name under the app icon.
- `icon`: a built-in Android clock-with-arrow icon. The app has no custom icon yet.
- `theme`: the phone's own light style, without a title bar.
- `allowBackup="false"`: don't copy the app's data to cloud backups.

```xml
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
```
- Registers the setup screen.
- `MAIN` + `LAUNCHER` mean "put an icon for this screen in the app drawer".
- `exported="true"` lets the home screen (another app) open it.

```xml
        <service
            android:name=".TimerService"
            android:exported="false"
            android:foregroundServiceType="specialUse">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="Shows an on-screen timer of today's time spent in TikTok and Instagram" />
        </service>
```
- Registers the background engine.
- `exported="false"`: other apps can't start or control it.
- `foregroundServiceType="specialUse"` and the `property`: Android 14+ requires a stated reason for running in the background. This is it, in plain words.

```xml
        <receiver
            android:name=".BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
            </intent-filter>
        </receiver>
    </application>
</manifest>
```
- Registers the restart helper. It listens for two system announcements: **the phone finished starting up**, and **this app was just updated**.
- `exported="true"` is required so Android can deliver those announcements. Only Android itself is allowed to send them.

## 13. `MainActivity.kt`: the setup screen

This is the screen you see when you tap the app icon. It is built in code, without a separate layout file.

```kotlin
package com.scrolltimer
```
- This file belongs to the app's code "address".

```kotlin
import android.Manifest
import android.app.Activity
...
import android.widget.TextView
```
- `import` lines list the Android building blocks the file uses: screens, buttons, text, settings, permission checks.

```kotlin
/** Setup screen: grant the two permissions, then the timer runs on its own. */
class MainActivity : Activity() {
```
- Defines the screen. `: Activity()` means "this is an Android screen".

```kotlin
    private lateinit var status: TextView
    private lateinit var usageBtn: Button
    private lateinit var overlayBtn: Button
    private lateinit var toggleBtn: Button
```
- Four things on the screen the code needs to update later: the status line and three buttons.
- `lateinit` means "these will be filled in shortly, when the screen is built".

### Building the screen: `onCreate`
```kotlin
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
```
- `onCreate` runs once when the screen opens. The `super` line lets Android do its own setup first.

```kotlin
        val dp = resources.displayMetrics.density
        val pad = (24 * dp).toInt()
```
- Works out how many real pixels one dp is on this phone, then sets a standard spacing of 24 dp.

```kotlin
        val title = TextView(this).apply {
            text = "Scroll Timer"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            setTextColor(Color.BLACK)
        }
```
- The big black title "Scroll Timer", size 28.

```kotlin
        val info = TextView(this).apply {
            text = "When TikTok or Instagram is open, a timer floats on screen showing " +
                "how long you've spent in them today. Drag it wherever you like."
            setPadding(0, pad / 2, 0, pad)
        }
```
- The explanation text under the title, with some space above and below.

```kotlin
        status = TextView(this).apply { setPadding(0, 0, 0, pad / 2) }
```
- The status line. Its text is filled in by `refresh()` below.

```kotlin
        usageBtn = Button(this).apply {
            text = "1. Allow usage access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
```
- Button 1. Tapping it opens Android's **Usage access** settings page, where you switch Scroll Timer on.

```kotlin
        overlayBtn = Button(this).apply {
            text = "2. Allow display over other apps"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        }
```
- Button 2. Tapping it opens the **Display over other apps** page. `"package:$packageName"` jumps straight to *this* app's switch.

```kotlin
        toggleBtn = Button(this).apply { setOnClickListener { toggle() } }
```
- Button 3, the on/off switch. Tapping it runs `toggle()`.

```kotlin
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.WHITE)
            addView(title); addView(info); addView(status)
            addView(usageBtn); addView(overlayBtn); addView(toggleBtn)
        })
```
- Stacks everything in a single column on a white background, from top to bottom, and shows it.

```kotlin
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
```
- On Android 13 (API 33) and newer, if notifications aren't allowed yet, show Android's "Allow notifications?" pop-up.
- The `1` is just a label for this request. The app doesn't need to react to the answer.

### Every time you come back to the screen: `onResume`
```kotlin
    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // Start automatically once both permissions are granted (unless the user turned it off).
        if (allGranted(this) && prefs.getBoolean("enabled", true)) TimerService.start(this)
        refresh()
    }
```
- `onResume` runs whenever the screen comes to the front, including when you come back from Settings after granting a permission.
- Opens the private settings file `settings`.
- If **both permissions are on** and the timer is **switched on** (default: on), it starts the timer engine. Starting it when it's already running does nothing harmful.
- Then it updates the buttons and status line.

### The on/off switch: `toggle`
```kotlin
    private fun toggle() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val enabled = !prefs.getBoolean("enabled", true)
        prefs.edit().putBoolean("enabled", enabled).apply()
        if (enabled && allGranted(this)) TimerService.start(this) else TimerService.stop(this)
        refresh()
    }
```
- Reads the current on/off value, flips it (`!` means "the opposite"), and saves it.
- If it's now on (and permissions are granted) it starts the engine; otherwise it stops it.
- Then it updates the screen.

### Updating what the screen shows: `refresh`
```kotlin
    private fun refresh() {
        val usage = hasUsageAccess(this)
        val overlay = Settings.canDrawOverlays(this)
        val enabled = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("enabled", true)
```
- Checks three things: usage access on? Overlay allowed? Timer switched on?

```kotlin
        usageBtn.text = (if (usage) "✓ " else "") + "1. Allow usage access"
        overlayBtn.text = (if (overlay) "✓ " else "") + "2. Allow display over other apps"
        usageBtn.isEnabled = !usage
        overlayBtn.isEnabled = !overlay
```
- Puts a ✓ in front of each permission button that's done, and greys it out because there's nothing left to do.

```kotlin
        toggleBtn.isEnabled = usage && overlay
        toggleBtn.text = if (enabled) "Turn timer off" else "Turn timer on"
```
- The on/off button only works once both permissions are granted. Its text shows what tapping it will do.

```kotlin
        status.text = when {
            !usage || !overlay -> "Grant both permissions below to start."
            enabled -> "✅ Running. Open TikTok or Instagram to see it."
            else -> "Timer is off."
        }
    }
```
- The status line: one of three messages, depending on the state.

### Permission helpers
```kotlin
    companion object {
        fun allGranted(ctx: Context) = hasUsageAccess(ctx) && Settings.canDrawOverlays(ctx)
```
- `companion object` holds helpers that other files can use too (`BootReceiver` uses these).
- `allGranted`: true only if **both** permissions are on.

```kotlin
        fun hasUsageAccess(ctx: Context): Boolean {
            val ops = ctx.getSystemService(APP_OPS_SERVICE) as AppOpsManager
```
- There's no simple "is usage access on?" function in Android, so the code asks the **AppOps manager**, the part of Android that tracks special permissions like this one.

```kotlin
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
```
- Asks: "is *this* app (`myUid` + `packageName`) allowed to read usage stats?"
- Android 10+ (API 29) and older versions use differently named functions for the same question.
- Despite its name, `unsafe…` isn't dangerous. It only means Android doesn't double-check that the ID and app name belong together, and here both are this app's own.
- The answer is "yes" only if the mode is `MODE_ALLOWED`.

## 14. `BootReceiver.kt`: restarting after a reboot

```kotlin
/** Restarts the timer after the phone reboots or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val enabled = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("enabled", true)
        if (enabled && MainActivity.allGranted(context)) TimerService.start(context)
    }
}
```
- `BroadcastReceiver` is something that listens for system announcements. The manifest (section 12) says which ones: "phone finished starting" and "this app was updated".
- When one arrives, `onReceive` runs. It reads the on/off switch, and if the timer is on and both permissions are granted, it starts the engine.
- Without this file, the timer would stay off after a reboot until you opened the app.

## 15. `TimerService.kt`: the engine

This file does the real work. It's split into the same parts as the file:
**settings → memory → start/stop → reading the diary → the day → the floating timer → the notification.**

### 15.1 Settings you can change
```kotlin
class TimerService : Service() {

    companion object {
        /** Apps that are counted. Time in all of them is added into one daily total. */
        val TRACKED_PACKAGES = setOf(
            "com.zhiliaoapp.musically",   // TikTok
            "com.ss.android.ugc.trill",   // TikTok (some regions)
            "com.instagram.android",      // Instagram
        )
```
- `: Service()` means "this runs in the background, without its own screen".
- `TRACKED_PACKAGES`: the apps that count. TikTok has two IDs because it is published under a different ID in some countries.

```kotlin
        /** Timer turns orange after this many minutes today, red after the second. */
        const val WARN_MINUTES = 30
        const val ALARM_MINUTES = 60
```
- The colour thresholds: orange from 30 minutes, red from 60.

```kotlin
        private const val CHANNEL_ID = "timer"
        private const val NOTIFICATION_ID = 1
        private const val TICK_MS = 1000L
        private const val PREFS = "overlay"
        private const val HOUR_MS = 3_600_000L
```
- `CHANNEL_ID`: an internal name for the notification category (section 15.8).
- `NOTIFICATION_ID`: a number identifying the app's one notification.
- `TICK_MS = 1000`: check every 1000 ms, which is every second.
- `PREFS = "overlay"`: the name of the private file where the timer's position is saved.
- `HOUR_MS`: one hour in milliseconds (60 × 60 × 1000). Used in the midnight check.

```kotlin
        fun start(context: Context) {
            context.startForegroundService(Intent(context, TimerService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TimerService::class.java))
        }
    }
```
- Two shortcuts the setup screen and the boot receiver use to start and stop the engine.

### 15.2 The engine's memory
```kotlin
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var usageStats: UsageStatsManager
    private lateinit var windowManager: WindowManager
```
- `handler`: used to say "run this again in one second".
- `usageStats`: the door to Android's usage diary.
- `windowManager`: the part of Android that places windows on screen, used to show the floating timer.

```kotlin
    private var overlay: TextView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
```
- The floating timer itself, and its position and size settings. `null` means it hasn't been created yet.

```kotlin
    // Time-tracking state for the current day.
    private var dayStart = 0L
    private var lastEventTime = 0L        // newest usage event already processed
    private var handledAtLast = 0         // how many events stamped exactly lastEventTime were handled
    private var accumulatedMs = 0L        // finished sessions in tracked apps today
    private var foregroundPkg: String? = null
    private var foregroundSince = 0L
    private var foregroundActivity: String? = null   // class of the activity currently resumed
    private var ticking = false
```
This is the bookkeeper's notebook:
- `dayStart`: the moment today began (midnight), as a timestamp. `0` means "not set yet".
- `lastEventTime`: the time of the newest diary line already read, so the next read can continue from there.
- `handledAtLast`: how many lines with *exactly* that time were already read. Explained in 15.4.
- `accumulatedMs`: today's total from **finished** stretches in tracked apps, in milliseconds.
- `foregroundPkg`: which app is in front right now (`null` = unknown or none).
- `foregroundSince`: since when that app has been in front.
- `foregroundActivity`: which **screen** of that app is in front. Used to ignore late "stopped" lines (section 8).
- `ticking`: whether the once-a-second loop is running.

### 15.3 Starting, stopping and the heartbeat
```kotlin
    private val tick = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, TICK_MS)
        }
    }
```
- The **heartbeat**: do one `update()`, then schedule itself again in 1 second, forever, until stopped.

```kotlin
    // Stop polling while the screen is off to save battery.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> stopTicking()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> startTicking()
            }
        }
    }
```
- Listens for "screen turned off" (pause the heartbeat) and "screen turned on" / "phone unlocked" (restart it).
- Nothing is lost while paused. On waking, the diary is read from where it left off.

```kotlin
    override fun onBind(intent: Intent?): IBinder? = null
```
- Required by Android for every service. `null` means "other parts can't connect to this service directly". It's only started and stopped.

```kotlin
    override fun onCreate() {
        super.onCreate()
        usageStats = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        goForeground()
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        startTicking()
    }
```
Runs once when the engine starts:
1. Gets the usage diary and the window manager from Android.
2. `goForeground()`: shows the notification and tells Android "I'm a foreground service, please keep me running" (section 15.8).
3. Starts listening for screen on/off/unlock.
4. Starts the heartbeat.

```kotlin
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
```
- `START_STICKY`: if Android has to kill the engine to free memory, **restart it** when it can.

```kotlin
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The screen size changes on rotation: keep the timer on screen.
        val view = overlay ?: return
        val params = overlayParams ?: return
        view.post {
            if (clampPosition(view, params)) runCatching { windowManager.updateViewLayout(view, params) }
        }
    }
```
- Runs when the screen changes shape, for example when you rotate the phone.
- If the timer exists, it checks (a moment later, once the new size is known) whether it's now off the edge, and moves it back if so.
- `?: return` means "if this is missing, stop here". `runCatching` means "if this fails, ignore it instead of crashing".

```kotlin
    override fun onDestroy() {
        stopTicking()
        unregisterReceiver(screenReceiver)
        overlay?.let { runCatching { windowManager.removeView(it) } }
        overlay = null
        super.onDestroy()
    }
```
- Runs when the engine is stopped, for example by the "Turn timer off" button. It stops the heartbeat, stops listening to screen on/off, and removes the floating timer from the screen.

```kotlin
    private fun startTicking() {
        if (ticking) return
        ticking = true
        handler.post(tick)
    }

    private fun stopTicking() {
        ticking = false
        handler.removeCallbacks(tick)
        hideOverlay()
    }
```
- `startTicking`: if the heartbeat isn't already running, start it now. The check stops two heartbeats from running at once.
- `stopTicking`: cancel the next scheduled heartbeat and hide the timer.

### 15.4 Reading the diary: `update` (runs every second)
```kotlin
    private fun update() {
        val now = System.currentTimeMillis()
        val today = startOfDay(now)
        if (today != dayStart) newDay(today)
```
- Gets the current time, and the moment today started.
- If that differs from the remembered `dayStart`, it's a new day, or the very first run. `newDay` (15.5) decides what to do.

```kotlin
        // The clock was set backwards: events already handled are now "in the future".
        if (now + 1000 < lastEventTime) replayToday(today)
```
- If someone set the phone's clock back, the last line read would now appear to be "in the future" and nothing new would be read for a while. In that case, start fresh and re-read today's diary.

```kotlin
        val events = usageStats.queryEvents(lastEventTime, now)
        val e = UsageEvents.Event()
        var skip = handledAtLast
```
- Asks Android for all diary lines from `lastEventTime` up to now.
- `e` is a reusable box that each line is loaded into, one at a time.
- `skip`: how many lines at exactly `lastEventTime` were already handled last time.

Why start **at** `lastEventTime` rather than just after it? Several lines can share the same millisecond, and one of them might be written to the diary slightly late. Starting just after would skip it forever. So the read starts at that same millisecond, and the lines already handled are skipped.

```kotlin
        while (events.getNextEvent(e)) {
            val t = e.timeStamp
            if (t < lastEventTime) continue
            if (t == lastEventTime && skip > 0) { skip--; continue }
            handleEvent(e)
```
- Goes through the lines one by one. `t` is the line's time.
- Older than already read? Skip it (`continue` = go to the next line).
- Same millisecond as the last one read, and still some to skip? Skip it and count down.
- Otherwise it's new, so `handleEvent` processes it (15.5).

```kotlin
            if (t > lastEventTime) {
                lastEventTime = t
                handledAtLast = 1
            } else {
                handledAtLast++
            }
        }
```
- Records the progress. If this line is newer, it becomes the new bookmark with 1 line handled at that time. If it shares the bookmark's time, the count goes up by one.

```kotlin
        val pkg = foregroundPkg
        if (pkg != null && pkg in TRACKED_PACKAGES) {
            val total = accumulatedMs + (now - maxOf(foregroundSince, dayStart)).coerceAtLeast(0)
            showOverlay(total)
        } else {
            hideOverlay()
        }
    }
```
- After reading: is a **tracked** app in front?
  - **Yes:** total = finished time today + time in the current stretch, then show the timer with it.
    - `maxOf(foregroundSince, dayStart)` means that if the stretch began before midnight, only time from midnight counts.
    - `coerceAtLeast(0)` means the result is never negative, just in case.
  - **No:** hide the timer.

### 15.5 Understanding each diary line, and the day
```kotlin
    private fun handleEvent(e: UsageEvents.Event) {
        val t = e.timeStamp
        when (e.eventType) {
```
- Looks at the line's time and its type.

```kotlin
            UsageEvents.Event.ACTIVITY_RESUMED -> {
                if (e.packageName != foregroundPkg) {
                    endSession(t)
                    foregroundPkg = e.packageName
                    foregroundSince = t
                }
                foregroundActivity = e.className
            }
```
- **A screen came to the front.**
  - If it belongs to a *different* app than the one in front: close the old stretch (adding its time if it was tracked), then start a new stretch for this app at this moment.
  - Either way, remember which screen is now in front.

```kotlin
            UsageEvents.Event.ACTIVITY_PAUSED, 23 /* ACTIVITY_STOPPED */ -> {
                if (e.packageName == foregroundPkg && e.className == foregroundActivity) endSession(t)
            }
```
- **A screen is leaving or fully hidden.**
  - Only end the stretch if it's the **same app and the same screen** that's in front. This is the rule from section 8 that stops in-app navigation (feed → comments) from stopping the timer.
  - `23` is the "stopped" event type, written as a number because the name only exists in newer Android versions. The number works on all of them.

```kotlin
            16 /* SCREEN_NON_INTERACTIVE */, 18 /* KEYGUARD_SHOWN */, 26 /* DEVICE_SHUTDOWN */ ->
                endSession(t)
        }
    }
```
- **Screen went off**, **lock screen appeared**, or **phone shutting down**: always end the stretch. These are also written as numbers for the same reason.

```kotlin
    private fun endSession(t: Long) {
        val pkg = foregroundPkg ?: return
        if (pkg in TRACKED_PACKAGES) {
            accumulatedMs += (t - maxOf(foregroundSince, dayStart)).coerceAtLeast(0)
        }
        foregroundPkg = null
        foregroundActivity = null
    }
```
- **Close the current stretch at time `t`.**
  - If nothing is in front, there's nothing to do.
  - If the app in front is tracked, add the stretch's length (counting only from midnight) to today's total.
  - Then forget the app and the screen: nothing is "in front" until the next "came to front" line.

```kotlin
    private fun newDay(today: Long) {
        val step = today - dayStart
        if (dayStart != 0L && step in 23 * HOUR_MS..25 * HOUR_MS) {
            dayStart = today
            accumulatedMs = 0
        } else {
            replayToday(today)
        }
    }
```
- Runs when the day's start has changed.
  - **A normal midnight:** the start moved forward by about 24 hours. The window is 23–25 hours, because days with a daylight-saving change are 23 or 25 hours long. The total goes back to zero, but if you're still in TikTok, that stretch carries on and counts from 00:00.
  - **Anything else** (the very first run, a time-zone change, the date changed by hand): rebuild everything with `replayToday`.

```kotlin
    private fun replayToday(today: Long) {
        dayStart = today
        accumulatedMs = 0
        foregroundPkg = null
        foregroundActivity = null
        lastEventTime = today - 1
        handledAtLast = 0
    }
```
- **Start from a clean notebook.** Today's start is midnight, the total is zero, nothing is in front, and the bookmark moves to just before midnight. The next `update()` then reads **all of today's diary** and rebuilds the total from scratch. This is how the app knows about time spent before it was installed or restarted.

```kotlin
    private fun startOfDay(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
```
- Takes the current time and sets hours, minutes, seconds and milliseconds to zero. The result is **today's midnight in your time zone**.

### 15.6 Showing and hiding the floating timer
```kotlin
    private fun showOverlay(totalMs: Long) {
        val view = overlay ?: createOverlay() ?: return
```
- Uses the existing timer, or creates it if it doesn't exist yet. If it can't be created (no permission), it gives up quietly.

```kotlin
        val minutes = totalMs / 60_000
        view.text = "⏱ ${format(totalMs)} today"
```
- Converts the total to whole minutes (60,000 ms = 1 minute) for the colour check, and sets the text, for example `⏱ 12:34 today`.

```kotlin
        // The background is transparent, so the warning colour is the text colour.
        val color = when {
            minutes >= ALARM_MINUTES -> Color.rgb(255, 82, 82)
            minutes >= WARN_MINUTES -> Color.rgb(255, 152, 0)
            else -> Color.WHITE
        }
        view.setTextColor(color)
        view.visibility = View.VISIBLE
    }
```
- Picks the **text** colour. The timer has no background, so the colour of the numbers is the warning. `rgb(red, green, blue)` mixes a colour from three amounts, each 0–255:
  - 60+ min: **red** (255, 82, 82), a bright red that's easy to read on dark videos.
  - 30+ min: **orange** (255, 152, 0).
  - otherwise: **white**.
- Then it makes the timer visible.

```kotlin
    private fun hideOverlay() {
        overlay?.visibility = View.GONE
    }
```
- Hides the timer. It isn't deleted, just made invisible, so it can reappear instantly.

```kotlin
    private fun format(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }
```
- Turns milliseconds into readable time:
  - total seconds → hours (÷3600) → minutes (what's left ÷60) → seconds (what's left). `%` means "remainder after dividing".
  - Under an hour it shows `12:05`; an hour or more shows `1:02:05`. `%02d` pads with a leading zero (`5` → `05`).

### 15.7 Creating the timer, dragging it, and keeping it on screen
```kotlin
    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlay(): TextView? {
        if (!android.provider.Settings.canDrawOverlays(this)) return null
```
- The `@SuppressLint` line silences a build warning about touch handling and screen readers. The timer is only dragged, never "clicked".
- If drawing over other apps isn't allowed, don't try.

```kotlin
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val dp = resources.displayMetrics.density
```
- Opens the private file where the position is saved, and works out the size of a dp.

```kotlin
        val view = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
            // No background at all: only the text floats over the app. A dark glow around
            // the letters keeps them readable on light videos and photos too.
            setBackgroundColor(Color.TRANSPARENT)
            setShadowLayer(4 * dp, 0f, 0f, Color.BLACK)
        }
```
- Builds the timer:
  - bold text, size 16, starting white (`showOverlay` changes the colour as time goes up);
  - **monospace** font, where every digit is the same width, so the timer doesn't jiggle as numbers change;
  - some empty space around the text. It's invisible, but it makes the timer easier to grab and drag;
  - `Color.TRANSPARENT`: **no background**, so you see the video or photo right through and around the numbers;
  - `setShadowLayer(...)`: a soft **black glow** around each letter, 4 dp wide and centred (the two `0f` mean "not shifted left/right or up/down"). Without it, white numbers would vanish on a white photo; with it, they're readable on any background.

```kotlin
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", (16 * dp).toInt())
            y = prefs.getInt("y", (80 * dp).toInt())
        }
```
- Describes the floating window:
  - `WRAP_CONTENT` ×2: only as wide and tall as the timer text (plus its padding). The rest of the screen still reacts to your taps normally.
  - `TYPE_APPLICATION_OVERLAY`: "draw on top of other apps".
  - `FLAG_NOT_FOCUSABLE`: the timer never takes the keyboard or the back button. They keep going to TikTok/Instagram.
  - `FLAG_LAYOUT_IN_SCREEN`: positions are measured from the top-left of the whole screen.
  - `TRANSLUCENT`: lets the window be see-through, so the transparent background really shows the app underneath.
  - `gravity = TOP or START`: x and y are measured from the top-left corner.
  - `x`, `y`: the saved position, or 16 dp from the left and 80 dp from the top the first time.

```kotlin
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        view.setOnTouchListener { v, ev ->
            when (ev.action) {
```
- Variables to remember where your finger first touched and where the timer was at that moment. Then it starts listening to touches on the timer.

```kotlin
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; startX = params.x; startY = params.y
                    true
                }
```
- **Finger touches down:** remember the finger's and the timer's starting positions. `true` means "I've handled this touch".

```kotlin
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (ev.rawX - downX).toInt()
                    params.y = startY + (ev.rawY - downY).toInt()
                    clampPosition(v, params)
                    windowManager.updateViewLayout(v, params)
                    true
                }
```
- **Finger moves:** move the timer by the same distance the finger has moved since touching down. Keep it inside the screen (`clampPosition`), then redraw it at the new place.

```kotlin
                MotionEvent.ACTION_UP -> {
                    if (abs(ev.rawX - downX) > 5 || abs(ev.rawY - downY) > 5) {
                        prefs.edit().putInt("x", params.x).putInt("y", params.y).apply()
                    }
                    true
                }
                else -> false
            }
        }
```
- **Finger lifts:** if it actually moved (more than 5 pixels, so not just a tap), **save the new position** so it's remembered next time.
- Any other kind of touch is ignored (`false`).

```kotlin
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.width > 0 && clampPosition(v, params)) {
                v.post { runCatching { windowManager.updateViewLayout(v, params) } }
            }
        }
```
- Runs whenever the timer's size is known or changes. For example, it gets wider when `9:59` becomes `1:00:00`. If that leaves part of it off the screen, it moves it back in.

```kotlin
        return runCatching {
            windowManager.addView(view, params)
            overlay = view
            overlayParams = params
            view
        }.getOrNull()
    }
```
- **Puts the timer on screen** and remembers it. If Android refuses (permission just removed, for example), it returns nothing instead of crashing.

```kotlin
    private fun screenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            windowManager.currentWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            resources.displayMetrics.let { it.widthPixels to it.heightPixels }
        }
```
- Returns the screen's width and height in pixels. Android 11+ (API 30) has a newer, more accurate way to ask, and older versions use the older way.

```kotlin
    private fun clampPosition(view: View, params: WindowManager.LayoutParams): Boolean {
        val (w, h) = screenSize()
        val x = params.x.coerceIn(0, (w - view.width).coerceAtLeast(0))
        val y = params.y.coerceIn(0, (h - view.height).coerceAtLeast(0))
        if (x == params.x && y == params.y) return false
        params.x = x
        params.y = y
        return true
    }
```
- **Keeps the timer fully on screen.**
  - `coerceIn(min, max)` means "if it's below min use min, above max use max".
  - The furthest right/down the timer can go is the screen size minus the timer's own size.
  - Returns `true` if it had to move it, so the caller knows to redraw it.

### 15.8 The notification (required to keep running)
```kotlin
    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Scroll timer", NotificationManager.IMPORTANCE_MIN)
        )
```
- Creates a **notification category** called "Scroll timer" with the **lowest importance**: no sound, no vibration, no pop-up, tucked at the bottom of the list. You can see or change it in Android's notification settings for the app.

```kotlin
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
```
- What happens when you tap the notification: open the setup screen.
- `FLAG_IMMUTABLE`: other apps can't change what tapping it does. Newer Android versions require this.

```kotlin
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("Scroll timer is watching")
            .setContentText("Shows your time on TikTok & Instagram")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
```
- Builds the notification: icon, title, text, what tapping does, and `setOngoing(true)`, so it stays for as long as the engine runs.

```kotlin
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
```
- **Shows the notification and becomes a foreground service**, which tells Android "keep me running". Android 14+ (API 34) also needs the reason type (`SPECIAL_USE`, matching the manifest); older versions don't.

---

# Part 4: For developers

## 16. Building, installing and releasing

**You need:** the Android SDK (usually at `%LOCALAPPDATA%\Android\Sdk`) and Java 17 or newer. The one bundled with Android Studio works.

`local.properties` (which holds the SDK location) isn't saved in Git. On a new computer, open the project once in Android Studio, or create that file by hand.

**Build** (Windows PowerShell):
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
# result: app\build\outputs\apk\debug\app-debug.apk
```

**Install with a USB cable** (USB debugging on):
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**Publish a new version on GitHub:**
1. Raise `versionCode` (by 1) and `versionName` in `app/build.gradle.kts`.
2. Build (above).
3. Save and upload the code:
   ```powershell
   git add -A
   git commit -m "Describe the change"
   git push
   ```
4. Create the release with the APK attached:
   ```powershell
   gh release create v1.2 "app\build\outputs\apk\debug\app-debug.apk#scroll-timer-v1.2.apk" --title "v1.2" --notes "What changed"
   ```

**Toolchain:**
- Gradle 9.4.1
- Android Gradle Plugin 9.2.1, with its built-in Kotlin support
- compileSdk 36.1, minSdk 26, targetSdk 36
- No libraries

## 17. Changing which apps are tracked, or the colours

All of these are at the top of `TimerService.kt` (section 15.1):

- **Track another app:** add its package name to `TRACKED_PACKAGES`. To find a package name, open the app's Play Store page in a browser; it's the part after `id=` in the address. Also add it to the `<queries>` list in `AndroidManifest.xml` for consistency.
- **Change the colour thresholds:** edit `WARN_MINUTES` (orange) and `ALARM_MINUTES` (red).
- **Change the colours:** edit the three text colours (`Color.rgb(...)` and `Color.WHITE`) in `showOverlay` (section 15.6).
- **Bring back a solid background:** in `createOverlay` (section 15.7), replace `Color.TRANSPARENT` with a colour, for example `Color.argb(160, 0, 0, 0)` for a half-see-through black. The first number (0–255) sets how solid it is.

Then rebuild and reinstall.

## 18. Ideas not done yet

- A separate total for each app, instead of one combined number.
- Choosing tracked apps and thresholds on the setup screen instead of in code.
- A vibration or "you've hit 30 minutes" message at each threshold.
- A small history or chart of previous days.
- A "reset timer position" button.
- Automatic tests for the time-counting logic.
- Stopping the engine automatically if a permission is taken away.
