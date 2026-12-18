# MyStreamer — phone to Android TV over local Wi-Fi

MyStreamer is one Android Studio project with two Kotlin application modules:

* **phone-app** (`com.mystreamer.phone`, Android 8.0 / API 26+) browses local `.mp4` files, serves the selected item with NanoHTTPD, and provides discovery, queueing and a remote control.
* **tv-app** (`com.mystreamer.tv`, Android TV 9 / API 28+) uses Leanback and Media3 ExoPlayer to receive and play MP4 streams.

Both target API 34. Playback is local; the apps do not need an internet connection after installation. Gradle and dependencies require internet access the first time you build.

> **Verification scope:** both debug APKs were assembled with Gradle and local JVM tests cover MP4 filename policy, stream URL policy and HTTP ranges. The earlier startup fix was confirmed on a phone by the user; the MP4-only change and end-to-end TV playback have not been verified on physical devices. Test on your own phone and TV before relying on the app.

## Requirements and build

* Android Studio Hedgehog or newer, with **JDK 17** selected for Gradle.
* Android SDK Platform **34** and Android SDK Build-Tools **34.0.0**.
* Gradle wrapper **8.2** is included; AGP is 8.2.2 and Kotlin is 1.9.22.
* A phone running API 26+ and an Android TV device running API 28+, both on the same local IPv4 network. The TV must allow installation of non-store apps if sideloading.

Open this folder in Android Studio, allow Gradle sync, and run the `phone-app` configuration on the phone and `tv-app` on the TV. Or build and test from the project root:

```sh
./gradlew :phone-app:assembleDebug :tv-app:assembleDebug
./gradlew :phone-app:testDebugUnitTest :tv-app:testDebugUnitTest
```

On Windows use `gradlew.bat`. Outputs are:

```text
phone-app/build/outputs/apk/debug/phone-app-debug.apk
tv-app/build/outputs/apk/debug/tv-app-debug.apk
```

The supplied APKs are **debug-signed**, not release-signed. For a public release, configure your own signing key, versioning, shrinking, review and device testing. Example installation with Android platform tools, selecting the appropriate device serial from `adb devices`:

```sh
adb -s PHONE_SERIAL install -r phone-app/build/outputs/apk/debug/phone-app-debug.apk
adb -s TV_SERIAL install -r tv-app/build/outputs/apk/debug/tv-app-debug.apk
```

Some operator-supplied set-top boxes restrict ADB, sideloading or third-party apps; the project cannot override those restrictions. For a low-memory build machine, run the two Gradle commands separately and use a single worker. The included `gradle.properties` is configured conservatively.

## First use

1. Connect both devices to the same non-guest Wi-Fi LAN. Prefer 5 GHz if available. Disable AP/client isolation and permit multicast/mDNS between them. Internet access is not necessary.
2. Open **MyStreamer TV** and keep it in the foreground. Its screen shows its IPv4 address, port **9090**, and a six-digit pairing code. The receiver and NSD advertisement stop when the TV app goes into the background.
3. Open **MyStreamer** on the phone. Grant video access and, if you want audio-only `.mp4` files that Android indexes as audio, audio access. On Android 13+, grant notifications if you want the stream notification visible. On Android 14, selected-media access may expose only the files you chose. Use Android Settings to change permissions later.
4. Tap **Find a TV**. A single discovered TV is selected automatically; otherwise select one from the list. If discovery fails, enter the IP shown on the TV and port 9090 manually. Enter the code shown on the TV the first time you pair. The code rotates after successful pairing.
5. Tap a file to play. The phone starts a foreground data-transfer service with a persistent notification, serves the file on port **8080** by default, and opens the remote. It holds CPU/Wi-Fi locks only while that foreground service is active. Stop from the app or notification when finished.
6. Long-press files to add them to the in-memory queue. Open the queue to move entries up or down or remove them. When the TV reports that the current item ended, the phone sends the next one. The phone process and service must remain alive for queue advancement. The queue is not persisted after process death.

