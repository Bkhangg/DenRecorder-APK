<p align="center">
  <img src="icon.png" width="120" height="120" alt="Biểu tượng ứng dụng DenRecorder" />
</p>

<h1 align="center">DenRecorder 1.10.30</h1>

<p align="center"><strong>Máy quay màn hình nhỏ gọn cho Android — quay nhanh, cắt video ngay trong app.</strong></p>

**[⬇️ Tải APK mới nhất](https://github.com/Bkhangg/DenRecorder-APK/releases/latest)** · **[Tải DenRecorder-1.10.30.apk](https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.10.30/DenRecorder-1.10.30.apk)**

🇻🇳 Tiếng Việt · [🇬🇧 English](#english)

---

## Giới thiệu

**DenRecorder** là ứng dụng quay màn hình Android được viết bằng Java thuần, dùng bộ mã hóa phần cứng của máy (MediaCodec/MediaMuxer). App cho phép quay toàn bộ màn hình hoặc chỉ một vùng được chọn, thu âm thanh trong máy hoặc micrô, vẽ trực tiếp lên màn hình khi quay, rồi xem lại, tìm kiếm và cắt video ngay trong ứng dụng. Toàn bộ APK chỉ nặng khoảng **583 KB**.

## Chức năng của bản 1.10.30

### Quay màn hình

- Quay **toàn bộ màn hình** hoặc **một vùng được chọn**: bật khung chọn vùng nổi, kéo khung đến khu vực muốn quay rồi lưu. Một nút nổi nhỏ ngoài vùng quay dùng để bắt đầu/dừng quay (chạm để quay, giữ để đổi khung).
- Bắt đầu quay từ trong app hoặc từ ô **Cài đặt nhanh (Quick Settings tile)** mà không cần mở app.
- **Tạm dừng / tiếp tục** phiên quay.
- **Chọn hướng màn hình:** tự động, dọc hoặc ngang; có tùy chọn **khóa hướng xoay** trong lúc quay (cần quyền "Sửa cài đặt hệ thống", và tự trả lại cài đặt xoay cũ khi dừng).
- **Xử lý khi màn hình tắt:** chọn *Dừng và lưu* hoặc *Quay lại khi màn hình bật* (lưu bản ghi hiện tại rồi tự bắt đầu bản mới khi mở khóa máy).
- **Chế độ ưu tiên chơi game (Game priority):** quay toàn màn hình ở độ phân giải gốc, 60 fps, giới hạn bitrate 30 Mbps và yêu cầu encoder nhường tài nguyên cho game; tự tắt chọn vùng quay khi bật.
- **Bảo vệ dung lượng:** kiểm tra dung lượng trống trước khi quay và tự dừng/lưu nếu bộ nhớ gần đầy.
- Lưu video vào **thư viện MediaStore** để video xuất hiện trong ứng dụng Thư viện của máy.

### Chất lượng video & âm thanh

- **Độ phân giải:** SD, HD, Full HD, 2K, 4K, độ phân giải gốc của màn hình hoặc kích thước tùy chỉnh (tùy bộ mã hóa của máy hỗ trợ).
- **Tốc độ khung hình:** tới **120 fps**.
- **Bitrate:** chọn mức Mbps theo dải encoder hỗ trợ (chế độ chơi game giới hạn 30 Mbps).
- **Codec:** H.264/AVC (tương thích rộng) hoặc H.265/HEVC (file nhỏ hơn).
- **Nguồn âm thanh:** âm thanh trong máy (Android 10 trở lên), micrô, cả hai hoặc không có âm thanh. Nếu micrô bị từ chối quyền, app tự quay tiếp không tiếng hoặc chỉ giữ âm thanh trong máy.
- Không thể đổi chất lượng giữa lúc đang quay.

### Vẽ khi quay

- Thanh công cụ vẽ nổi với **bút chì, hình tròn, hình chữ nhật**, nút **xóa nét vẽ**, **ẩn thanh vẽ** và nút dừng quay.
- **12 màu vẽ:** đen, trắng, đỏ, hồng, cam, vàng hổ phách, xanh lá, xanh ngọc, xanh da trời, xanh dương, tím, hồng đào.
- **4 cỡ nét:** nhỏ, vừa, lớn, rất lớn.
- Chế độ hiển thị thanh vẽ: **luôn hiện** hoặc **mờ đi khi không chạm**.
- Khi quay toàn màn hình, nút vẽ nằm trong video; khi quay vùng chọn, nút vẽ tự né ra ngoài phần được quay.

### Quản lý bản ghi

- Danh sách video **gom theo ngày** (*Hôm nay*, *Hôm qua*), có tìm kiếm theo tên và **sắp xếp** theo: mới nhất, cũ nhất, lớn nhất, nhỏ nhất, dài nhất, ngắn nhất.
- **Bộ lọc nhanh:** tất cả video, 7 ngày qua, 30 ngày qua, hoặc duyệt theo thư mục.
- Xem lại video bằng trình phát tích hợp; **giữ** một video để mở menu **xem, chia sẻ, đổi tên, xóa**.
- **Chọn nhiều video** để xóa cùng lúc (có xác nhận trước khi xóa vĩnh viễn).
- Chọn **nơi lưu video**: mặc định `Movies/My recordings`, có thể chọn thư mục khác trên bộ nhớ trong hoặc nhập tên thư mục tùy chỉnh (chưa hỗ trợ thẻ nhớ rời và lưu trữ đám mây).

### Trình phát & cắt video

- Trình phát trong app: **phát/tạm dừng**, tua lùi **« 10 giây**, tua tới **10 giây »**, nút **xoay màn hình**, thanh tiến trình và hiển thị vị trí đang phát.
- **Cắt video kiểu trình dựng phim:** dải hình thu nhỏ (filmstrip) với **hai tay nắm kéo trực tiếp**, chạm vào dải để xem trước khung hình tại vị trí chọn, phát thử đúng đoạn sẽ lưu và hiển thị thời lượng đoạn cắt.
- Lưu đoạn cắt thành file mới (đuôi ` (trim).mp4`); **giữ nguyên bản gốc**, kèm tùy chọn **xóa bản gốc sau khi lưu**. Điểm bắt đầu cắt được làm tròn về keyframe gần nhất nên có thể dài hơn tối đa khoảng 1 giây.

### Giao diện & tiện ích

- **Giao diện:** Sáng, Tối hoặc Theo hệ thống; thanh điều hướng nổi gồm 3 mục **Quay – Bản ghi – Cài đặt**.
- **19 ngôn ngữ:** tiếng Anh (mặc định), Việt, Ả Rập, Đức, Tây Ban Nha, Pháp, Hindi, Indonesia, Ý, Nhật, Hàn, Hà Lan, Ba Lan, Bồ Đào Nha, Nga, Thái, Thổ Nhĩ Kỳ, Ukraina, Trung.
- **Thông báo:** thông báo đang quay kèm nút tạm dừng/tiếp tục/dừng và thông báo "Đã lưu bản ghi" kèm đường dẫn.
- **Tối ưu pin:** nhắc đặt chế độ pin *Không hạn chế (Unrestricted)* để quay nền ổn định và ô Cài đặt nhanh khởi động tức thì.
- **Kiểm tra cập nhật trong app:** khi mở app sẽ hỏi GitHub xem có bản mới không; tải và mở trình cài đặt Android ngay trong app (cần quyền "Cài đặt ứng dụng không rõ nguồn gốc").
- **Super Island (beta, chỉ điện thoại Xiaomi HyperOS):** hiển thị biểu tượng và thời gian quay trên Super Island, chạm để tạm dừng/dừng; cần cài **Shizuku** một lần để cấp quyền và cần Xiaomi duyệt quyền *Focus Notification*. Có nút kiểm tra và tùy chọn *Luôn hiện* / *Ẩn*. Đây là tính năng không bắt buộc.

## Thông tin APK

| Mục | Giá trị |
| --- | --- |
| Tên ứng dụng | DenRecorder |
| Package | `com.bkggds.denrecorder` |
| Phiên bản | **1.10.30** (versionCode 90) |
| Dung lượng | 597.438 bytes (~583 KB) |
| Yêu cầu | Android 5.1 trở lên (minSdk 22, targetSdk 36) |
| Ký APK | 1 chứng thư (`CN=DenRecorder`), lược đồ chữ ký v1 + v2 + v3 |
| SHA-256 chứng thư | `20b88eccf79fa7c3ab71a6a5b0005ef53a196d5a12598619e04e1073793332fd` |
| SHA-256 APK | `75444a2024056cc27a6304d1b3ce6e1703f7dc9bec3b28f58c6d38eb9d324180` |
| Thành phần | 1 Activity chính, trình phát, màn hình xin quyền chụp màn hình; dịch vụ ghi hình, vẽ nổi, chọn vùng; Quick Settings tile; nhà cung cấp cập nhật; tích hợp Shizuku |
| Thư viện ngoài | Chỉ Shizuku API/AIDL (cho Super Island beta) |
| Giấy phép | MIT |

## Hướng dẫn cài đặt

1. Tải **`DenRecorder-1.10.30.apk`** tại mục [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases) hoặc bấm nút tải phía trên.
2. Mở file APK vừa tải. Nếu Android hỏi, bật **Cài đặt ứng dụng không rõ nguồn gốc** cho trình duyệt / ứng dụng quản lý tệp rồi quay lại.
3. Bấm **Cài đặt**. Nếu máy đã có bản ký bằng khóa khác, hãy gỡ bản cũ trước.
4. Mở **DenRecorder** và cấp quyền Thông báo nếu được hỏi.

**Kiểm tra file tải về (SHA-256):**

```text
75444a2024056cc27a6304d1b3ce6e1703f7dc9bec3b28f58c6d38eb9d324180  DenRecorder-1.10.30.apk
```

Có thể đối chiếu với file [`SHA256SUMS.txt`](SHA256SUMS.txt).

## Hướng dẫn sử dụng nhanh

1. **Quay màn hình:** mở app, chỉnh chất lượng/âm thanh trong **Cài đặt** nếu cần, bấm **Quay** và xác nhận hộp thoại quay màn hình của Android. Video lưu vào nơi đã chọn (mặc định `Movies/My recordings`).
2. **Tạm dừng / dừng:** dùng thông báo đang quay hoặc nút trên thanh nổi. Khi dừng, video được lưu và hiện trong tab **Bản ghi**.
3. **Quay một vùng:** vào **Cài đặt → Vùng quay → Chọn vùng quay…**, kéo khung đến vùng muốn quay rồi bấm **Lưu**. Chạm nút tròn nổi để bắt đầu quay, giữ nút để đổi khung.
4. **Vẽ khi quay:** bật **Cài đặt → Vẽ → Vẽ trên màn hình**, cấp quyền hiển thị trên ứng dụng khác; chọn màu và cỡ nét trong mục Vẽ.
5. **Cắt video:** mở video trong tab **Bản ghi** và bấm **Cắt**, kéo hai tay nắm chọn đoạn cần giữ, xem trước rồi bấm **Lưu đoạn cắt**.
6. **Xóa nhiều video:** bấm **Chọn**, tích các video cần xóa rồi xác nhận một lần.
7. **Thêm ô Cài đặt nhanh:** vào **Cài đặt → Ô Cài đặt nhanh → Thêm ô**, hoặc thêm thủ công trong **Cài đặt nhanh → Chỉnh sửa ô**.

## Quyền ứng dụng

| Quyền trong manifest | Dùng để làm gì |
| --- | --- |
| Quay màn hình (MediaProjection) | Android yêu cầu người dùng xác nhận cho mỗi phiên quay |
| `RECORD_AUDIO` | Thu micrô khi chọn nguồn âm thanh có micrô |
| `FOREGROUND_SERVICE` và các loại `MEDIA_PROJECTION`, `MICROPHONE`, `SPECIAL_USE` | Duy trì phiên quay và khung chọn vùng nổi dưới dạng dịch vụ nền |
| `POST_NOTIFICATIONS` | Hiển thị thông báo điều khiển khi đang quay và khi lưu xong |
| `SYSTEM_ALERT_WINDOW` | Nút nổi, khung chọn vùng quay và thanh vẽ đè lên ứng dụng khác |
| `INTERNET` | Kiểm tra cập nhật và tải bản mới từ GitHub |
| `REQUEST_INSTALL_PACKAGES` | Mở trình cài đặt Android cho bản cập nhật |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Đề nghị đặt pin ở chế độ Không hạn chế để quay nền ổn định |
| `WRITE_SETTINGS` | Khóa hướng xoay màn hình trong lúc quay (tùy chọn) |
| `READ_MEDIA_VIDEO`, đọc/ghi bộ nhớ (Android ≤ 9) | Đọc, lưu và quản lý video đã quay |
| `WAKE_LOCK`, `VIBRATE` | Giữ máy thức trong lúc quay và phản hồi rung |
| `moe.shizuku.manager.permission.API_V23` | Chỉ cho tính năng Super Island beta trên Xiaomi |
| `miui.permission.USE_FOCUS_NOTIFICATION` | Chỉ cho Super Island trên HyperOS |

## Giấy phép & ghi công

- Phát hành theo [MIT License](LICENSE).
- Giao diện lấy cảm hứng từ dự án [Sakuga VFX](https://github.com/finktheartist/sakuga-vfx) của Justin Finkelman.

Made with ♥ by **BKggDs**

---

## English

<p align="center">
  <img src="icon.png" width="96" height="96" alt="DenRecorder app icon" />
</p>

**DenRecorder 1.10.30** is a lightweight Android screen recorder (~583 KB) built with plain Java and Android's hardware MediaCodec/MediaMuxer pipeline.

### Features found in this APK

- **Record the full screen or a selected area** using a floating frame picker and ball; start/stop from the app or a Quick Settings tile.
- **Video settings:** SD, HD, Full HD, 2K, 4K, native or custom resolution; frame rate up to 120 fps; bitrate in Mbps; H.264/AVC or H.265/HEVC codecs.
- **Audio:** device audio (Android 10+), microphone, both, or none; falls back gracefully if microphone permission is denied.
- **Game priority mode:** full display at native resolution and 60 fps, capped at 30 Mbps.
- **Pause/resume**, screen orientation choice with optional rotation lock, and screen-off behaviour (stop and save, or record again on unlock).
- **Draw while recording:** pencil, circle and rectangle tools, 12 colours, 4 brush sizes, clear drawings, always-visible or fade-when-idle toolbar.
- **Recording library:** grouped by day, search, six sort orders, filters (all, last 7 days, last 30 days), folder browsing, rename, share, delete, multi-select delete.
- **Save location:** default `Movies/My recordings` or a custom folder on internal storage.
- **Built-in player:** play/pause, skip ±10 seconds, rotate screen.
- **Filmstrip trimming:** two draggable handles, frame preview, selection playback, duration display, save as a new file, optional deletion of the original.
- **UI:** light/dark/system themes, 19 languages, recording notification controls, battery-optimisation hint, in-app GitHub update checker, MediaStore registration.
- **Super Island (beta):** Xiaomi HyperOS only, optional, requires Shizuku and Xiaomi's Focus Notification approval.

### Install

1. Download `DenRecorder-1.10.30.apk` from [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases).
2. Open the APK and allow installation from unknown sources if prompted.
3. Open DenRecorder and approve screen capture when starting a recording.

**SHA-256:** `75444a2024056cc27a6304d1b3ce6e1703f7dc9bec3b28f58c6d38eb9d324180`

### Technical details

- Package: `com.bkggds.denrecorder`
- Version: `1.10.30` (versionCode 90)
- Minimum Android: 5.1 (API 22), target SDK 36
- Signing certificate: `CN=DenRecorder` (v1 + v2 + v3 signatures)
- License: MIT
