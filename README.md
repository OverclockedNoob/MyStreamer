# 📺 MyStreamer
> **Stream local MP4s directly from your Android phone to Android TV over local Wi-Fi — zero cloud, zero internet, no external servers required.**

MyStreamer is a lightweight, two-module Android Studio project built in Kotlin. It turns your phone into a local media server and your Android TV into a fast, dedicated hardware-accelerated receiver.

---

## 🏗️ Architecture at a Glance

The project contains two modules targeting **API 34**:

| Module | Package | Min SDK | Tech Stack | Role |
| :--- | :--- | :--- | :--- | :--- |
| **`phone-app`** | `com.mystreamer.phone` | Android 8.0 (API 26) | Kotlin, NanoHTTPD, MediaStore | Scoped-storage browser, in-memory queue, embedded HTTP server, and remote control. |
| **`tv-app`** | `com.mystreamer.tv` | Android TV 9 (API 28) | Kotlin, AndroidX Leanback, Media3 (ExoPlayer) | NSD receiver, hardware-accelerated player, and PIN-paired command server. |

---

## ⚡ Quick Start & First Use

### 1. Network Setup
* Connect both your phone and TV to the **same local Wi-Fi network** (5 GHz recommended).
* Make sure **AP/Client Isolation** is turned off on your router so the devices can see each other via multicast/mDNS. No internet connection is needed after installation.

### 2. Launch the TV App
* Open **MyStreamer TV** and keep it in the foreground.
* Note the screen details: it will show its local IPv4 address, port `9090`, and a temporary **6-digit pairing PIN**.

### 3. Connect & Pair from Your Phone
* Open **MyStreamer** on your phone.
* **Grant Permissions:** Storage/Media (Video, and Audio if you have `.mp4` audio files) and Notifications (Android 13+).
* Tap **Find a TV**. Select your TV from the list (or enter its IP and port `9090` manually if discovery fails).
* Enter the 6-digit PIN shown on the TV. Once paired, the PIN rotates automatically.

### 4. Play & Control
* **Play Immediately:** Tap any `.mp4` file. The phone starts a foreground service, begins serving the file (default port `8080`), and opens the remote control UI.
* **Queueing:** Long-press files to build an in-memory playlist. Reorder or remove items in the Queue tab. The phone automatically sends the next file when the TV finishes playing.
* **Remote Controls:**
  * **Phone App:** Play/Pause, Seek bar, Skip (10s), Next/Previous, Volume, Subtitle toggle, and Disconnect.
  * **TV D-Pad:** **OK/Enter** toggles playback, **Left/Right** seeks ±10s, and **Back** stops playback and returns to the home screen.

---

## 🎬 Supported Media & Playback Engine

### 📁 Strict MP4 Policy
To keep streaming and playback reliable, the entire pipeline (file picker, server, and TV extractors) **strictly accepts only files ending in `.mp4` / `.MP4`**.
* ❌ Files ending in `.mkv`, `.avi`, `.webm`, `.m4v`, `.m4a`, `.mp3`, etc., are excluded automatically, even if their underlying MIME type is compatible.
* ⚠️ Renaming a file’s extension to `.mp4` does **not** convert the video.

### ⚙️ Player & Codec Details (Media3 ExoPlayer)
* **Direct Streaming (No Transcoding):** Files are streamed raw at original quality. Selecting 720p/480p in settings does not downscale or convert files on the fly.
* **Hardware Decoding Only:** ExoPlayer is constrained to hardware-accelerated decoders (no software fallback) up to **1080p @ 5 Mbps**.
* **4K & High-Bitrate Warning:** If a file is 4K-only or exceeds device decoder limits, it may fail to render video.
* **Subtitles:** Embedded text tracks are parsed and rendered automatically. Image-based subtitle formats (e.g., PGS/VobSub) are not supported.
* **Configurable Buffering:**
  * **Default Profile:** 15s min / 50s max / 2.5s startup / 5.0s rebuffer (~32 MiB target).
  * **Small / Large Profiles:** Switch profiles in settings (~12 MiB and ~48 MiB targets).

---

## 🛠️ Build & Installation

### Requirements
* **Android Studio:** Hedgehog (2023.1.1) or newer
* **JDK:** 17
* **Android SDK:** Platform 34 / Build-Tools 34.0.0
* **Gradle:** 8.2 (AGP 8.2.2, Kotlin 1.9.22)

### Command-Line Build
Run the following from the root directory:

```bash
# Build both debug APKs
./gradlew :phone-app:assembleDebug :tv-app:assembleDebug

# Run unit tests (HTTP range validation, MP4 filters, URL security)
./gradlew :phone-app:testDebugUnitTest :tv-app:testDebugUnitTest
```

### Install via ADB