The TV remote also works: **OK/Enter** toggles playback, **Left/Right** seek by 10 seconds, and **Back** stops and returns to the TV screen. The phone remote has previous/next, play/pause, seek, stop, volume, subtitle toggle, and disconnect controls. HDMI/CEC configuration may prevent the box from changing external receiver or television volume.

## Supported files

The library, queue, phone server and TV receiver accept only filenames ending in `.mp4` (case-insensitive, including `.MP4`). Files ending in `.m4a`, `.m4v`, `.mkv`, `.mp3`, `.avi`, `.webm` and all other extensions are excluded, even if Android reports an MP4 MIME type for them. An `.mp4` can still contain video and/or audio tracks; audio-only `.mp4` files need audio access if MediaStore indexes them as audio.

The TV uses ordinary and fragmented MP4 extractors. Checking a filename is not a security guarantee and renaming a different format to `.mp4` does not convert it. An MP4 container alone does not guarantee that its audio or video codecs are supported by the TV. Install both updated APKs if the TV should also reject non-MP4 requests sent by older phone versions.

## Settings and player behavior

* The phone server port is configurable from 1024–65535. A change takes effect after the current stream is stopped. TV control remains on port 9090.
* Quality selections are saved, but **all files are sent at original quality**. No transcoding is included; selecting 720p or 480p does not convert or downscale a file.
* The default TV buffer uses 15,000 / 50,000 / 2,500 / 5,000 ms for minimum / maximum / startup / rebuffer. The small and large choices use different profiles on the next item. Target buffer sizes are 12, 32 and 48 MiB respectively; Media3's target is not a strict process-memory ceiling.
* The player uses a **SurfaceView**, Media3 1.2.0, a track-selector limit of 1920×1080 and 5 Mbps, and filters video decoder candidates to hardware-accelerated codecs without software fallback. Audio decoding is not restricted to hardware. No video extension decoder is bundled.
* These are **track-selection constraints, not a transcoder**. A 4K-only or over-limit source may not play video at all. Bitrate metadata can be absent, in which case the selector cannot reliably enforce a 5 Mbps ceiling. ExoPlayer, the installed Android firmware, the device's hardware codecs, the container, codec profile, bit depth, subtitles and audio track all affect compatibility. An `.mp4` extension alone does not guarantee playback.
* The receiver uses progressive HTTP with ordinary and fragmented MP4 extractors. HLS, DASH and other file formats are not supported through the MP4-only app. The phone publishes **one selected MediaStore file**, not an entire directory.
* Embedded text tracks are displayed when Media3 can select and decode them; the remote can disable or re-enable text tracks. Image-based and unsupported subtitle formats may not render.
* Network errors are retried up to three times; a long buffering warning appears after 15 seconds. The phone reports a lost TV and continues polling for reconnection. If either device gets a new address or mDNS is not restored, select the TV again or enter its IP manually. Discovery within five seconds, instant seeking, loss-free playback and zero lag cannot be guaranteed: router throughput, interference, device hardware and file bitrate all matter.
* Recent TV history stores titles and timestamps, not private URLs. Replaying a history item requires selecting the file again on the phone.

## Protocol and security

NSD advertises `_mystreamer._tcp.` as `MyStreamerTV` on port 9090. When a phone pairs, it posts a six-digit PIN to `/pair` and receives a random bearer token. The TV stores a SHA-256 hash of paired tokens; the phone stores its token in app-private preferences. Pairing attempts are rate-limited in the running TV process. The token is required as an `X-MyStreamer-Token` header for `/play`, `/command`, and `/status`; `/ping` is unauthenticated. Clearing the TV app's data revokes its stored pairings. Clearing the phone app's data forgets its saved tokens.

**This is HTTP, not HTTPS.** Pairing codes, bearer tokens, commands, stream URLs and media can be observed or replayed by an attacker on the same network. A stream URL contains a separate random secret; anyone who gets that URL can read the selected file while it remains published. Direct play URLs are restricted to the IP of the paired request's sender, but HTTP redirects are supported and are not a security boundary. Use this only on a trusted, isolated LAN; do not expose ports 8080/9090 to the internet. Strong transport encryption, durable credential protection, hardened rate limiting and a security review are needed before treating it as production-secure.

