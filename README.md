<p align="center">
  <img src="docs/icon.png" width="96" alt="DenRecorder icon" />
</p>

<h1 align="center">DenRecorder — Android Screen Recorder</h1>

<p align="center"><strong>DenRecorder is a free, lightweight Android screen recorder APK — record the screen with internal audio or microphone, H.264/H.265 up to 120 fps, no root, no ads, no tracking.</strong><br />
<strong>DenRecorder là ứng dụng quay màn hình Android miễn phí, nhỏ gọn — quay màn hình kèm âm thanh máy hoặc micrô, H.264/H.265 tới 120 fps, không cần root, không quảng cáo, không theo dõi.</strong></p>

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/latest"><img src="https://img.shields.io/github/v/release/Bkhangg/DenRecorder-APK?style=for-the-badge&label=Latest%20release&color=18181b" alt="Latest release" /></a>
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.45/DenRecorder-1.11.45.apk"><img src="https://img.shields.io/badge/Download-APK%20v1.11.45-ef4444?style=for-the-badge&logo=android&logoColor=white" alt="Download DenRecorder 1.11.45 APK" /></a>
  <img src="https://img.shields.io/badge/Android-8%20–%2017-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8 to 17" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-71717a?style=for-the-badge" alt="MIT License" /></a>
</p>

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.45/DenRecorder-1.11.45.apk"><strong>⬇️ Download APK v1.11.45</strong></a>
  ·
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/latest"><strong>All releases</strong></a>
</p>

