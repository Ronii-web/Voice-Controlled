# VoiceControl — Complete User Guide & How-To Report

**Version:** 3.1.0 · **Platform:** Android 8.0+ (Android 11+ recommended for OCR) · **Mode:** 100% Offline

> 📺 **Watch the Video Tutorial:** [How to Use VoiceControl - YouTube](https://youtu.be/kW918l8MGQA)

---

## 1. What Is VoiceControl?

**VoiceControl** is an offline Android application that lets you operate your phone completely hands-free using your voice—without needing the internet or any cloud AI assistant.

You simply call the wake word **"Roni"**, wait for a short beep (or speak in one breath), and say what you want your phone to do: go home, go back, scroll down, swipe, open an app, click any word on your screen, adjust volume/brightness, or lock your phone.

### Why It Works Safely & Privately
- **100% Offline:** Uses on-device **Sherpa-ONNX + OpenAI Whisper (`base.en`) + Silero VAD + ML Kit OCR**. No audio ever leaves your phone and the app requires **no internet permission**.
- **Works on Low / Normal Voice:** Built-in **Soft-Voice Automatic Gain Control (AGC)** automatically boosts quiet speech so you never need to shout.
- **Wake-Word Protected (`"Roni"`):** Ignores background TV and everyday conversation until you say **"Roni"**.
- **Safe by Design:** Asks for verbal confirmation before sensitive actions (like locking the phone or tapping *Delete* / *Uninstall*), automatically mutes its own microphone while speaking feedback, and provides an **Emergency Stop** button in both the app and the notification bar.

---

## 2. How to Install the App

1. Copy **`VoiceControl.apk`** onto your Android phone (via USB cable, AirDrop/Quick Share, or file transfer).
2. Tap **`VoiceControl.apk`** in your phone's **Files** app.
3. If Android asks *"For your security, your phone is not allowed to install unknown apps"*, tap **Settings** → turn ON **Allow from this source** → go back and tap **Install**.
4. Open **VoiceControl** from your app drawer.

> **Using USB from a computer (optional):**
> ```bash
> adb install -r VoiceControl.apk
> ```

---

## 3. First-Time Setup (Takes 1 Minute)

When you open **VoiceControl**, look at the **Permissions & Offline Readiness** checklist on the **Control** tab. Green checkmarks mean ready; tap the button next to any orange warning item:

| Step | Permission | Why It Is Needed | How to Enable |
| :--- | :--- | :--- | :--- |
| **1** | **Microphone Access** | Listens locally for `"Roni"` and your voice commands | Tap **Grant** → choose **While using the app** |
| **2** | **Accessibility Service** | Lets VoiceControl press Home/Back, scroll/swipe, and tap text on any app screen | Tap **Enable** → open **Installed apps** (or **Downloaded apps**) → tap **VoiceControl Navigation Service** → turn **ON** → tap **Allow** |
| **3** | **Notification Permission** | Shows the active listening status + quick **Pause** and **Stop Listening** buttons | Tap **Grant** → tap **Allow** |
| **4** | **Modify System Settings** *(Optional)* | Needed only if you want to control screen brightness by voice | Tap **Configure** → turn **Allow modify system settings** ON |

> **Important Note for Android 13 / 14 / 15 Phones ("Restricted Setting"):**
> If Android greys out **VoiceControl Navigation Service** inside Accessibility Settings with a message *"Restricted setting"*:
> 1. Open Android **Settings** → **Apps** → **See all apps** → **VoiceControl**.
> 2. Tap the **3-dot menu (`⋮`)** in the top-right corner.
> 3. Tap **Allow restricted settings** and confirm with your PIN/fingerprint.
> 4. Return to **Settings → Accessibility → VoiceControl Navigation Service** and turn it **ON**.

---

## 4. How to Start & Use VoiceControl

### Starting VoiceControl
1. Open the **Control** tab in **VoiceControl**.
2. Tap the blue **Start Listening** button.
3. Wait ~1–2 seconds for the offline Whisper model to load.
4. You will see:
   - Status: **`Sleeping — Say "Roni"`**
   - A live **Mic level** bar moving as you talk.
   - An ongoing notification in your notification bar (**VoiceControl Active**).
5. You can now leave the app and use any other app (Home screen, WhatsApp, YouTube, Settings, Chrome, etc.)—VoiceControl stays active in the background.

### Two Ways to Give a Command

```mermaid
flowchart LR
    A["Sleeping (Ignores background talk)"] -->|"Say 'Roni'"| B["Short Beep · RONI AWAKE (8 sec)"]
    B -->|"Say task: 'Open YouTube'"| C["Command Executed"]
    A -->|"One breath: 'Roni open YouTube'"| C
    C -->|"Normal action"| A
    C -->|"Multiple matches found"| D["Duplicate Selection Mode\nSay 'Next', 'Previous', or 'Click'"]
    D -->|"Say 'Click' or 'Cancel'"| A
```

#### Method A — Two-Step (Recommended & Easiest)
1. Say **"Roni"** in a normal, relaxed voice.
2. You will hear a short **beep** and the status turns green (**`Roni AWAKE — Speak Command!`** for 8 seconds).
3. Say your command—for example: **`"Open YouTube"`**, **`"Scroll down"`**, or **`"Go home"`**.
4. The phone performs the action and returns to sleep until you say **"Roni"** again.

#### Method B — One-Breath (Fastest)
Speak the wake word and the command together:
- **`"Roni go home"`**
- **`"Roni scroll down"`**
- **`"Roni open YouTube"`**
- **`"Roni click on Settings"`**
- **`"Roni go back"`**

---

## 5. Complete Voice Command Reference

Say **"Roni"** first (or combine `"Roni <command>"`):

### Main Phone Navigation
| What You Want | What to Say |
| :--- | :--- |
| Go to Home screen | `"Go home"`, `"Return home"`, `"Home"` |
| Go back one screen | `"Go back"`, `"Move back"`, `"Press back"`, `"Back"` |
| Open Recent Apps switcher | `"Show recent apps"`, `"Recent apps"`, `"Switch apps"` |

### Scrolling & Swiping
| What You Want | What to Say |
| :--- | :--- |
| Scroll down the page/feed | `"Scroll down"`, `"Swipe down"`, `"Roll down"`, `"Down"` |
| Scroll up the page/feed | `"Scroll up"`, `"Swipe up"`, `"Roll up"`, `"Up"` |
| Swipe left (next page/photo) | `"Swipe left"`, `"Go left"`, `"Left"` |
| Swipe right (previous page/photo) | `"Swipe right"`, `"Go right"`, `"Right"` |

### Opening Apps & Clicking Any Visible Text
| What You Want | What to Say | How It Works |
| :--- | :--- | :--- |
| Open an app or item | `"Open YouTube"`, `"Launch WhatsApp"`, `"Open Settings"` | Searches visible screen text first; if the app isn't on screen, launches the installed app directly by name |
| Click/tap any button, contact, or link on screen | `"Click on Roni"`, `"Tap Settings"`, `"Press Send"`, `"Select Next"` | Finds matching text via Accessibility tree first, then falls back to offline OCR (Android 11+) if text is inside an image/custom view |

### Selecting Between Duplicate Matches
When the same word appears **more than once** on screen (for example, 3 chats named **Roni**):
1. Say **"Roni"** → **`"Click on Roni"`**.
2. VoiceControl draws a glowing blue box around **Match 1 of 3** (ordered top-to-bottom, left-to-right) and announces how many matches it found.
3. While selecting, you do **not** need to repeat `"Roni"`:
   - Say **`"Next"`** to move to the next match (`2/3`, `3/3`).
   - Say **`"Previous"`** to move back.
   - Say **`"Click"`** (or `"Tap"` / `"Select"`) to activate the highlighted item. *(The app re-checks the live screen right before tapping so it never clicks the wrong spot if the screen changed.)*
   - Say **`"Cancel"`** to exit selection without clicking.

### Phone & System Controls
| What You Want | What to Say |
| :--- | :--- |
| Turn volume up / down | `"Increase volume"` / `"Volume up"`, `"Decrease volume"` / `"Volume down"` |
| Mute / unmute | `"Mute"` / `"Unmute"` |
| Open Notifications shade | `"Open notifications"`, `"Notifications"` |
| Open Quick Settings panel | `"Open quick settings"`, `"Quick settings"` |
| Adjust brightness *(needs Write Settings)* | `"Increase brightness"`, `"Decrease brightness"`, `"Set brightness 50"` |
| Lock the phone *(asks confirmation)* | `"Lock phone"` → then say **`"Confirm"`** (or **`"Cancel"`**) |

### Stopping VoiceControl Anytime (Emergency Stop)
You can stop listening immediately in **3 ways**:
1. **By voice (works even while sleeping):** Say **`"Stop listening"`** or **`"Pause listening"`**.
2. **From the notification bar (from any app):** Pull down notifications → tap **Pause** or **Stop Listening**.
3. **Inside the app:** Tap the red **Stop** / **Emergency Stop** button at the top or on the Control card.

---

## 6. Understanding the 3 App Tabs

### Tab 1: Control (Dashboard)
- **Main Status Card:** Shows whether VoiceControl is **Sleeping**, **Roni AWAKE**, **Hearing Voice**, or **Transcribing**, plus a live **Mic level** bar and **Last heard** text.
- **Last Executed Command:** Shows the exact phrase heard, the parsed action/target, and whether it succeeded.
- **Test Command Input:** Lets you type any command (e.g., `go home`, `click on settings`) and press Send to test actions without using your microphone.
- **Permissions Checklist:** One-tap shortcuts to enable any missing permission.

### Tab 2: Commands
- **Add Custom Voice Alias:** Create your own personal voice shortcuts!
  - *Example 1:* Phrase `"next page"` → Action `SWIPE_LEFT`.
  - *Example 2:* Phrase `"play music"` → Action `OPEN`, Default Target `Spotify`.
- **Built-in Voice Commands:** Quick reference list of all supported actions.
- **Recent Command Log:** History of your last 25 voice commands with timestamps and outcomes.

### Tab 3: Settings
- **Wake Word Activation (`"Roni"`):**
  - Toggle wake word ON/OFF (turn OFF if you want direct commands without saying `"Roni"`).
  - Change `"roni"` to any custom wake word you prefer.
  - Adjust **Awake Listening Window** (4–15 seconds, default 8s) and **Wake Beep Chime** ON/OFF.
- **Voice Detection & Low-Voice Boost:**
  - **Low-Voice Mic Boost (Soft-Voice AGC):** Default `6.0x` (range `1.0x – 12.0x`). Increase to `8x–10x` if you speak very softly; decrease to `2x–4x` in loud outdoor areas.
  - **Silero VAD Sensitivity Threshold:** Default `18%`. Lower (`12%–15%`) picks up whisper-quiet speech; higher (`30%–45%`) ignores background noise.
  - **End-of-Command Pause:** Default `350 ms`. How long the app waits after you stop speaking before executing.
  - *(Remember to tap **Apply Mic & VAD Sensitivity Now** if the service is already running!)*
- **Safety & Screen Settings:**
  - Toggle **Spoken Voice Feedback (TTS)**, **Confirm Destructive Actions**, **App Launcher Fallback**, **Offline OCR Fallback**, **Duplicate Highlight Overlay**, and calibrate **Swipe Distance** & **Gesture Duration**.

---

## 7. Quick Troubleshooting

| Problem | Easy Fix |
| :--- | :--- |
| **App hears my voice, but doesn't go home / scroll / click** | Check **Control → Permissions Checklist** and make sure **Accessibility Service** has a green checkmark. |
| **I have to speak loudly for it to hear me** | Go to **Settings**, set **Low-Voice Mic Boost** to `8.0x–10.0x`, set **VAD Sensitivity Threshold** to `12%–15%`, and tap **Apply Mic & VAD Sensitivity Now**. |
| **Background noise wakes up `"Roni"` too often** | Go to **Settings**, raise **VAD Sensitivity Threshold** to `30%–40%` and lower **Low-Voice Mic Boost** to `3.0x–4.0x`, then tap **Apply Mic & VAD Sensitivity Now**. |
| **App stops listening after screen turns off or after a long time** | Open Android **Settings → Apps → VoiceControl → Battery** and select **Unrestricted** so the phone's battery saver does not kill the background microphone service. |
| **Brightness command says permission is needed** | On the **Control** tab, tap **Configure** next to **Modify System Settings (Optional)** and toggle it ON. |
| **Text inside an image or game isn't clicked** | Make sure **Offline OCR Fallback** is turned ON in **Settings** (requires Android 11+). Note: Android blocks screen reading on secure banking/password screens for your privacy. |
