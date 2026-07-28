# 🛡️ AdShield EDU — Educational Ad Blocker for Android

An educational Android app that demonstrates **how mobile ad blocking works**, with a focus on YouTube. Built for **learning and research purposes** — to understand whether ad-blocking techniques actually work on mobile devices.

> ⚠️ **For educational/research purposes only.** Not intended for distribution on Google Play Store.

---

## 📸 Features

| Feature | Description |
|---|---|
| 🌐 **DNS VPN Filter** | System-wide ad blocking using local VPN + DNS sinkholing |
| 📡 **Request Interception** | WebView blocks ad-serving URL patterns |
| 💉 **JS/CSS Injection** | Overrides `fetch()`, uses MutationObserver, hides ad elements |
| 📊 **Live Dashboard** | Real-time counter + log of blocked domains |
| 📚 **Learn Mode** | Educational explanations of each technique with code examples |
| ⚡ **Toggle ON/OFF** | Compare YouTube with and without ad blocking |

---

## 🏗️ Architecture

The app implements **three real ad-blocking layers**:

```
┌─────────────────────────────────────────────────────┐
│                   AdShield EDU App                   │
├──────────────┬──────────────────┬────────────────────┤
│  Layer 1     │    Layer 2       │    Layer 3         │
│  DNS VPN     │  Request Block   │  JS/CSS Inject     │
│              │                  │                    │
│ VpnService   │ WebViewClient    │ youtube_adblock.js │
│ DNS packets  │ URL patterns     │ youtube_adblock.css│
│ Sinkhole     │ Empty response   │ MutationObserver   │
│ 0.0.0.0      │                  │ Auto-skip ads      │
├──────────────┴──────────────────┴────────────────────┤
│              Educational Dashboard                   │
│         Block counter + Live log + Learn mode        │
└─────────────────────────────────────────────────────┘
```

---

## 📋 Prerequisites

Before building, make sure you have:

- **Android Studio** (recommended) or command-line tools
- **JDK 17 or 21** (JDK 25 is NOT supported by current Gradle)
- **Android SDK** with:
  - Platform SDK 35+ (`android-35` or `android-36`)
  - Build Tools 35+
- **An Android phone** with USB Debugging enabled (Settings → Developer Options)

---

## 🚀 Installation

### Method 1: Install Pre-built APK (Easiest)

If an APK is provided in the releases:

```bash
# Connect your Android phone via USB
# Enable USB Debugging on your phone (Settings → Developer Options → USB Debugging)

# Install the APK
adb install app-debug.apk

# Launch the app
adb shell am start -n com.adshield.edu/.MainActivity
```

### Method 2: Build from Source

#### Step 1: Clone the Repository

```bash
git clone https://github.com/YOUR_USERNAME/adshield-edu.git
cd adshield-edu
```

#### Step 2: Set Environment Variables

```bash
# Set your Android SDK path
export ANDROID_HOME=$HOME/Library/Android/sdk    # macOS
# export ANDROID_HOME=$HOME/Android/Sdk          # Linux
# set ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk     # Windows

# Set your JDK path (JDK 17 or 21 required)
export JAVA_HOME=/path/to/jdk-21
```

#### Step 3: Build the Debug APK

**Using Android Studio:**
1. Open the project in Android Studio
2. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**
3. APK will be at `app/build/outputs/apk/debug/app-debug.apk`

**Using Command Line:**
```bash
# macOS / Linux
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

#### Step 4: Install on Your Phone

```bash
# Connect your phone via USB with USB Debugging enabled
adb install app/build/outputs/apk/debug/app-debug.apk
```

#### Step 5: Launch the App

```bash
adb shell am start -n com.adshield.edu/.MainActivity
```

Or simply find **"AdShield EDU"** in your app drawer and tap it.

---

## 📱 How to Use

### Dashboard
1. Open the app → you'll see the **block counter** at 0
2. Two toggles: **DNS VPN Filter** and **WebView Ad Blocker**

### YouTube Ad Blocking
1. Tap **"YouTube Browser"** → opens YouTube mobile
2. Play any video → watch the block counter increase
3. Tap the **🛡️ shield icon** → toggles blocking OFF/ON to compare
4. Tap the **📊 stats icon** → see breakdown by blocking type

### DNS VPN Filter
1. Toggle **"DNS VPN Filter"** ON on the dashboard
2. Approve the VPN connection prompt on your phone
3. This blocks ads **system-wide** across ALL apps
4. All other traffic (browsing, video, etc.) works normally

### Learn Mode
1. Tap **"Learn"** → read how each technique works
2. Each section includes real code examples
3. Limitations of each approach are explained

---

## 📁 Project Structure

```
adshield-edu/
├── app/src/main/
│   ├── AndroidManifest.xml              # Permissions + VPN service
│   ├── assets/
│   │   ├── blocklist.txt                # ~100 ad domains
│   │   ├── youtube_adblock.js           # JS injection script
│   │   └── youtube_adblock.css          # CSS cosmetic filter
│   ├── java/com/adshield/edu/
│   │   ├── AdShieldApp.kt              # Application entry
│   │   ├── MainActivity.kt             # Main activity
│   │   ├── data/
│   │   │   ├── BlockLog.kt             # Data classes
│   │   │   └── BlockRepository.kt      # Reactive in-memory store
│   │   ├── vpn/
│   │   │   ├── AdBlockVpnService.kt    # VPN DNS filter service
│   │   │   ├── DnsPacketHandler.kt     # DNS packet parser
│   │   │   └── DomainBlocklist.kt      # Domain lookup (O(1))
│   │   ├── webview/
│   │   │   ├── AdBlockWebViewClient.kt # URL interception + injection
│   │   │   ├── AdBlockWebChromeClient.kt # Console bridge
│   │   │   └── JsInjector.kt          # JS/CSS loader
│   │   └── ui/
│   │       ├── theme/                  # Material3 dark/light theme
│   │       ├── navigation/             # Compose navigation
│   │       ├── screens/                # Home, YouTube, DNS, Learn
│   │       └── components/             # Counter, Log, Toggles
│   └── res/                            # Icons + resources
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## 🔧 Tech Stack

| Technology | Purpose |
|---|---|
| **Kotlin** | Primary language |
| **Jetpack Compose** | UI framework (Material3) |
| **Android VpnService** | Local DNS filtering |
| **WebView** | YouTube mobile browser |
| **JavaScript Injection** | Ad script interception |
| **CSS Injection** | Cosmetic element hiding |

---

## 🧠 Educational Value

Every source file is **heavily commented** explaining:
- **What** each technique does
- **Why** it works (or doesn't) for YouTube specifically
- **How** it compares to production ad blockers like Brave Shields
- Known **limitations** of each approach
- The ongoing **arms race** between platforms and blockers

---

## ⚠️ Limitations

- YouTube frequently changes its ad-delivery code — blocking patterns may need updates
- DNS filtering cannot block ads served from the same domain as content (`googlevideo.com`)
- The app is not suitable for Google Play Store distribution
- VPN-based blocking may conflict with other VPN apps

---

## 📜 License

This project is for **educational and research purposes only**.

---

## 🙏 Acknowledgements

Inspired by:
- [Brave Browser](https://brave.com) — Built-in ad blocking architecture
- [DNS66](https://github.com/julian-klode/dns66) — DNS-based VPN filtering
- [uBlock Origin](https://github.com/nicosResworking/uBlock) — Filter list syntax
