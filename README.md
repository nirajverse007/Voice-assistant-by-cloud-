# 🎤 Sara Voice Assistant — Complete Android App

A fully functional, production-ready voice assistant for Android, built with Kotlin.

---

## 📋 Table of Contents
1. [Features](#features)
2. [Project Structure](#project-structure)
3. [Setup Guide](#setup-guide)
4. [API Keys](#api-keys)
5. [Voice Commands](#voice-commands)
6. [Architecture](#architecture)
7. [Troubleshooting](#troubleshooting)
8. [Build & Release APK](#build--release-apk)

---

## ✨ Features

| Feature | Description |
|---|---|
| 🎤 Wake Word | Always listens for "Hey Sara" |
| 📱 App Launcher | Open any installed app by voice |
| 📞 Calls | "Call Mom" — finds contact and dials |
| 💬 WhatsApp | Send WhatsApp messages by voice |
| 📨 SMS | Send text messages by voice |
| 🔍 Web Search | Google search by voice |
| ▶️ YouTube | Play or search YouTube |
| ⏰ Alarms & Timers | Set alarms and timers |
| 🌦 Weather | Real-time weather (OpenWeatherMap) |
| 🔦 Flashlight | Toggle torch on/off |
| 📶 WiFi | Toggle WiFi |
| 🔵 Bluetooth | Toggle Bluetooth |
| 🔊 Volume | Control device volume |
| ☀️ Brightness | Control screen brightness |
| 🔇 Do Not Disturb | Toggle DND mode |
| 🧮 Calculator | Solve math expressions |
| 🔋 Battery | Check battery level |
| 🌙 Dark Theme | Beautiful Material Design 3 UI |
| ♻️ Auto-restart | Restarts after being killed |
| 🚀 Boot Start | Auto-starts on device boot |

---

## 📁 Project Structure

```
sara-voice-assistant/
├── app/
│   ├── build.gradle                          # Dependencies & build config
│   ├── proguard-rules.pro                    # Release build rules
│   └── src/main/
│       ├── AndroidManifest.xml               # Permissions & components
│       ├── kotlin/com/sara/voiceassistant/
│       │   ├── SaraApplication.kt            # App class, notification channels
│       │   ├── commands/
│       │   │   ├── AppLauncher.kt            # Launch apps by name (fuzzy match)
│       │   │   ├── CommandProcessor.kt       # NLP command routing
│       │   │   ├── CommandResult.kt          # Data models
│       │   │   └── ContactsManager.kt        # Contact lookup
│       │   ├── service/
│       │   │   ├── BootReceiver.kt           # Start on boot
│       │   │   ├── SmsReceiver.kt            # Incoming SMS listener
│       │   │   └── VoiceAssistantService.kt  # Foreground service (core)
│       │   ├── speech/
│       │   │   ├── SpeechRecognitionManager.kt  # Command recognition
│       │   │   ├── TextToSpeechManager.kt       # TTS responses
│       │   │   └── WakeWordDetector.kt           # "Hey Sara" detection
│       │   ├── system/
│       │   │   ├── SystemController.kt        # WiFi, BT, torch, volume, etc.
│       │   │   └── WeatherService.kt          # OpenWeatherMap API
│       │   └── ui/
│       │       ├── CommandHistoryAdapter.kt  # RecyclerView adapter
│       │       ├── MainActivity.kt           # Main screen
│       │       ├── MainViewModel.kt          # UI state management
│       │       ├── PermissionManager.kt      # Runtime permissions
│       │       ├── SettingsActivity.kt       # Settings screen
│       │       └── WaveformView.kt           # Animated waveform
│       └── res/
│           ├── drawable/                     # Icons & graphics
│           ├── layout/                       # XML layouts
│           ├── menu/                         # Menu items
│           ├── mipmap-*/                     # App launcher icons
│           ├── values/                       # Colors, strings, themes
│           └── xml/                          # Preferences, backup rules
└── README.md
```

---

## 🛠 Setup Guide

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17
- Android SDK with API 26-34

### Step 1: Open Project
1. Launch Android Studio
2. Click **File → Open**
3. Navigate to the `sara-voice-assistant` folder
4. Click **OK** and wait for Gradle sync

### Step 2: Add API Key (Optional - for weather)
1. Get a free key from [openweathermap.org](https://openweathermap.org/api)
2. Open `app/build.gradle`
3. Replace `YOUR_OPENWEATHERMAP_API_KEY_HERE` with your actual key:
   ```groovy
   buildConfigField "String", "WEATHER_API_KEY", '"your_actual_key_here"'
   ```

### Step 3: Enable Developer Options on Your Phone
1. Go to Settings → About Phone
2. Tap **Build Number** 7 times
3. Go back → Developer Options → Enable **USB Debugging**

### Step 4: Run the App
1. Connect phone via USB
2. In Android Studio, select your device from the toolbar
3. Click ▶️ **Run** (or press Shift+F10)

### Step 5: Grant Permissions
When the app first launches, accept ALL permission requests:
- Microphone (required for voice recognition)
- Contacts (for calls and messages)
- Phone (for making calls)
- SMS (for sending messages)
- Notifications (for the service notification)

### Step 6: Battery Optimization
The app will prompt you to disable battery optimization. **Accept this** so Sara keeps running in the background even when the screen is off.

---

## 🔑 API Keys

### OpenWeatherMap (Weather Feature)
- **Required for:** "What's the weather?" commands
- **Cost:** Free tier (1000 calls/day)
- **Get key:** https://home.openweathermap.org/users/sign_up
- **Add to:** `app/build.gradle` → `WEATHER_API_KEY`

All other features work completely offline.

---

## 🗣 Voice Commands

Activate Sara by saying **"Hey Sara"**, then speak any command:

### 📱 Apps
```
"Open YouTube"
"Launch WhatsApp"
"Open Instagram"
"Start Chrome"
"Open Settings"
"Can you open Spotify for me?"
```

### 📞 Calls
```
"Call Mom"
"Call 9876543210"
"Dial John"
"Phone Priya"
```

### 💬 Messages
```
"Send WhatsApp to Rahul saying I'll be late"
"Send SMS to Mom saying coming home soon"
"Text John that the meeting is cancelled"
```

### 🔍 Search & Web
```
"Search for biryani recipe on Google"
"Google latest cricket score"
"Play Arijit Singh songs on YouTube"
"Search Delhi weather on YouTube"
"Open amazon.in"
"Go to wikipedia.org"
```

### ⏰ Time & Alarms
```
"What time is it?"
"What's today's date?"
"Set alarm for 7 AM"
"Set alarm for 6:30 AM"
"Set timer for 10 minutes"
"Set timer for 1 hour 30 minutes"
```

### 🌦 Weather
```
"What's the weather?"
"Weather in Mumbai"
"Temperature in Bangalore"
"How's the weather in Delhi?"
```

### 🔋 Device Info
```
"Battery percentage"
"How much charge is left?"
```

### 🧮 Math
```
"What is 25 times 4?"
"Calculate 100 divided by 7"
"What is 15 plus 27?"
"Compute 2 to the power 10"
```

### ⚙️ System Controls
```
"Turn on WiFi"
"Turn off WiFi"
"Enable Bluetooth"
"Disable Bluetooth"
"Turn on flashlight"
"Turn off torch"
"Volume up"
"Volume down"
"Mute"
"Unmute"
"Increase brightness"
"Decrease brightness"
"Enable do not disturb"
"Disable DND"
"Airplane mode"
"Open settings"
```

---

## 🏗 Architecture

Sara uses **MVVM + Clean Architecture**:

```
┌─────────────────────────────────────┐
│           UI Layer                  │
│  MainActivity ↔ MainViewModel       │
│  SettingsActivity                   │
│  WaveformView (custom)              │
└────────────────┬────────────────────┘
                 │ LiveData / Events
┌────────────────▼────────────────────┐
│         Service Layer               │
│  VoiceAssistantService (Foreground) │
│  BootReceiver / SmsReceiver         │
└───┬───────────┬───────────┬─────────┘
    │           │           │
┌───▼──┐  ┌────▼────┐  ┌──▼──────────┐
│Speech│  │Commands │  │   System    │
│Layer │  │Layer    │  │   Layer     │
├──────┤  ├─────────┤  ├─────────────┤
│Wake  │  │Command  │  │System       │
│Word  │  │Processor│  │Controller   │
│Detect│  │App      │  │Weather      │
│STT   │  │Launcher │  │Service      │
│TTS   │  │Contacts │  │             │
└──────┘  └─────────┘  └─────────────┘
```

### Key Design Decisions
- **No external AI API**: All NLP uses regex pattern matching — works fully offline
- **Foreground Service**: Keeps running even when app is in background
- **Coroutines**: Async speech recognition and command processing
- **Fuzzy Matching**: Finds apps and contacts even with imperfect voice input

---

## 🐛 Troubleshooting

### "Hey Sara" not detected
- Ensure microphone permission is granted
- Check battery optimization is disabled for Sara
- Make sure the service is running (notification visible)
- Speak clearly and at normal volume

### Apps not launching
- Grant the `QUERY_ALL_PACKAGES` permission (Android 11+)
- Try the exact app name (e.g., "YouTube" not "you tube")
- Some apps may not have a launchable activity

### Contacts not found
- Grant `READ_CONTACTS` permission
- Ensure the contact name is saved clearly
- Try saying the full name

### Weather not working
- Add your OpenWeatherMap API key to `build.gradle`
- Check internet connection
- Verify the city name is spelled correctly

### Service keeps stopping
1. Go to **Settings → Apps → Sara → Battery**
2. Select **"Unrestricted"** or **"Don't optimize"**
3. On some phones (Xiaomi, Huawei): Enable **Autostart** for Sara

### Bluetooth/WiFi control not working
- Android 10+ restricts direct WiFi control — Sara opens the settings panel
- Android 13+ restricts Bluetooth — Sara opens settings
- This is an Android OS limitation, not a bug

### Permission denied errors
1. Go to **Settings → Apps → Sara → Permissions**
2. Grant all permissions manually
3. Restart the app

---

## 📦 Build & Release APK

### Debug APK (for testing)
```bash
cd sara-voice-assistant
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### Release APK (for distribution)

#### Step 1: Create a Keystore
```bash
keytool -genkey -v -keystore sara-release.keystore \
  -alias sara -keyalg RSA -keysize 2048 -validity 10000
```

#### Step 2: Configure Signing in build.gradle
Add to `app/build.gradle`:
```groovy
android {
    signingConfigs {
        release {
            storeFile file("sara-release.keystore")
            storePassword "your_keystore_password"
            keyAlias "sara"
            keyPassword "your_key_password"
        }
    }
    buildTypes {
        release {
            signingConfig signingConfigs.release
            // ... rest of config
        }
    }
}
```

#### Step 3: Build Release APK
```bash
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

#### Step 4: Install on Device
```bash
adb install app/build/outputs/apk/release/app-release.apk
```

---

## 📝 Customization

### Change Wake Word
1. Open Settings in the app
2. Tap "Wake Word"
3. Type your preferred phrase (e.g., "OK Sara", "Hello Sara")

### Add New App Aliases
Edit `AppLauncher.kt`, `APP_ALIASES` map:
```kotlin
"your_app" to listOf("alternative name", "another name")
```

### Add New Commands
Edit `CommandProcessor.kt`:
1. Add a pattern list:
   ```kotlin
   private val MY_COMMAND_PATTERNS = listOf(Regex("my pattern \\w+"))
   ```
2. Add to the `when` block in `process()`:
   ```kotlin
   matchesPattern(normalized, MY_COMMAND_PATTERNS) -> handleMyCommand(normalized)
   ```
3. Implement the handler function.

---

## 📄 License

This project is provided as-is for educational and personal use.

---

*Built with ❤️ using Kotlin, Android Speech API, and Material Design 3*
