<p align="center">
  <img src="docs/icon.png" width="96" alt="DenRecorder icon" />
</p>

<h1 align="center">DenRecorder — Android Screen Recorder</h1>

<p align="center"><strong>DenRecorder is a free, lightweight Android screen recorder APK — record the screen with internal audio or microphone, H.264/H.265 up to 120 fps, no root, no ads, no tracking.</strong><br />
<strong>DenRecorder là ứng dụng quay màn hình Android miễn phí, nhỏ gọn — quay màn hình kèm âm thanh máy hoặc micrô, H.264/H.265 tới 120 fps, không cần root, không quảng cáo, không theo dõi.</strong></p>

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/latest"><img src="https://img.shields.io/github/v/release/Bkhangg/DenRecorder-APK?style=for-the-badge&label=Latest%20release&color=18181b" alt="Latest release" /></a>
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.2/DenRecorder-1.11.2.apk"><img src="https://img.shields.io/badge/Download-APK%20v1.11.2-ef4444?style=for-the-badge&logo=android&logoColor=white" alt="Download DenRecorder 1.11.2 APK" /></a>
  <img src="https://img.shields.io/badge/Android-5.1%20–%2016-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Android 5.1 to 16" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-71717a?style=for-the-badge" alt="MIT License" /></a>
</p>

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.2/DenRecorder-1.11.2.apk"><strong>⬇️ Download APK v1.11.2</strong></a>
  ·
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/latest"><strong>All releases</strong></a>
</p>