```bash
# List your connected devices
adb devices

# Install to Phone
adb -s <PHONE_SERIAL> install -r phone-app/build/outputs/apk/debug/phone-app-debug.apk

# Install to Android TV
adb -s <TV_SERIAL> install -r tv-app/build/outputs/apk/debug/tv-app-debug.apk
```

---

## 🔒 Protocol & Security Architecture

```
┌───────────────────────┐                    ┌──────────────────────┐
│  Phone App (Client)   │                    │  TV App (Receiver)   │
│                       │                    │                      │
│  [NanoHTTPD Server]   │ ◄── Stream Media ───┤ [Media3 ExoPlayer]   │
│   (Port 8080)         │   (Byte-Ranges)    │                      │
│                       │                    │                      │
│  [Remote Controller]  ├── REST Commands ──►│ [Control Server]     │
│                       │                    │   (Port 9090)        │
└───────────────────────┘                    └──────────────────────┘
```

### 1. Discovery & Pairing
* The TV advertises `_mystreamer._tcp.` as `MyStreamerTV` on port `9090` using Network Service Discovery (NSD/mDNS).
* The phone submits the 6-digit PIN to `POST /pair`.
* Upon validation, the TV issues an ephemeral random **Bearer Token** (stored as a SHA-256 hash on TV; saved in private preferences on the phone).
* All subsequent control requests require the `X-MyStreamer-Token` header.

### 2. Media Streaming (`NanoHTTPD`)
* The phone accesses media via scoped storage (`content://` URIs) using `ContentResolver.openAssetFileDescriptor` for zero-copy, seekable channel streaming.
* Media endpoint: `GET http://PHONE_IP:PORT/stream?token=SECRET`
* Full support for HTTP Range requests (`206 Partial Content`, single open/closed/suffix ranges, and `416 Range Not Satisfiable`).

### 3. REST API Reference (Port 9090)

| Endpoint | Method | Auth Required | Payload Example / Description |
| :--- | :--- | :---: | :--- |
| `/ping` | `GET` | No | Health check & discovery test. |
| `/pair` | `POST` | No | `{"pin":"123456"}` ➔ Returns `{"token":"..."}` |
| `/play` | `POST` | Yes | `{"url":"http://...","title":"Movie.mp4","duration":7200000,"mimeType":"video/mp4"}` |
| `/command`| `POST` | Yes | `{"action":"pause"}` *(play, pause, seek, forward, rewind, stop, volume_up, volume_down, subtitle_toggle)* |
| `/status` | `GET` | Yes | Returns state, duration, position, volume, and track info. |

> ⚠️ **Security Notice:** Traffic runs over plaintext HTTP. While URLs use random secret tokens and control endpoints enforce origin-IP verification, this setup is designed **strictly for isolated, trusted home networks**. Do not expose ports `8080` or `9090` to the public internet.

---

## 🧪 Testing Stream Endpoints with cURL

You can verify that the phone's internal media server handles seekable HTTP byte-ranges correctly:

1. Start streaming a video from the phone.
2. Open the remote screen and tap **Copy test URL**.
3. In a terminal on the same Wi-Fi network, run:

```bash
URL='PASTE_COPIED_URL_HERE'

# Request the first 16 bytes
curl -sS -D - -o first-16-bytes.bin -H 'Range: bytes=0-15' "$URL"
```

**Expected Response:**
```http
HTTP/1.1 206 Partial Content
Accept-Ranges: bytes
Content-Range: bytes 0-15/TOTAL_SIZE
Content-Length: 16
```

---

## 🔍 Troubleshooting

| Issue | Likely Cause | Solution |
| :--- | :--- | :--- |
| **No TV found during scan** | Network isolation or blocked mDNS. | Ensure both devices are on the same subnet/SSID. Disable AP isolation in your router or type the TV's IP address manually. |
| **Pairing rejected** | Expired PIN or rate limit hit. | Check the TV screen for the latest 6-digit PIN. If 5 failed attempts occur, wait 60 seconds before retrying. |
| **Black screen / Audio only** | Unsupported video codec or >1080p resolution. | The app relies on hardware decoding without transcoding. Use a standard 1080p/720p H.264/H.265 file with AAC audio. |
| **Playback stops when phone sleeps** | OS killing background service. | Ensure battery optimization is disabled for MyStreamer. Keep the foreground streaming notification active. |
| **Buffering / Stuttering** | Wi-Fi congestion or low bandwidth. | Switch to 5 GHz Wi-Fi, move closer to the router, or switch to the **Large Buffer** profile in the app settings. |

### Inspecting Debug Logs
Filter Logcat using these custom tags:
```bash
adb logcat -s MediaServer TVServer MyStreamerPlayer TVDiscovery
```
*(Tokens and sensitive stream parameters are automatically redacted from logs.)*