The phone serves a scoped-storage `content://` URI rather than assuming a raw filesystem path. `ContentResolver.openAssetFileDescriptor` and a seekable file channel provide the equivalent of random-access seeking while respecting MediaStore permissions. Each request takes an immutable publication snapshot and gets its own descriptor. Files must be seekable and report a usable size. Server logs omit the secret query string.

The phone endpoint is `GET`/`HEAD http://PHONE_IP:PORT/stream?token=SECRET`. It supports full `200` responses, a single closed/open-ended/suffix byte range with `206`, and `416` for invalid, multiple or unsatisfiable ranges. It sets `Accept-Ranges` and the appropriate `Content-Range`/length; reads are buffered with 8192-byte buffers and never load a whole file into memory.

While a stream is active, open the phone remote and tap **Copy test URL**. On another trusted device on the same LAN, paste it into a shell variable (do not publish it):

```sh
URL='PASTE_THE_PRIVATE_URL_HERE'
curl -sS -D - -o first-16-bytes.bin -H 'Range: bytes=0-15' "$URL"
curl -sSI -H 'Range: bytes=0-15' "$URL"
```

Both should report `206 Partial Content`, `Accept-Ranges: bytes`, `Content-Range: bytes 0-15/TOTAL`, and length 16 for a file at least 16 bytes long. A normal GET without `Range` returns 200. Stop the stream before sharing logs or shell history containing its URL.

The control API uses JSON:

```text
GET  /ping
POST /pair      {"pin":"123456"}                         -> {"token":"…"}
POST /play      {"url":"http://PHONE_IP:8080/stream?token=…", "title":"Movie.mp4", "duration":7200000, "mimeType":"video/mp4", "bufferProfile":"medium"}
POST /command   {"action":"pause"}                         (also play, seek, stop, forward, rewind, volume_up, volume_down, subtitle_toggle)
GET  /status    -> {"state":"playing", "position":35000, "duration":7200000, "volume":80, "title":"Movie.mp4", ...}
```

Seek uses `position` in milliseconds; forward/rewind use `ms`. `next` and `previous` commands also carry the next item's URL and metadata. All authenticated requests need the token header. The TV requires the stream URL host to be the IP address from which the play command originated.

## Tests and troubleshooting

The included JVM tests exercise MP4 filename rules and make real local HTTP requests against the phone server for 200, 206, HEAD, token rejection, open/suffix ranges and 416; separate TV tests cover the direct stream URL and MP4 metadata policies. They do not emulate Android's MediaStore, actual Wi-Fi, Hilt lifecycle, codecs, screen, or the physical set-top box. Run the complete device checklist on your hardware.

* **No TVs found:** confirm the TV app is visible, the same LAN/subnet is used, multicast is allowed, and neither client/guest isolation nor a VPN blocks peer traffic. Use the manual IP entry.
* **Pairing rejected:** enter the current code shown on TV; after five failures wait a minute. If needed clear TV app data and pair again.
* **Cannot reach phone:** confirm the phone is on Wi-Fi and the foreground stream notification is active. Battery-saving restrictions or a router firewall may interrupt the connection. Re-select the file after reconnecting.
* **Black screen or unsupported format:** try a hardware-supported 1080p-or-smaller file, a lower bitrate and a supported audio track. The app will not transcode 4K or incompatible codecs.
* **Slow buffering:** use a less congested 5 GHz channel, move closer to the router, reduce source bitrate, or try a larger buffer. The phone and TV need not be on the same radio band if the router bridges them on the same LAN.
* **Debug logs:** `adb logcat -s MediaServer TVServer MyStreamerPlayer TVDiscovery` on the appropriate device. Logs intentionally do not include bearer tokens or full stream URLs.