🇬🇧 English · [🇻🇳 Tiếng Việt](#tiếng-việt)

<table>
  <tr>
    <td align="center"><a href="docs/screenshots/home-light.jpg"><img src="docs/screenshots/home-light.jpg" width="165" alt="Home screen (light theme)" /></a></td>
    <td align="center"><a href="docs/screenshots/recordings.jpg"><img src="docs/screenshots/recordings.jpg" width="165" alt="Recordings, grouped by day" /></a></td>
    <td align="center"><a href="docs/screenshots/settings-light.jpg"><img src="docs/screenshots/settings-light.jpg" width="165" alt="Settings in tabs (light theme)" /></a></td>
    <td align="center"><a href="docs/screenshots/settings-dark.jpg"><img src="docs/screenshots/settings-dark.jpg" width="165" alt="Settings in tabs (dark theme)" /></a></td>
    <td align="center"><a href="docs/screenshots/home-dark.jpg"><img src="docs/screenshots/home-dark.jpg" width="165" alt="Home screen (dark theme)" /></a></td>
  </tr>
</table>

---

## English

DenRecorder is a lightweight, free Android screen recorder and screen capture APK for Android 5.1 (API 22) through Android 16 (API 36). It records the whole screen or a selected area with the device audio, the microphone, both mixed together or no sound, straight from Android's own hardware MediaCodec encoders. It is written in plain Java against the Android framework, so the APK stays small (about 607 KB, including the Shizuku client behind the beta Xiaomi Super Island feature). No root, no ads and no tracking.

### What's new in 1.11.2

- **Interface size** — a new **Interface size** row in Settings (70%–130%, step 10%) scales text, buttons, spacing and switches across the whole app, and returns to the Settings tab after resizing.
- **Collapsible settings notes** — settings notes start folded when the app opens; tap an option row or its note to expand or collapse the description.
- **Separate Permissions card** — Microphone, Notifications, Display over other apps, battery optimization and the Quick Settings tile live in their own collapsible **Permissions** card in General settings, folded by default. Granted permissions show a small gray badge instead of colouring the whole row; the Modify system settings row was removed.
- **Quick Settings tile check** — tapping **Quick Settings tile** reads the phone's real tile list: if the tile is there it says so, if it went missing you can add or re-add it right away.
- **Landscape fixes** — landscape uses wider balanced content, a wider bottom bar and tighter spacing with proper cutout insets on both sides.
- **Start button always visible** — fixed a case where the Start button could disappear after stopping a recording or recreating the screen while recording.
- **Cleaner header** — removed the redundant settings shortcut from the top-right corner; Settings stays in the bottom bar.

### What's new in 1.11.0

- **Super Island (Xiaomi beta)** — the expanded island now shows the running time under the app name (`DenRecorder · 00:12`), with redesigned rounded pause/stop icons. A new **Test island** row in Settings previews the entry for 30 seconds with a live timer and working pause/resume/stop buttons, without starting a recording.
- **Countdown before recording** — an optional 3-2-1 monochrome countdown appears over the screen before capture starts.
- **16:9 frame option** — keep the screen's original shape, or fit all of the content inside a 16:9 frame with black bars (never cropped or stretched).
- **Audio sample rate** — choose 48 kHz (default) or 44.1 kHz.
- **Super Island permission flow** — Shizuku can now request and report the Focus Notification permission from inside the app.
- **Settings and UI refresh** — settings reorganised into General, Capture, Audio, Drawing, Shizuku and About; shadcn-style switches; animated bottom-nav pill; larger, higher bottom bar; a larger, springier Start button with ripple and no delay; subtle shadows on cards, dialogs and buttons; balanced landscape layout with proper insets; tidier small-screen dialogs.

### Features

- **Exact screen size** — a native recording is saved at the real screen resolution (for example 1220 × 2712), not scaled down to the encoder's 16-pixel grid. Optional **16:9 frame** fits the whole screen or a chosen area with black bars, never cropping or stretching.
- **Quality presets** — Native, 4K, 2K, Full HD, HD and SD, keeping the screen's aspect ratio. Videos stay inside what phone decoders handle (3840 px on the long side, H.264 level 5.1 frame size), so a 4K recording plays in every gallery and player.
- **15–50 Mbps** variable bitrate, **H.264 AVC** or **H.265 HEVC**, up to **120 fps**.
- **Audio** — internal device audio (Android 10+), the microphone, **both mixed into one track**, or silent; 48 kHz or 44.1 kHz. If the microphone is unavailable or not allowed, the recording keeps the device sound instead of losing all audio.
- **Countdown** — optional 3-2-1 countdown before recording starts, hidden from the saved video.
- **Quick Settings tile** — tap to start or stop without opening the app; Android's screen-capture consent appears for each new session. The recording notification shows status and controls; a saved toast appears after the MP4 is finalized. Press and hold the tile to open the app.
- **Xiaomi Super Island (beta, Xiaomi only)** — the island shows a small icon and timer; the expanded view keeps the running time visible next to pause/resume and stop. Available only after Xiaomi approves this app for Focus Notifications. Shizuku can request the permission when the ROM defines it; DenRecorder never uses root or touch injection for this feature.
- **Game performance mode** — captures the native screen at 60 fps, disables DenRecorder's floating overlays, caps bitrate at 30 Mbps and asks the hardware encoder to treat recording as best effort so the foreground game gets priority.
- **Recordings screen** — videos grouped by day (**Today**, **Yesterday**, then the date) with a count and size for each day, first-frame thumbnails with length, search, filters, six sort orders, play/share/trim/**rename**/delete, and multi-select delete.
- **Trim a recording** — long-press a video and pick **Trim**: two handles choose start and end with live frame previews, and the cut is saved as a new video without re-encoding. A tick deletes the original once the cut is safely saved.
- **Draw on screen** — floating tools while recording: pencil, rectangle or circle drawn straight onto the screen, 12 colours, four stroke sizes, pause/stop from the same bar, and a button that can fade or stay in sight.
- **Pause and resume** — one recording stays one file; paused time is cut out of the video and the timer stops while paused.
- **The screen stays awake** — dimmed screen stays on for as long as a recording runs.
- **Screen off while recording** — choose **Stop and save** or **Record again when the screen is back**.
- **Updates from GitHub** — the newest release is read from `Bkhangg/DenRecorder-APK` when the app opens; **Download and install** fetches the APK and hands it to Android's installer.
- **Settings in tabs** — General, Capture, Audio, Drawing, Shizuku and About, with the optional Xiaomi Super Island rows in Shizuku.
- **Built-in player** — play/pause, seek, double-tap ±10 s and a rotate button that works even when rotation is locked.
- **Record a part of the screen** — a floating frame picks the area; the same ball then starts/stops and can be held to change the frame.
- **Recording rotation** — automatic, portrait or landscape, locked for the whole recording and restored afterwards.
- **19 languages** — English first, each language listed by its native name; light, dark and system themes.
- **Shadcn-style UI** — floating bottom bar, animated tab slider, spring press feedback, subtle shadows, balanced landscape layout.
- **Android 5.1 (SDK 22) to Android 16 (SDK 36).**

### Install

1. Tap the **Download APK v1.11.2** badge above, or download `DenRecorder-1.11.2.apk` from [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases/latest).
2. Open it on the phone and allow installing apps from that source if asked.
3. Open DenRecorder, allow the permissions it asks for, and optionally let it add the Quick Settings tile.

**SHA-256:** `c915bd35c7b5bd82afcf4142f809caa6bafce538308791b68703ffefe9b2fe8c`

### Permissions

| Permission | Why |
| --- | --- |
| Screen capture (asked by Android) | to record the display |
| Microphone | only if you pick the microphone as audio source |
| Notifications | the ongoing "recording" notification, Android 13+ |
| Storage (Android 9 and older) | to write the MP4 into the folder you picked |
| Ignore battery optimizations (optional) | keeps long recordings and the tile reliable |
| Modify system settings (optional) | only if you pick a fixed recording rotation, so the screen can be locked while it records |

### Build from source

Requirements: a JDK 17+, Android SDK build-tools (`aapt2`, `d8`, `apksigner`) and `platforms/android-36/android.jar`. Gradle is not needed.

```bash
export ANDROID_HOME=$HOME/android-sdk   # folder with android-36/android.jar and build-tools
./build.sh                              # writes build/DenRecorder-1.11.2.apk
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
  ScreenRecorder.java   MediaCodec + MediaMuxer pipeline
  RecorderService.java  foreground service, notification, toasts
  RotationLock.java     locks the screen rotation while recording
  QsTileService.java    Quick Settings tile
  CapturePromptActivity.java  transparent capture-consent trampoline
  CountdownOverlay.java  pre-recording 3-2-1 countdown overlay
  Island.java           Xiaomi Super Island (beta) notification extras
  ShizukuBridge.java    passive Shizuku status and permission requests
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
- Version: `1.11.2` (versionCode 141)
- Size: 622,014 bytes (~607 KB)
- Minimum Android: 5.1 (API 22), target SDK 36
- Signing certificate: `CN=DenRecorder` (SHA-256 `20b88eccf79fa7c3ab71a6a5b0005ef53a196d5a12598619e04e1073793332fd`, v1 + v2 + v3 signatures)
- License: MIT

### License

MIT — do what you like, keep the credit.

Made with ♥ by BKggDs

---

## Tiếng Việt

DenRecorder quay toàn bộ màn hình (kèm âm thanh thiết bị, micrô, cả hai hoặc không âm thanh) bằng chính bộ mã hóa của Android. Ứng dụng viết bằng Java thuần trên Android framework nên APK rất nhẹ (khoảng 607 KB, đã gồm thư viện Shizuku cho tính năng đảo beta).

<p align="center">
  <a href="https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.11.2/DenRecorder-1.11.2.apk"><img src="https://img.shields.io/badge/Tải%20APK-v1.11.2-ef4444?style=for-the-badge&logo=android&logoColor=white" alt="Tải DenRecorder 1.11.2 APK" /></a>
</p>

### Có gì mới trong 1.11.2

- **Cỡ giao diện** — hàng **Cỡ giao diện** mới trong Cài đặt (70%–130%, bước 10%) thu phóng chữ, nút, khoảng cách và công tắc trên toàn ứng dụng, sau khi đổi vẫn ở lại tab Cài đặt.
- **Thu gọn phần lưu ý trong Cài đặt** — phần lưu ý bắt đầu thu gọn khi mở app; chạm vào hàng tùy chọn hoặc phần lưu ý để mở rộng hoặc thu gọn mô tả.
- **Thẻ Quyền riêng** — Micrô, Thông báo, Hiển thị trên ứng dụng khác, tối ưu pin và Nút quay nhanh nằm trong thẻ **Quyền** riêng ở mục Chung, mặc định thu gọn. Quyền đã cấp chỉ hiện badge nhỏ màu xám thay vì tô màu cả hàng; đã bỏ hàng Sửa cài đặt hệ thống.
- **Kiểm tra nút quay nhanh** — khi chạm **Nút quay nhanh**, ứng dụng đọc danh sách nút thật trên máy; nếu đã có sẽ báo đã có, nếu mất thì thêm/cấp lại ngay tại đó.
- **Sửa bố cục ngang** — màn hình ngang dùng nội dung rộng và cân đối hơn, thanh dưới rộng hơn, khoảng cách gọn hơn và chừa đúng vùng tai thỏ hai bên.
- **Nút Bắt đầu luôn hiện** — sửa lỗi nút Bắt đầu quay có thể biến mất sau khi dừng quay hoặc khi màn hình được tạo lại lúc đang quay.
- **Gọn thanh trên** — bỏ icon cài đặt thừa ở góc trên bên phải; vào Cài đặt bằng thanh dưới.

### Có gì mới trong 1.11.0

- **Super Island (Xiaomi beta)** — khi mở rộng, đảo hiện thời gian đang chạy ngay dưới tên ứng dụng (`DenRecorder · 00:12`), icon tạm dừng/dừng bo tròn mới. Cài đặt có thêm hàng **Thử đảo**: xem trước đảo 30 giây với đồng hồ chạy thật và nút tạm dừng/tiếp tục/dừng hoạt động ngay, không cần bắt đầu quay.
- **Đếm ngược trước khi quay** — tùy chọn 3-2-1 đơn sắc hiện trên màn hình trước khi bắt đầu ghi.
- **Tùy chọn khung 16:9** — giữ đúng tỉ lệ màn hình gốc, hoặc đưa toàn bộ nội dung vào khung 16:9 có viền đen (không cắt, không kéo giãn).
- **Tần số lấy mẫu âm thanh** — chọn 48 kHz (mặc định) hoặc 44.1 kHz.
- **Cấp quyền Super Island qua Shizuku** — Shizuku có thể xin và báo trạng thái quyền Thông báo tập trung ngay trong ứng dụng.
- **Làm mới Cài đặt và giao diện** — Cài đặt chia thành Chung, Chất lượng, Âm thanh, Vẽ, Shizuku và Thông tin; công tắc kiểu shadcn; thanh điều hướng dưới có hiệu ứng trượt, to hơn và cao hơn; nút Bắt đầu quay có ripple và hiệu ứng nhấn mượt, không trễ; shadow nhẹ cho card, hộp thoại và nút; bố cục ngang cân đối theo vùng an toàn; hộp thoại gọn hơn trên màn nhỏ.

### Tính năng

- **Đúng kích thước màn hình** — bản quay "Gốc" lưu đúng độ phân giải thật (ví dụ 1220 × 2712), không bị hạ xuống mốc chia hết cho 16. Có thể bật **khung 16:9** để đưa toàn bộ màn hình hoặc vùng chọn vào khung 16:9 kèm viền đen, không cắt hay kéo giãn.
- **Chọn chất lượng** — Gốc, 4K, 2K, Full HD, HD, SD, giữ đúng tỉ lệ màn hình.
- **15–50 Mbps**, **H.264 AVC** hoặc **H.265 HEVC**, tới **120 fps**.
- **Âm thanh** — âm thanh trong máy (Android 10 trở lên), micrô, **cả hai hoà vào một track**, hoặc không có; tần số 48 kHz hoặc 44.1 kHz. Nếu không lấy được micrô hoặc chưa cấp quyền, bản ghi vẫn giữ tiếng máy thay vì mất hết âm thanh.
- **Đếm ngược** — tùy chọn đếm 3-2-1 trước khi bắt đầu quay, không xuất hiện trong video đã lưu.
- **Nút Trung tâm điều khiển** — chạm để bắt đầu hoặc dừng mà không cần mở ứng dụng; Android vẫn hiện hộp thoại xác nhận quay màn hình mỗi phiên. Thông báo hiện trạng thái và nút điều khiển; toast báo lưu chỉ hiện sau khi MP4 hoàn tất. Nhấn giữ nút để mở ứng dụng.
- **Super Island của Xiaomi (beta, chỉ máy Xiaomi)** — thu gọn hiện biểu tượng nhỏ và đồng hồ đếm; khi mở rộng vẫn thấy thời gian chạy cùng nút tạm dừng/tiếp tục và dừng. Chỉ dùng được sau khi Xiaomi phê duyệt ứng dụng cho quyền Thông báo tập trung; Shizuku xin được quyền khi ROM định nghĩa quyền đó. DenRecorder không dùng root hay bơm chạm cho tính năng này.
- **Chế độ hiệu năng khi chơi game** — quay ở độ phân giải gốc 60 fps, tắt các lớp nổi của DenRecorder, giới hạn bitrate 30 Mbps và ưu tiên tài nguyên cho game.
- **Màn Bản ghi** — video gom theo ngày (**Hôm nay**, **Hôm qua**, rồi tới ngày cụ thể) kèm số lượng và dung lượng, ảnh thu nhỏ khung hình đầu có độ dài, tìm kiếm, lọc, sáu kiểu sắp xếp, xem/chia sẻ/cắt/**đổi tên**/xóa, chọn nhiều để xóa.
- **Cắt bản ghi** — giữ một video rồi chọn **Cắt**: hai tay nắm chọn điểm đầu/cuối kèm khung hình xem trước, đoạn cắt lưu thành video mới không mã hoá lại; có thể tích để xoá bản gốc sau khi lưu xong.
- **Vẽ trên màn hình** — nút nổi khi đang quay: bút chì, hình chữ nhật hoặc khoanh tròn, 12 màu, 4 cỡ nét, tạm dừng/dừng ngay trên thanh vẽ; nút nổi có thể tự mờ hoặc luôn hiện.
- **Tạm dừng và tiếp tục** — một lần quay vẫn là một file, thời gian tạm dừng được cắt khỏi video và đồng hồ đếm dừng lại khi tạm dừng.
- **Màn hình luôn sáng khi quay** — màn hình được giữ sáng ở mức mờ suốt lúc quay.
- **Tắt màn hình khi đang quay** — chọn **Dừng và lưu** hoặc **Quay tiếp khi mở máy**.
- **Cập nhật từ GitHub** — mỗi lần mở app, bản release mới nhất được đọc từ `Bkhangg/DenRecorder-APK`; bấm **Tải và cài** là app tải APK và chuyển thẳng cho trình cài đặt Android.
- **Cài đặt chia tab** — Chung, Chất lượng, Âm thanh, Vẽ, Shizuku và Thông tin; các mục Super Island nằm trong tab Shizuku.
- **Trình phát sẵn trong app** — phát/tạm dừng, tua, nhấn đúp ±10 giây và nút xoay màn hình hoạt động cả khi điện thoại khoá xoay.
- **Quay một vùng màn hình** — khung nổi chọn vùng; chính bóng đó thành nút quay, giữ bóng để đổi khung.
- **Hướng khi ghi hình** — tự động, dọc hoặc ngang; khoá đúng hướng trong suốt lần quay rồi trả lại như cũ.
- **19 ngôn ngữ** — English đứng đầu, tên ngôn ngữ hiển thị bằng chính tiếng đó; giao diện sáng, tối hoặc theo hệ thống.
- **Giao diện kiểu Shadcn** — thanh điều hướng nổi, hiệu ứng trượt tab, phản hồi nhấn dạng lò xo, shadow nhẹ, bố cục ngang cân đối.
- **Chạy trên Android 5.1 (SDK 22) đến Android 16 (SDK 36).**

### Cài đặt

1. Bấm badge **Tải APK v1.11.2** ở trên, hoặc tải `DenRecorder-1.11.2.apk` ở mục [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases/latest).
2. Mở file trên điện thoại và cho phép cài đặt từ nguồn đó nếu được hỏi.
3. Mở DenRecorder, cấp quyền khi được hỏi, có thể thêm nút vào Trung tâm điều khiển.

**SHA-256:** `c915bd35c7b5bd82afcf4142f809caa6bafce538308791b68703ffefe9b2fe8c`

### Quyền ứng dụng

| Quyền | Dùng để |
| --- | --- |
| Quay màn hình (Android hỏi) | ghi lại màn hình |
| Micrô | chỉ khi chọn micrô làm nguồn âm thanh |
| Thông báo | thông báo "đang quay", Android 13 trở lên |
| Bộ nhớ (Android 9 trở xuống) | ghi file MP4 vào thư mục đã chọn |
| Bỏ tối ưu pin (tùy chọn) | giúp quay dài và nút Trung tâm điều khiển ổn định |
| Sửa cài đặt hệ thống (tùy chọn) | chỉ khi chọn khóa hướng ghi hình, để khóa màn hình trong lúc quay |

### Tự build

Cần JDK 17+, Android SDK build-tools (`aapt2`, `d8`, `apksigner`) và `platforms/android-36/android.jar`. Không cần Gradle.

```bash
export ANDROID_HOME=$HOME/android-sdk
./build.sh            # tạo build/DenRecorder-1.11.2.apk
```

`app.properties` chứa `versionCode`, `versionName`, `minSdk`.

### Thông tin kỹ thuật

- Package: `com.bkggds.denrecorder`
- Phiên bản: `1.11.2` (versionCode 141)
- Dung lượng: 622.014 bytes (~607 KB)
- Yêu cầu: Android 5.1 trở lên (minSdk 22), targetSdk 36
- Chứng thư ký: `CN=DenRecorder` (SHA-256 `20b88eccf79fa7c3ab71a6a5b0005ef53a196d5a12598619e04e1073793332fd`, chữ ký v1 + v2 + v3)
- Giấy phép: MIT

### Từ khoá / Keywords

Android screen recorder · screen recorder APK · record screen with audio · full screen recorder · area screen recorder · no root screen recorder · H.264 recorder · H.265 HEVC screen recorder · 120 fps screen recorder · Xiaomi Super Island screen recorder · HyperOS screen recorder · lightweight screen recorder · free screen recorder no ads · open source Android screen recorder · quay màn hình Android · ứng dụng quay màn hình · tải APK quay màn hình · quay màn hình có tiếng · quay màn hình không cần root · quay màn hình Xiaomi · DenRecorder

### Giấy phép

MIT — dùng thoải mái, giữ dòng ghi công.

Made with ♥ by BKggDs