🇬🇧 English · [🇻🇳 Tiếng Việt](#tiếng-việt)

<table>
  <tr>
    <td align="center"><a href="docs/screenshots/home-light.jpg"><img src="docs/screenshots/home-light.jpg" width="165" alt="Home screen (light theme)" /></a></td>
    <td align="center"><a href="docs/screenshots/recordings.jpg"><img src="docs/screenshots/recordings.jpg" width="165" alt="Recordings screen" /></a></td>
    <td align="center"><a href="docs/screenshots/settings-light.jpg"><img src="docs/screenshots/settings-light.jpg" width="165" alt="Settings, General tab (light theme)" /></a></td>
    <td align="center"><a href="docs/screenshots/settings-capture.jpg"><img src="docs/screenshots/settings-capture.jpg" width="165" alt="Settings, Capture tab (light theme)" /></a></td>
  </tr>
</table>

---

## English

DenRecorder is a lightweight, free Android screen recorder and screen capture APK for Android 5.1 (API 22) through Android 17 (API 37). It records the whole screen or a selected area with the device audio, the microphone, both mixed together or no sound, straight from Android's own hardware MediaCodec encoders. It is written in plain Java against the Android framework, so the APK stays small (about 721 KB, including the Shizuku client behind the beta Xiaomi Super Island feature). No root, no ads and no tracking.

### What's new in 1.11.45

- **Clean background apps while recording** — new row **Clean background apps** under Settings → Capture → Game performance. Pick the third-party apps you want out of the way: **Force-stop** (recommended) closes them the moment recording starts, while **Suspend** freezes them and opens them again when you stop. It runs through Shizuku shell access; without Shizuku cleanup is skipped and recording continues as usual, and if frozen apps are left over a warning card helps unlock them (with an ADB fallback command).
- **Do Not Disturb while recording** — an optional switch that mutes notifications for the duration of the recording and restores your previous DND state when you stop.
- **Highlight marks** — a small flag on the floating toolbar (and Super Island) pins a mark while recording. In the player, marks show as amber ticks on the slider with previous/next, add-here, rename and delete; the Recordings list shows a mark count and a **Marked** filter.
- **Record button in the middle** — the bottom navigation is now Recordings | Record | Settings, and the hold-and-slide quick record gesture triggers at half the distance.

### What's new in 1.11.18

- **Swipe between tabs** — the bottom navigation follows your finger: swipe left or right on the pages or directly on the floating bottom bar between Record, Recordings and Settings and the pages slide with the gesture (a tap still switches them too). Hold the bar and the active pill lifts (scale 1.08 with a deeper shadow); drag it and it moves in the same direction as your finger across the tabs with a soft fade and slight stretch, colour crossfade on the icons, a light haptic tick when it reaches another tab, and gentle rubber-banding past the first or last tab. Release and it springs to the nearest tab (response 0.32, damping 0.78) and switches the page. The header keeps a fixed height (so the title stays left-aligned on the Record page without being indented) and pages no longer cascade in vertically, so switching from Record to Recordings no longer pushes the content down or makes lines jump.
- **Quick record drag fixed** — holding the Record tab and sliding right works again next to the pill drag gesture: once the hold starts, the overlay owns every move and the bottom bar no longer steals the slide. Holding now also pops the Record tab with a spring and the progress card itself springs up with a deeper shadow, leans and lifts with the drag, and pulses when armed.
- **Permissions badge** — the Permissions row in Settings shows a badge next to the arrow: `3/5` style count while some are missing, and a green **Granted** badge plus green check when all five (battery, Quick Settings tile, microphone, notifications, overlay) are on.
- **Record one app (Android 14+)** — tapping **Start recording** goes straight to Android's own capture dialog, where both whole screen and single app are offered (no custom scope modal and no separate home button). The app asks the system prompt to start on the whole screen, and single-app sharing is no longer greyed out as unsupported.
- **Record button transition** — the record button now pops with a springy scale, lifts a little, its icon springs in and the label glides over, two rings burst outward and a light sheen sweeps across with a hint of motion blur. The status box above stays still.

### What's new in 1.11.5

- **Universal APK for 32-bit and 64-bit** — DenRecorder has no native code at all (no `.so` libraries), so the same APK installs on 32-bit phones (`armeabi-v7a`, `x86`) and 64-bit phones (`arm64-v8a`, `x86_64`). There is nothing to pick between "arm64" and "universal" builds: this one file is both.
- **Supports Android 8 through Android 17** — built and targeted with the Android 17 SDK (API 37); it installs and runs on Android 8 (API 26), 9, 10, 11, 12, 13, 14, 15, 16 and Android 17 (API 37), and still installs on Android 5.1–7.1 (API 22–25).
- **Flexible build script** — `build.sh` picks the Android 17 platform automatically when it is installed and falls back to API 36 otherwise.

### What's new in 1.11.4

- **Redesigned player** — the in-app player now follows the gallery-player layout: a glass bar at the top (round back button, file name pill and rotate), one glass pill in the middle with previous / play-pause / next (skip ±10 s), and a single progress row at the bottom (current time, slider, total time) with no extra bar. Controls fade away while playing, one tap brings them back, double-tap left/right skips ±10 s and the player stays clear of the status bar.
- **Zoom the trim preview** — pinch with two fingers (or double-tap) inside the trim preview to zoom up to 4× and drag to pan, on portrait and landscape videos alike; a chip shows the current zoom and resets it with one tap.
- **New drawing toolbar** — while recording, the floating tools are a compact charcoal glass pill: pen with the current colour as a badge, the shape slot (rectangle ↔ circle), pause, stop, trash, more tools and close. The colour tray folds under a chevron: 10 swatches, a rainbow button with a custom HSV colour picker, and three stroke weights. Picking a colour arms the pen so the very next touch draws.
- **Hold & slide to quick record** — hold the Record tab and slide to the right to start recording straight away; a progress card shows the gesture and the countdown can be skipped.
- **Settings in a 2 × 3 tab grid** — General, Capture, Audio, Drawing, Shizuku and About as one equal-width pill grid, with smoother animated switches, a stronger selected tab pill and a tidier About/Updates tab.
- **Updates** — GitHub releases are checked when the app opens and again every few hours; when Android needs the "install unknown apps" permission the app explains it in its own dialog before opening the download.

### What's new in 1.11.3

- **Instant Stop button** — after you accept Android's screen-capture prompt, the main button switches to **Stop recording** right away (during the countdown and setup too) and the card says **Starting…**; tapping Stop then cancels cleanly without saving an empty clip.
- **Recorded area fixed** — Game performance no longer blocks area selection silently: tapping **Recorded area** shows a card with **Turn off and choose area**. The area picker now opens reliably as a foreground service, including right after granting overlay permission, and reports an error if it cannot start.
- **Starting guards** — settings, the Quick Settings capture prompt and auto-start are blocked while a recording is starting or running, so a second session cannot interrupt the first.

### Features

- **Exact screen size** — a native recording is saved at the real screen resolution (for example 1220 × 2712), not scaled down to the encoder's 16-pixel grid. Optional **16:9 frame** fits the whole screen or a chosen area with black bars, never cropping or stretching.
- **Quality presets** — Native, 4K, 2K, Full HD, HD and SD, keeping the screen's aspect ratio. Videos stay inside what phone decoders handle (3840 px on the long side, H.264 level 5.1 frame size), so a 4K recording plays in every gallery and player.
- **15–50 Mbps** variable bitrate, **H.264 AVC** or **H.265 HEVC**, up to **120 fps**.
- **Audio** — internal device audio (Android 10+), the microphone, **both mixed into one track**, or silent; 48 kHz or 44.1 kHz. If the microphone is unavailable or not allowed, the recording keeps the device sound instead of losing all audio.
- **Countdown** — optional 3-2-1 countdown before recording starts, hidden from the saved video.
- **Quick Settings tile** — tap to start or stop without opening the app; Android's screen-capture consent appears for each new session. The recording notification shows status and controls; a saved toast appears after the MP4 is finalized. Press and hold the tile to open the app.
- **Xiaomi Super Island (beta, Xiaomi only)** — the island shows a small icon and timer; the expanded view keeps the running time visible next to pause/resume and stop. Available only after Xiaomi approves this app for Focus Notifications. Shizuku can request the permission when the ROM defines it; DenRecorder never uses root or touch injection for this feature.
- **Game performance mode** — captures the native screen at 60 fps, disables DenRecorder's floating overlays, caps bitrate at 30 Mbps and asks the hardware encoder to treat recording as best effort so the foreground game gets priority.
- **Background app cleaner** — under Game performance, pick third-party apps to close when recording starts: Force-stop (recommended) or Suspend (auto-reopens when recording stops, with a pending-unlock warning and ADB fallback). System apps, launchers, keyboards, messaging risks and VPN use are guarded. Uses Shizuku shell when available; recording never blocks if it is not.
- **Do Not Disturb while recording** — optional switch that mutes notifications during a recording and restores the previous state afterwards.
- **Highlight marks** — flag button on the floating toolbar and Super Island; amber ticks on the player slider, previous/next, add at current time, rename and delete; mark count badge and **Marked** filter in Recordings.
- **Recordings screen** — videos grouped by day (**Today**, **Yesterday**, then the date) with a count and size for each day, first-frame thumbnails with length, search, filters, six sort orders, play/share/trim/**rename**/delete, and multi-select delete.
- **Trim a recording** — long-press a video and pick **Trim**: two handles choose start and end with live frame previews that you can pinch-zoom (up to 4×) and pan, and the cut is saved as a new video without re-encoding. A tick deletes the original once the cut is safely saved.
- **Draw on screen** — a compact floating glass bar while recording: pencil with the current colour as a badge, rectangle or circle, 10 colours plus a custom HSV picker, three stroke weights with a folding tray, pause/stop, clear and more tools on the same bar; the button can fade or stay in sight, and picking a colour arms the pen right away.
- **Pause and resume** — one recording stays one file; paused time is cut out of the video and the timer stops while paused.
- **The screen stays awake** — dimmed screen stays on for as long as a recording runs.
- **Screen off while recording** — choose **Stop and save** or **Record again when the screen is back**.
- **Quick record** — hold the Record tab and slide right to start recording right away.
- **Updates from GitHub** — the newest release is read from `Bkhangg/DenRecorder-APK` when the app opens and again every few hours; **Download and install** fetches the APK and hands it to Android's installer, explaining the unknown-sources permission in an in-app dialog first.
- **Settings in tabs** — a 2 × 3 grid of tabs: General, Capture, Audio, Drawing, Shizuku and About, with the optional Xiaomi Super Island rows in Shizuku.
- **Built-in player** — gallery-style glass controls: back and file name on top, previous / play-pause / next (±10 s) in the middle, one time-and-slider row at the bottom, double-tap ±10 s, auto-hiding controls and a rotate button that works even when rotation is locked.
- **Record one app (Android 14+)** — Start recording opens Android's capture dialog with whole screen (default) and single app both available; no custom modal.
- **Record a part of the screen** — a floating frame picks the area; the same ball then starts/stops and can be held to change the frame.
- **Recording rotation** — automatic, portrait or landscape, locked for the whole recording and restored afterwards.
- **19 languages** — English first, each language listed by its native name; light, dark and system themes.
- **Shadcn-style UI** — floating bottom bar with finger-following swipe paging and sliding pill, animated tab slider, spring press feedback, subtle shadows, balanced landscape layout.
- **Universal APK, 32-bit and 64-bit** — the APK is pure Java with no native `.so` libraries, so one file installs on 32-bit (`armeabi-v7a`, `x86`) and 64-bit (`arm64-v8a`, `x86_64`) phones alike.
- **Android 8 to Android 17** — built and targeted with the Android 17 SDK (API 37); installs and runs from Android 8 (API 26) through Android 17 (API 37), and still on Android 5.1–7.1 (API 22–25).

### Install

1. Tap the **Download APK v1.11.45** badge above, or download `DenRecorder-1.11.45.apk` from [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases/latest).
2. Open it on the phone and allow installing apps from that source if asked.
3. Open DenRecorder, allow the permissions it asks for, and optionally let it add the Quick Settings tile.

**SHA-256:** `c20a282f07c832225e672bb6e1ddd54e706eeb1380e66290c98d07947a7c41b7`

### Permissions

| Permission | Why |
| --- | --- |
| Screen capture (asked by Android) | to record the display |
| Microphone | only if you pick the microphone as audio source |
| Notifications | the ongoing "recording" notification, Android 13+ |
| Storage (Android 9 and older) | to write the MP4 into the folder you picked |
| Ignore battery optimizations (optional) | keeps long recordings and the tile reliable |
| Modify system settings (optional) | only if you pick a fixed recording rotation, so the screen can be locked while it records |
| Do Not Disturb access (optional, asked by Android when you turn on "Do Not Disturb while recording") | to mute notifications during a recording and restore the previous state |

### Build from source

Requirements: a JDK 17+, Android SDK build-tools (`aapt2`, `d8`, `apksigner`) and `platforms/android-37.0/android.jar` (API 37 — Android 17; API 36 also works). Gradle is not needed.

```bash
export ANDROID_HOME=$HOME/android-sdk   # folder with android-37.0/android.jar and build-tools
./build.sh                              # writes build/DenRecorder-1.11.45.apk
```

`app.properties` holds `versionCode`, `versionName` and `minSdk`. The first build creates a signing key in `~/.denrecorder-keys` and reuses it afterwards.

### Project layout

```
AndroidManifest.xml
app.properties          versionCode / versionName / minSdk
build.sh                build without Gradle
java/com/bkggds/denrecorder/
  MainActivity.java     screens, settings, recordings list, dialogs
  PlayerActivity.java   built-in video player for the recordings
  ZoomPreview.java      pinch-zoom and pan preview for the trim dialog
  ScreenRecorder.java   MediaCodec + MediaMuxer pipeline
  RecorderService.java  foreground service, notification, toasts
  RotationLock.java     locks the screen rotation while recording
  QsTileService.java    Quick Settings tile
  CapturePromptActivity.java  transparent capture-consent trampoline
  CountdownOverlay.java  pre-recording 3-2-1 countdown overlay
  Island.java           Xiaomi Super Island (beta) notification extras
  ShizukuBridge.java    passive Shizuku status, permission requests and shell commands
  GameCleaner.java      background app cleaner and Do Not Disturb while recording
  Highlights.java       highlight marks storage for recordings
  ShadcnSwitch.java     animated shadcn-style switch widget
  PillShadowDrawable.java  shadow behind the floating bottom bar
  MaxHeightScrollView.java  height-capped scroll view for dialogs
  LocaleHelper.java     language switching (EN, AR, ZH, NL, FR, DE, HI, ID, IT, JA, KO, PL, PT, RU, ES, TH, TR, UK, VI)
libs/                   Shizuku API (Apache-2.0, RikkaW) for the beta feature
res/                    strings in 19 languages, icons, launcher icons
docs/                   icon and screenshots used by this README
release/                old APKs kept for reference
```

### Technical details

- Package: `com.bkggds.denrecorder`
- Version: `1.11.45` (versionCode 196)
- Size: 738,666 bytes (~721 KB)
- Minimum Android: 5.1 (API 22) · supported and tested from Android 8 (API 26) to Android 17 (API 37)
- Compile / target SDK: 37 (Android 17)
- ABIs: universal — pure Java, no native `.so` libraries (installs on 32-bit and 64-bit devices)
- Signing certificate: `CN=DenRecorder` (SHA-256 `20b88eccf79fa7c3ab71a6a5b0005ef53a196d5a12598619e04e1073793332fd`, v1 + v2 + v3 signatures)
- License: MIT

### License

MIT — do what you like, keep the credit.

Made with ♥ by BKggDs

---

## Tiếng Việt

DenRecorder quay toàn bộ màn hình (kèm âm thanh thiết bị, micrô, cả hai hoặc không âm thanh) bằng chính bộ mã hóa của Android. Ứng dụng viết bằng Java thuần trên Android framework nên APK rất nhẹ (khoảng 721 KB, đã gồm thư viện Shizuku cho tính năng đảo beta).

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.45/DenRecorder-1.11.45.apk"><img src="https://img.shields.io/badge/Tải%20APK-v1.11.45-ef4444?style=for-the-badge&logo=android&logoColor=white" alt="Tải DenRecorder 1.11.45 APK" /></a>
</p>

### Có gì mới trong 1.11.45

- **Dọn app nền khi quay** — hàng mới **Dọn app nền khi quay** trong Cài đặt → Ghi hình → Hiệu năng khi chơi game. Chọn các ứng dụng bên thứ ba cần dọn: **Đóng hẳn (Force-stop)** (khuyên dùng) đóng app ngay khi bắt đầu quay, còn **Đóng băng tạm (Suspend)** làm mờ app trong lúc quay rồi tự mở lại khi dừng. Tính năng chạy qua shell Shizuku; khi chưa có Shizuku app sẽ bỏ qua dọn nền và vẫn quay bình thường, nếu còn app bị đóng băng thì thẻ cảnh báo giúp mở khóa (kèm lệnh ADB dự phòng).
- **Không làm phiền khi quay** — công tắc tuỳ chọn tắt thông báo trong suốt lần quay và trả lại trạng thái Không làm phiền cũ khi dừng.
- **Gắn mốc highlight** — cờ nhỏ trên thanh nổi (và Super Island) gắn mốc khi đang quay. Trong trình phát, mốc hiện thành vạch hổ phách trên thanh kéo kèm mốc trước/sau, gắn mốc tại đây, đổi tên và xóa; danh sách Bản ghi hiện số mốc và bộ lọc **Có mốc**.
- **Nút Quay nằm giữa** — thanh điều hướng dưới giờ là Bản ghi | Quay | Cài đặt, và thao tác giữ-kéo quay nhanh chỉ cần kéo ngắn bằng nửa trước đây.

### Có gì mới trong 1.11.18

- **Vuốt chuyển tab** — thanh điều hướng dưới chạy theo ngón tay: vuốt trái/phải ngay trên trang hoặc trực tiếp trên thanh nổi bên dưới giữa Quay, Bản ghi và Cài đặt để các trang trượt mượt theo hướng vuốt (chạm cũng chuyển tab). Giữ thanh thì pill đang chọn nhấc lên (phóng 1.08 kèm bóng đổ sâu hơn); kéo ngang thì pill di chuyển cùng chiều với ngón tay qua các tab, mờ và giãn nhẹ khi di chuyển, icon và chữ chuyển màu mượt, rung nhẹ khi tới tab khác và có rubber-band nhẹ khi kéo quá tab đầu/cuối. Thả tay thì pill snap về tab gần nhất bằng lò xo (response 0.32, damping 0.78) và chuyển trang. Thanh tiêu đề giữ chiều cao cố định (chữ DenRecorder không bị thụt vào trong ở trang Quay) và các trang không còn hiện theo hiệu ứng trượt dọc, nên chuyển từ Quay sang Bản ghi không còn bị thụt xuống hay dựt dòng.
- **Sửa kéo quay nhanh** — giữ tab Quay rồi kéo sang phải hoạt động lại bình thường bên cạnh thao tác kéo pill: khi đã nhấn giữ, overlay nhận toàn bộ thao tác kéo và thanh dưới không cướp cử chỉ nữa. Lúc giữ, tab Quay cũng nảy lên đàn hồi và thẻ tiến trình bung lên kèm bóng sâu hơn, nghiêng và nhấc theo tay kéo rồi nảy nhẹ khi sẵn sàng thả.
- **Badge quyền** — hàng Quyền trong Cài đặt hiện badge ngay trước mũi tên: dạng `3/5` khi còn thiếu quyền, và badge xanh **Đã cấp** cùng dấu tích xanh khi đủ cả năm quyền (pin, Trung tâm điều khiển, micrô, thông báo, lớp phủ).
- **Quay một ứng dụng (Android 14+)** — bấm **Bắt đầu quay** mở thẳng hộp thoại quay màn hình của Android, nơi có cả tuỳ chọn toàn màn hình và một ứng dụng (không còn modal chọn phạm vi riêng hay nút riêng ở màn hình chính). Ứng dụng gửi yêu cầu để hộp thoại hệ thống mở sẵn ở toàn màn hình, và quay một ứng dụng không còn bị mờ “không được hỗ trợ”.
- **Hiệu ứng nút quay** — nút quay nảy đàn hồi, nhấc nhẹ lên, icon bung ra và chữ trượt vào, hai vòng sáng loé lan ra cùng một vệt sáng lướt qua kèm chút motion blur. Ô trạng thái bên trên giữ nguyên.

### Có gì mới trong 1.11.5

- **APK universal cho 32-bit và 64-bit** — DenRecorder không dùng mã native nào (không có thư viện `.so`), nên cùng một file APK cài được trên máy 32-bit (`armeabi-v7a`, `x86`) lẫn 64-bit (`arm64-v8a`, `x86_64`). Không cần phân biệt bản "arm64" với bản "universal": file này là cả hai.
- **Hỗ trợ Android 8 đến Android 17** — build và target bằng SDK Android 17 (API 37); cài và chạy trên Android 8 (API 26), 9, 10, 11, 12, 13, 14, 15, 16 và Android 17 (API 37), vẫn cài được trên Android 5.1–7.1 (API 22–25).
- **Bộ build linh hoạt** — `build.sh` tự chọn nền tảng Android 17 khi máy đã cài SDK, nếu không có thì dùng API 36.

### Có gì mới trong 1.11.4

- **Trình phát thiết kế lại** — trình phát trong app theo bố cục kiểu thư viện ảnh: thanh kính trên cùng (nút quay lại tròn, pill tên file và nút xoay), một pill kính ở giữa gồm lùi / phát-tạm dừng / tiến (nhảy ±10 giây), và đúng một hàng tiến trình ở dưới (thời gian hiện tại, thanh kéo, tổng thời gian), không còn thanh thứ hai. Điều khiển tự ẩn khi đang phát, chạm một lần để hiện lại, nhấn đúp bên trái/phải để lùi/tiến 10 giây, thanh trên né hẳn thanh trạng thái.
- **Thu phóng khung cắt** — chụm hai ngón (hoặc nhấn đúp) ngay trong khung xem trước khi cắt để phóng to tới 4× và kéo để di chuyển, dùng được cho cả video dọc lẫn ngang; chip nhỏ hiện mức zoom và chạm để đặt lại.
- **Thanh vẽ mới** — khi đang quay, thanh công cụ nổi là một pill kính than đậm gọn gàng: bút kèm chấm màu đang chọn, ô hình (chữ nhật ↔ tròn), tạm dừng, dừng, thùng rác, thêm công cụ và đóng. Khay màu gập gọn dưới mũi tên: 10 chấm màu, nút cầu vồng mở bảng chọn màu HSV tuỳ ý và 3 cỡ nét. Chọn màu xong là bút tự bật, chạm màn hình vẽ được ngay.
- **Giữ và kéo để quay nhanh** — giữ tab Quay rồi kéo sang phải để bắt đầu quay ngay; thẻ tiến trình hiện thao tác và có thể bỏ qua đếm ngược.
- **Cài đặt dạng lưới tab 2 × 3** — Chung, Chất lượng, Âm thanh, Vẽ, Shizuku và Thông tin thành lưới pill cùng bề rộng, công tắc chuyển động mượt hơn, pill tab đang chọn rõ hơn và tab Thông tin/Cập nhật gọn gàng hơn.
- **Cập nhật** — bản release GitHub được kiểm tra khi mở app và định kỳ mỗi vài giờ; khi Android cần quyền "cài ứng dụng không rõ nguồn gốc", app giải thích ngay trong hộp thoại của mình trước khi mở trang tải.

### Có gì mới trong 1.11.3

- **Nút Dừng ngay lập tức** — sau khi đồng ý hộp thoại quay màn hình của Android, nút chính đổi ngay sang **Dừng quay** (kể cả lúc đếm ngược và chuẩn bị) và thẻ hiện **Đang bắt đầu…**; bấm Dừng lúc đó sẽ huỷ gọn, không lưu video rỗng.
- **Sửa vùng quay** — bật Ưu tiên game không còn chặn chọn vùng một cách im lặng: chạm **Vùng quay** sẽ hiện thẻ **Tắt và chọn vùng**. Khung chọn vùng giờ mở chắc chắn dưới dạng foreground service, kể cả ngay sau khi cấp quyền hiển thị trên ứng dụng khác, và báo lỗi nếu không mở được.
- **Chặn thao tác khi đang bắt đầu** — cài đặt, hộp thoại quay nhanh và tự động bắt đầu bị chặn trong lúc đang bắt đầu hoặc đang quay để phiên thứ hai không cắt ngang phiên đầu.

### Tính năng

- **Đúng kích thước màn hình** — bản quay "Gốc" lưu đúng độ phân giải thật (ví dụ 1220 × 2712), không bị hạ xuống mốc chia hết cho 16. Có thể bật **khung 16:9** để đưa toàn bộ màn hình hoặc vùng chọn vào khung 16:9 kèm viền đen, không cắt hay kéo giãn.
- **Chọn chất lượng** — Gốc, 4K, 2K, Full HD, HD, SD, giữ đúng tỉ lệ màn hình.
- **15–50 Mbps**, **H.264 AVC** hoặc **H.265 HEVC**, tới **120 fps**.
- **Âm thanh** — âm thanh trong máy (Android 10 trở lên), micrô, **cả hai hoà vào một track**, hoặc không có; tần số 48 kHz hoặc 44.1 kHz. Nếu không lấy được micrô hoặc chưa cấp quyền, bản ghi vẫn giữ tiếng máy thay vì mất hết âm thanh.
- **Đếm ngược** — tùy chọn đếm 3-2-1 trước khi bắt đầu quay, không xuất hiện trong video đã lưu.
- **Nút Trung tâm điều khiển** — chạm để bắt đầu hoặc dừng mà không cần mở ứng dụng; Android vẫn hiện hộp thoại xác nhận quay màn hình mỗi phiên. Thông báo hiện trạng thái và nút điều khiển; toast báo lưu chỉ hiện sau khi MP4 hoàn tất. Nhấn giữ nút để mở ứng dụng.
- **Super Island của Xiaomi (beta, chỉ máy Xiaomi)** — thu gọn hiện biểu tượng nhỏ và đồng hồ đếm; khi mở rộng vẫn thấy thời gian chạy cùng nút tạm dừng/tiếp tục và dừng. Chỉ dùng được sau khi Xiaomi phê duyệt ứng dụng cho quyền Thông báo tập trung; Shizuku xin được quyền khi ROM định nghĩa quyền đó. DenRecorder không dùng root hay bơm chạm cho tính năng này.
- **Chế độ hiệu năng khi chơi game** — quay ở độ phân giải gốc 60 fps, tắt các lớp nổi của DenRecorder, giới hạn bitrate 30 Mbps và ưu tiên tài nguyên cho game.
- **Dọn app nền khi quay** — trong Hiệu năng khi chơi game, chọn app bên thứ ba cần dọn khi bắt đầu quay: Đóng hẳn (khuyên dùng) hoặc Đóng băng tạm (tự mở lại khi dừng quay, kèm cảnh báo còn app bị đóng băng và lệnh ADB dự phòng). App hệ thống, launcher, bàn phím, app nhắn tin dễ lỡ thông báo và app đang dùng VPN được bảo vệ. Dùng shell Shizuku khi có; chưa có Shizuku thì bỏ qua chứ không chặn quay.
- **Không làm phiền khi quay** — công tắc tuỳ chọn tắt thông báo trong lúc quay và trả lại trạng thái cũ khi dừng.
- **Gắn mốc highlight** — nút cờ trên thanh nổi và Super Island; vạch hổ phách trên thanh kéo của trình phát, mốc trước/sau, gắn tại thời điểm hiện tại, đổi tên và xóa; badge số mốc và bộ lọc **Có mốc** ở Bản ghi.
- **Màn Bản ghi** — video gom theo ngày (**Hôm nay**, **Hôm qua**, rồi tới ngày cụ thể) kèm số lượng và dung lượng, ảnh thu nhỏ khung hình đầu có độ dài, tìm kiếm, lọc, sáu kiểu sắp xếp, xem/chia sẻ/cắt/**đổi tên**/xóa, chọn nhiều để xóa.
- **Cắt bản ghi** — giữ một video rồi chọn **Cắt**: hai tay nắm chọn điểm đầu/cuối kèm khung hình xem trước có thể chụm hai ngón để phóng to (tới 4×) và kéo di chuyển, đoạn cắt lưu thành video mới không mã hoá lại; có thể tích để xoá bản gốc sau khi lưu xong.
- **Vẽ trên màn hình** — thanh kính nổi gọn gàng khi đang quay: bút chì kèm chấm màu đang chọn, hình chữ nhật hoặc khoanh tròn, 10 màu cùng bảng chọn màu HSV tuỳ ý, 3 cỡ nét trong khay gập được, tạm dừng/dừng, xoá và thêm công cụ ngay trên cùng thanh; nút nổi có thể tự mờ hoặc luôn hiện, chọn màu xong là bút tự bật.
- **Tạm dừng và tiếp tục** — một lần quay vẫn là một file, thời gian tạm dừng được cắt khỏi video và đồng hồ đếm dừng lại khi tạm dừng.
- **Màn hình luôn sáng khi quay** — màn hình được giữ sáng ở mức mờ suốt lúc quay.
- **Tắt màn hình khi đang quay** — chọn **Dừng và lưu** hoặc **Quay tiếp khi mở máy**.
- **Quay nhanh** — giữ tab Quay rồi kéo sang phải để bắt đầu quay ngay.
- **Cập nhật từ GitHub** — bản release mới nhất được đọc từ `Bkhangg/DenRecorder-APK` mỗi lần mở app và định kỳ mỗi vài giờ; bấm **Tải và cài** là app tải APK và chuyển thẳng cho trình cài đặt Android, kèm hộp thoại giải thích quyền cài ứng dụng không rõ nguồn gốc trước khi tải.
- **Cài đặt chia tab** — lưới 2 × 3 tab: Chung, Chất lượng, Âm thanh, Vẽ, Shizuku và Thông tin; các mục Super Island nằm trong tab Shizuku.
- **Trình phát sẵn trong app** — điều khiển kính kiểu thư viện ảnh: quay lại và tên file ở trên, lùi / phát-tạm dừng / tiến (±10 giây) ở giữa, đúng một hàng thời gian và thanh kéo ở dưới, nhấn đúp ±10 giây, điều khiển tự ẩn khi phát và nút xoay màn hình hoạt động cả khi điện thoại khoá xoay.
- **Quay một ứng dụng (Android 14+)** — bấm Bắt đầu quay mở hộp thoại của Android với cả toàn màn hình (mặc định) và một ứng dụng; không có modal riêng.
- **Quay một vùng màn hình** — khung nổi chọn vùng; chính bóng đó thành nút quay, giữ bóng để đổi khung.
- **Hướng khi ghi hình** — tự động, dọc hoặc ngang; khoá đúng hướng trong suốt lần quay rồi trả lại như cũ.
- **19 ngôn ngữ** — English đứng đầu, tên ngôn ngữ hiển thị bằng chính tiếng đó; giao diện sáng, tối hoặc theo hệ thống.
- **Giao diện kiểu Shadcn** — thanh điều hướng nổi vuốt qua lại mượt mà với pill trượt theo ngón tay, hiệu ứng trượt tab, phản hồi nhấn dạng lò xo, shadow nhẹ, bố cục ngang cân đối.
- **APK universal, 32-bit và 64-bit** — APK viết bằng Java thuần, không có thư viện native `.so`, nên chỉ một file cài được trên cả máy 32-bit (`armeabi-v7a`, `x86`) lẫn 64-bit (`arm64-v8a`, `x86_64`).
- **Android 8 đến Android 17** — build và target bằng SDK Android 17 (API 37); cài và chạy được từ Android 8 (API 26) đến Android 17 (API 37), vẫn hỗ trợ Android 5.1–7.1 (API 22–25).

### Cài đặt

1. Bấm badge **Tải APK v1.11.45** ở trên, hoặc tải `DenRecorder-1.11.45.apk` ở mục [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases/latest).
2. Mở file trên điện thoại và cho phép cài đặt từ nguồn đó nếu được hỏi.
3. Mở DenRecorder, cấp quyền khi được hỏi, có thể thêm nút vào Trung tâm điều khiển.

**SHA-256:** `c20a282f07c832225e672bb6e1ddd54e706eeb1380e66290c98d07947a7c41b7`

### Quyền ứng dụng

| Quyền | Dùng để |
| --- | --- |
| Quay màn hình (Android hỏi) | ghi lại màn hình |
| Micrô | chỉ khi chọn micrô làm nguồn âm thanh |
| Thông báo | thông báo "đang quay", Android 13 trở lên |
| Bộ nhớ (Android 9 trở xuống) | ghi file MP4 vào thư mục đã chọn |
| Bỏ tối ưu pin (tùy chọn) | giúp quay dài và nút Trung tâm điều khiển ổn định |
| Sửa cài đặt hệ thống (tùy chọn) | chỉ khi chọn khóa hướng ghi hình, để khóa màn hình trong lúc quay |
| Truy cập Không làm phiền (tùy chọn, Android hỏi khi bật "Không làm phiền khi quay") | tắt thông báo trong lúc quay và trả lại trạng thái cũ khi dừng |

### Tự build

Cần JDK 17+, Android SDK build-tools (`aapt2`, `d8`, `apksigner`) và `platforms/android-37.0/android.jar` (API 37 — Android 17; API 36 cũng chạy được). Không cần Gradle.

```bash
export ANDROID_HOME=$HOME/android-sdk
./build.sh            # tạo build/DenRecorder-1.11.45.apk
```

`app.properties` chứa `versionCode`, `versionName`, `minSdk`.

### Thông tin kỹ thuật

- Package: `com.bkggds.denrecorder`
- Phiên bản: `1.11.45` (versionCode 196)
- Dung lượng: 738.666 bytes (~721 KB)
- Yêu cầu: Android 5.1 trở lên (minSdk 22) · hỗ trợ từ Android 8 (API 26) đến Android 17 (API 37)
- Compile / target SDK: 37 (Android 17)
- ABI: universal — Java thuần, không có thư viện native `.so` (cài được trên máy 32-bit lẫn 64-bit)
- Chứng thư ký: `CN=DenRecorder` (SHA-256 `20b88eccf79fa7c3ab71a6a5b0005ef53a196d5a12598619e04e1073793332fd`, chữ ký v1 + v2 + v3)
- Giấy phép: MIT

### Từ khoá / Keywords

Android screen recorder · screen recorder APK · record screen with audio · full screen recorder · area screen recorder · no root screen recorder · H.264 recorder · H.265 HEVC screen recorder · 120 fps screen recorder · Xiaomi Super Island screen recorder · HyperOS screen recorder · lightweight screen recorder · free screen recorder no ads · open source Android screen recorder · quay màn hình Android · ứng dụng quay màn hình · tải APK quay màn hình · quay màn hình có tiếng · quay màn hình không cần root · quay màn hình Xiaomi · DenRecorder

### Giấy phép

MIT — dùng thoải mái, giữ dòng ghi công.

Made with ♥ by BKggDs
