# VoiceControl — Offline Voice-Controlled Android Navigation System

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](#tech-stack)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](#app-screens)
[![Offline](https://img.shields.io/badge/Processing-100%25%20Offline-0EA5E9)](#privacy--offline-first-design)

**VoiceControl** is a privacy-first, **100% offline** Android application that lets you operate your smartphone completely hands-free using your voice—without cloud AI models, online speech APIs, or even an internet permission.

Just say the wake word **`"Roni"`**, wait for the short beep (or speak in one breath), and tell your phone what to do: go home, go back, scroll, swipe, open any app, click any visible word on the screen (with voice-guided duplicate selection), adjust volume/brightness, or lock your device.

---

## Key Features

- **100% On-Device & Offline:** Powered by open-source **Sherpa-ONNX v2.0.4**, **OpenAI Whisper `base.en` INT8**, **Silero VAD**, and bundled **ML Kit offline OCR**. Zero internet permission required.
- **Works on Low / Normal Voice:** Custom **Soft-Voice Automatic Gain Control (AGC)** with an 85 Hz high-pass filter, adaptive noise-floor tracking, `tanh` soft-limiting, and per-segment normalization—no shouting required.
- **Wake Word Activation (`"Roni"`):** Ignores background TV and everyday conversation until you say **`"Roni"`** (customizable in Settings). Supports both two-step (`"Roni"` → beep → `"Open YouTube"`) and one-breath (`"Roni open YouTube"`).
- **Text-Based Screen Interaction + Offline OCR Fallback:** Searches the Android Accessibility tree first, then content descriptions, and automatically falls back to bundled offline ML Kit OCR (Android 11+) for text drawn inside images or custom UIs.
- **Duplicate Match Selection & Visual Highlighting:** When the same text appears multiple times (e.g., 3 chats named *Roni*), matches are ordered top-to-bottom and left-to-right with an on-screen highlight box. Navigate with `"Next"`, `"Previous"`, `"Click"`, and `"Cancel"`, with live screen re-checking before every tap.
- **Safety Safeguards:** Self-echo TTS microphone muting, verbal confirmation before destructive actions (such as locking the phone or tapping *Delete* / *Uninstall*), and an **Emergency Stop** button in both the app and ongoing notification.
- **Custom Voice Aliases:** Add your own spoken shortcuts stored locally in **Room (SQLite)**.

---

## Video Tutorial

📺 **Watch the complete setup and usage guide:** [How to Use VoiceControl - YouTube Tutorial](https://youtu.be/kW918l8MGQA)

---

## Live Real-Device Proof (Tested on Android)

Real offline test logs captured on an Android smartphone showing **`"Roni"`** wake-word detection, navigation, gestures, and live screen-text clicking across real apps (YouTube, Microsoft Teams, courses, and notebooks)—**100% offline with low/normal voice**:

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/06-proof-log-navigation-apps.jpg" width="260" alt="Live Command Log: Navigation, Gestures, YouTube, Notebook" /><br />
      <sub><b>Live Proof 1:</b> Scroll down, click YouTube, swipe left/right, go home, click Plc Notebook, go back</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/07-proof-log-screen-clicks.jpg" width="260" alt="Live Command Log: Teams, Big Data Analytics, General" /><br />
      <sub><b>Live Proof 2:</b> Click Teams, click Big Data Analytics (PECCS603G), click General, go back</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/02-control-active.jpg" width="260" alt="Active Dashboard with Live Mic Meter and Last Command" /><br />
      <sub><b>Active Control Dashboard:</b> Live mic meter, Roni wake-word mode &amp; executed <code>SCROLL_DOWN</code></sub>
    </td>
  </tr>
</table>

### Highlights from the Real-Device Test Log
- `"Hello Ronnie, scroll down."` → **`SCROLL_DOWN -> Scrolled down`**
- `"Hello Ronnie, click on YouTube."` → **`CLICK -> Activated YouTube`**
- `"Hello Ronnie, swipe left."` / `"Swipe Right"` → **`SWIPE_LEFT` / `SWIPE_RIGHT`**
- `"Hello Ronnie, Go Home."` → **`HOME -> Returned to Home screen`**
- `"Hello Ronnie, click on notebook."` → **`CLICK -> Activated Plc Notebook`**
- `"Hello Rani, click on Big Data Analytics."` → **`CLICK -> Activated Big Data Analytics (PECCS603G)`** *(phonetic wake-word tolerance + partial text match)*
- `"Hello Ronnie, click on Teams."` → **`CLICK -> Activated Teams`**
- `"Hello Ronnie, click on General."` → **`CLICK -> Activated General`**
- `"Hello Ronnie, go back."` → **`BACK -> Navigated back`**

---

## App Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/01-setup-permissions.jpg" width="210" alt="Initial Setup & Permissions Checklist" /><br />
      <sub><b>1. Setup &amp; Permissions</b><br />One-tap Mic, Accessibility &amp; Notification setup</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/03-settings-wakeword-agc.jpg" width="210" alt="Wake Word & Low-Voice AGC Settings" /><br />
      <sub><b>2. Wake Word &amp; Low-Voice AGC</b><br />Custom wake word, 6.0x mic boost &amp; 18% VAD</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/04-commands-aliases.jpg" width="210" alt="Custom Voice Aliases & Commands" /><br />
      <sub><b>3. Custom Voice Aliases</b><br />Map any spoken phrase to an Android action</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/05-commands-reference.jpg" width="210" alt="Built-in Commands Reference" /><br />
      <sub><b>4. Built-in Command Reference</b><br />Duplicate selection, volume, brightness &amp; safety</sub>
    </td>
  </tr>
</table>

---

## How It Works

```mermaid
flowchart LR
    A["Sleeping\n(Ignores background talk)"] -->|"Say 'Roni'"| B["Short Beep\nRONI AWAKE (8 sec)"]
    B -->|"Speak task:\n'Open YouTube'"| C["Whisper base.en\n+ Local Command Engine"]
    A -->|"One breath:\n'Roni open YouTube'"| C
    C --> D["AccessibilityService\n+ Offline OCR Fallback"]
    D -->|"Single match / Action"| E["Action Executed\n& Return to Sleep"]
    D -->|"Multiple matches"| F["Duplicate Selection Overlay\nSay 'Next', 'Previous', or 'Click'"]
    F -->|"Re-check live screen\n& tap"| E
```

---

## Installation

> 📺 **New to VoiceControl?** Watch the [YouTube Tutorial](https://youtu.be/kW918l8MGQA) for a complete walkthrough!

### Option 1: Install Pre-Built APK (Recommended)
1. Download **`VoiceControl.apk`** from [MediaFire](https://www.mediafire.com/file/hjmjz0ih8hkv55q/VoiceControl.apk/file) onto your Android phone (Android 8.0 / API 26+, Android 11+ recommended for OCR fallback).
2. Tap **`VoiceControl.apk`** in your phone's **Files** app.
3. If prompted *"Your phone is not allowed to install unknown apps"*, tap **Settings** → enable **Allow from this source** → go back and tap **Install**.

*(Or install via USB with ADB:)*
```bash
adb install -r VoiceControl.apk
```

### Option 2: Build from Source
Requirements: **JDK 17 or 21**, **Android SDK (compileSdk 35)**, **Gradle 8.14+** (or Android Studio).

```bash
git clone https://github.com/Rounik2-o/Offline-Voice_controled_Android.git
cd Offline-Voice_controled_Android
./download_models.sh
gradle testDebugUnitTest assembleDebug
```

The generated APK will be located at `app/build/outputs/apk/debug/app-debug.apk`.

---

## First-Time Phone Setup (1 Minute)

Open **VoiceControl** and complete the **Permissions & Offline Readiness** checklist on the **Control** tab:

| Step | Permission | Purpose | How to Enable |
| :--- | :--- | :--- | :--- |
| **1** | **Microphone Access** (`RECORD_AUDIO`) | Captures voice locally for offline recognition | Tap **Grant** → choose **While using the app** |
| **2** | **Accessibility Service** | Performs Home/Back, swipes/scrolling, and taps matching screen text | Tap **Enable** → **Installed apps** → **VoiceControl Navigation Service** → turn **ON** → **Allow** |
| **3** | **Notifications** (`POST_NOTIFICATIONS`) | Shows ongoing listening indicator + **Pause** / **Stop Listening** controls | Tap **Grant** → **Allow** |
| **4** | **Modify System Settings** *(Optional)* | Allows voice brightness adjustments | Tap **Configure** → turn **Allow modify system settings** ON |

> **Android 13 / 14 / 15 Note ("Restricted Setting"):**
> For sideloaded APKs, Android may grey out **VoiceControl Navigation Service** inside Accessibility Settings:
> 1. Open **Settings → Apps → See all apps → VoiceControl**.
> 2. Tap the **3-dot menu (`⋮`)** in the top-right corner → **Allow restricted settings** (verify with PIN/fingerprint).
> 3. Return to **Settings → Accessibility → VoiceControl Navigation Service** and turn it **ON**.

---

## How to Use VoiceControl

1. Open the **Control** tab and tap **Start Listening**.
2. Wait ~1–2 seconds for Whisper `base.en` to load. The card will show **`Sleeping — Say "Roni"`** with a live **Mic level** bar.
3. Leave the app—VoiceControl continues listening in the background while you use any other app.
4. Give commands either way:
   - **Two-Step (Recommended):** Say **`"Roni"`** → hear a short beep (**RONI AWAKE** for 8 seconds) → say **`"Open YouTube"`** or **`"Scroll down"`**.
   - **One-Breath (Fastest):** Say **`"Roni go home"`**, **`"Roni scroll down"`**, or **`"Roni click on Settings"`**.

---

## Voice Command Reference

Say **`"Roni"`** first (or combine `"Roni <command>"`):

### Navigation
| Action | Example Commands |
| :--- | :--- |
| Home screen | `"Go home"`, `"Return home"`, `"Home"` |
| Back | `"Go back"`, `"Move back"`, `"Press back"`, `"Back"` |
| Recent Apps | `"Show recent apps"`, `"Recent apps"`, `"Switch apps"` |

### Screen Gestures
| Action | Example Commands |
| :--- | :--- |
| Scroll down | `"Scroll down"`, `"Swipe down"`, `"Roll down"`, `"Down"` |
| Scroll up | `"Scroll up"`, `"Swipe up"`, `"Roll up"`, `"Up"` |
| Swipe left | `"Swipe left"`, `"Go left"`, `"Left"` |
| Swipe right | `"Swipe right"`, `"Go right"`, `"Right"` |

### Opening Apps & Clicking Screen Text
| Action | Example Commands | Behaviour |
| :--- | :--- | :--- |
| Open app / item | `"Open YouTube"`, `"Launch WhatsApp"`, `"Open Settings"` | Searches visible screen text first; launches installed app by name if not currently visible |
| Click / tap text | `"Click on Roni"`, `"Tap Settings"`, `"Press Send"`, `"Select Next"` | Finds matching text via Accessibility tree or offline OCR fallback and activates it |

### Duplicate Match Selection
When the requested word appears multiple times on screen:
1. Say **`"Roni"`** → **`"Click on Roni"`** — VoiceControl highlights **Match 1 of N** (ordered top-to-bottom, left-to-right).
2. While in selection mode, no need to repeat `"Roni"`:
   - **`"Next"`** — highlight next match
   - **`"Previous"`** — highlight previous match
   - **`"Click"`** / **`"Tap"`** — re-verify screen and activate selected match
   - **`"Cancel"`** — exit selection without tapping

### Phone & System Controls
| Action | Example Commands |
| :--- | :--- |
| Volume | `"Increase volume"` / `"Volume up"`, `"Decrease volume"` / `"Volume down"`, `"Mute"` / `"Unmute"` |
| System panels | `"Open notifications"`, `"Open quick settings"` |
| Brightness *(requires Write Settings)* | `"Increase brightness"`, `"Decrease brightness"`, `"Set brightness 50"` |
| Lock phone *(asks confirmation)* | `"Lock phone"` → then say **`"Confirm"`** or **`"Cancel"`** |

### Emergency Stop (Works Anytime)
- **By voice (even while sleeping):** Say **`"Stop listening"`** or **`"Pause listening"`**.
- **From any app:** Pull down notifications → tap **Pause** or **Stop Listening**.
- **In-app:** Tap the red **Stop** / **Emergency Stop** button.

---

## App Screens

1. **Control (Dashboard):** Start/Pause/Emergency Stop controls, live **Sleeping / Roni AWAKE** badge, live **Mic level** meter, last heard transcript, last executed action, **Test Command Input** simulator, and the one-tap **Permissions Checklist**.
2. **Commands:** Create and delete custom voice aliases (stored in Room), browse built-in commands, and inspect your recent command history log.
3. **Settings:**
   - **Wake Word (`"Roni"`):** Toggle wake word ON/OFF, customize wake word, set awake window (4–15s), and toggle wake beep chime.
   - **Low-Voice Mic Boost & VAD:** Adjust **Low-Voice Mic Boost (1.0x – 12.0x)**, **Silero VAD Sensitivity Threshold (10% – 80%)**, and **End-of-Command Pause (200–1000 ms)**, then tap **Apply Mic & VAD Sensitivity Now**.
   - **Safety, OCR & Gestures:** Toggle TTS feedback, destructive-action confirmation, app-launcher fallback, offline OCR fallback, duplicate highlight overlay, and swipe distance/duration.

---

## Tech Stack

| Component | Technology |
| :--- | :--- |
| Language & UI | Kotlin, Jetpack Compose (Material 3) |
| Offline Speech Recognition | [Sherpa-ONNX v2.0.4](https://github.com/k2-fsa/sherpa-onnx) + OpenAI Whisper `base.en` INT8 |
| Voice Activity Detection | [Silero VAD](https://github.com/snakers4/silero-vad) + custom Soft-Voice AGC (`SoftVoiceAudioProcessor`) |
| System Interaction & Overlay | Android `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`, `dispatchGesture`, `takeScreenshot`) |
| Offline OCR Fallback | Google ML Kit Text Recognition (bundled Latin model) |
| Local Persistence | Room (SQLite) + SharedPreferences |
| Background Execution | `FOREGROUND_SERVICE_TYPE_MICROPHONE` |

---

## Project Structure

```text
VoiceControl-Android/
├── app/src/main/
│   ├── assets/
│   │   ├── vad/silero_vad.onnx
│   │   └── whisper-base-en/          # Bundled offline Whisper base.en INT8 model
│   ├── libs/sherpa-onnx-2.0.4.aar    # Open-source Sherpa-ONNX Android AAR
│   └── java/com/rounik/voicecontrol/
│       ├── accessibility/            # VoiceAccessibilityService, OfflineOcrEngine, MatchOrdering, HighlightOverlay
│       ├── command/                  # CommandEngine (wake word + parser), CommandCoordinator, CommandModels
│       ├── data/                     # Room DB (CommandAlias & CommandHistory), SettingsStore
│       ├── service/                  # VoiceControlForegroundService (microphone foreground service)
│       ├── speech/                   # SherpaSpeechEngine, SoftVoiceAudioProcessor, TtsFeedbackManager
│       ├── state/                    # VoiceControlRuntime reactive StateFlow
│       ├── system/                   # SystemControlManager (AudioManager, brightness, app launcher)
│       └── ui/                       # Jetpack Compose Material 3 screens & PermissionHelper
├── app/src/test/                     # JUnit tests (CommandEngine, MatchOrdering, SoftVoiceAudioProcessor)
├── docs/screenshots/                 # Real-device screenshots & live offline test proof
└── laptop-voice-tester/              # Python script to test Silero VAD + Whisper + 'Roni' on a laptop mic
```

---

## Privacy & Offline-First Design

- **Zero Internet Permission:** `AndroidManifest.xml` does not request `INTERNET`.
- **On-Device Audio Processing:** Speech recognition, VAD, and command parsing happen entirely in memory on your device—no audio recordings are uploaded or saved to disk.
- **Secure Window Compliance:** Android automatically blocks screenshot/OCR access on sensitive windows (`FLAG_SECURE`, such as banking apps and password fields).

---

## Troubleshooting

| Issue | Solution |
| :--- | :--- |
| **Hears commands, but doesn't go home / scroll / click** | Enable **VoiceControl Navigation Service** in **Accessibility Settings** (see Android 13–15 *Allow restricted settings* note above). |
| **Needs louder voice to trigger** | In **Settings**, increase **Low-Voice Mic Boost** to `8.0x–10.0x`, lower **VAD Sensitivity Threshold** to `12%–15%`, and tap **Apply Mic & VAD Sensitivity Now**. |
| **Background noise wakes `"Roni"` too often** | In **Settings**, raise **VAD Sensitivity Threshold** to `30%–40%`, lower **Low-Voice Mic Boost** to `3.0x–4.0x`, and tap **Apply Mic & VAD Sensitivity Now**. |
| **Listening stops when phone is idle** | Open Android **Settings → Apps → VoiceControl → Battery** and set to **Unrestricted**. |
| **Brightness command fails** | Grant **Modify System Settings** from the **Control** tab checklist. |
| **Text inside an image isn't clicked** | Enable **Offline OCR Fallback** in **Settings** (requires Android 11+). |
