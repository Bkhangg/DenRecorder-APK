# DenRecorder

**Máy quay màn hình nhỏ gọn cho Android — quay nhanh, cắt video ngay trong app.**

DenRecorder giúp bạn ghi lại màn hình hoặc một vùng màn hình được chọn, thu âm thanh trong máy hoặc micrô, rồi xem, tìm kiếm và cắt video ngay trên điện thoại. Phù hợp để quay game, làm video hướng dẫn, ghi lại bài học hoặc bất cứ thứ gì đang hiển thị trên màn hình.

🇻🇳 Tiếng Việt · [🇬🇧 English](#english)

**[⬇️ Tải APK mới nhất](https://github.com/Bkhangg/DenRecorder-APK/releases/latest)** · **[Tải DenRecorder-1.10.30.apk](https://github.com/Bkhangg/DenRecorder-APK/releases/download/v1.10.30/DenRecorder-1.10.30.apk)**

---

## Thông tin bản phát hành

| Mục | Giá trị |
| --- | --- |
| Tên ứng dụng | DenRecorder |
| Package | `com.bkggds.denrecorder` |
| Phiên bản | **1.10.30** (versionCode 90) |
| Dung lượng APK | ~583 KB |
| Yêu cầu | Android 5.1 trở lên (minSdk 22) |
| Nhà phát triển | BKggDs |
| Giấy phép | MIT |

## Tính năng chính

- **Quay toàn bộ màn hình hoặc chọn vùng:** dùng khung chọn vùng nổi để quay đúng phần màn hình bạn muốn.
- **Chất lượng video linh hoạt:** chọn độ phân giải (SD, HD, Full HD, 2K, 4K, tùy máy), tốc độ khung hình (tới 120 fps), bitrate và codec **H.264/AVC** hoặc **H.265/HEVC**.
- **Âm thanh:** thu tiếng trong máy (Android 10+), micrô, cả hai hoặc không thu tiếng.
- **Chế độ ưu tiên chơi game:** quay toàn bộ màn hình ở độ phân giải gốc 60 fps, ưu tiên tài nguyên encoder cho game.
- **Bộ mã hóa gốc của Android:** dùng MediaCodec để quay nhẹ và nhanh.
- **Cắt video kiểu trình dựng phim:** dải filmstrip với hai tay nắm kéo trực tiếp, xem trước khung hình tại vị trí đang chọn, phát thử đúng đoạn sẽ lưu và hiện thời lượng đoạn cắt. Bản gốc được giữ nguyên; có tùy chọn xóa bản gốc sau khi lưu.
- **Quản lý bản ghi:** xem theo ngày, tìm kiếm, sắp xếp (mới nhất, cũ nhất, dài nhất, lớn nhất...), chọn nhiều video để xóa, đổi tên, chia sẻ.
- **Trình phát trong app:** phát lại video đã quay, tua nhanh « 10 giây / 10 giây », xoay màn hình.
- **Vẽ khi quay:** thanh công cụ nổi với bút chì, hình tròn, hình chữ nhật và bảng màu; tạm dừng hoặc dừng quay ngay từ thanh vẽ.
- **Tiện ích khi quay:** tạm dừng/tiếp tục, chọn hướng màn hình (tự động, dọc, ngang) và khóa hướng khi quay, xử lý khi màn hình tắt (dừng và lưu, hoặc tự quay lại khi mở khóa).
- **Giao diện:** chế độ sáng/tối/theo hệ thống và **19 ngôn ngữ** (có tiếng Việt).
- **Kiểm tra cập nhật trong app:** kiểm tra bản mới trên GitHub và tải/cài đặt lại ngay trong app.

### Ghi chú

- **Super Island (beta):** chỉ hoạt động trên điện thoại Xiaomi chạy HyperOS và cần cài Shizuku một lần để cấp quyền. Không bắt buộc để quay màn hình.
- **Quyền truy cập mạng:** dùng cho kiểm tra cập nhật và tải bản mới từ GitHub.

## Hướng dẫn cài đặt

1. Tải file **`DenRecorder-1.10.30.apk`** ở mục [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases) (hoặc bấm nút tải phía trên).
2. Mở file APK vừa tải. Nếu Android hỏi, bật **Cài đặt ứng dụng không rõ nguồn gốc** cho trình duyệt / trình quản lý file đang mở APK rồi quay lại.
3. Bấm **Cài đặt**. Nếu máy đã cài DenRecorder với khóa ký khác, bạn cần gỡ bản cũ trước.
4. Mở **DenRecorder** và cấp quyền thông báo (nếu được hỏi).

> **Kiểm tra toàn vẹn file tải về**
>
> SHA-256: `75444a2024056cc27a6304d1b3ce6e1703f7dc9bec3b28f58c6d38eb9d324180`
>
> Có thể xem thêm trong file [`SHA256SUMS.txt`](SHA256SUMS.txt).

## Hướng dẫn sử dụng nhanh

1. **Quay màn hình:** mở app, chọn chất lượng/âm thanh nếu muốn, rồi bấm **Quay** (hoặc dùng ô **Cài đặt nhanh** trên thanh thông báo). Xác nhận hộp thoại quay màn hình của Android.
2. **Tạm dừng / dừng:** dùng nút trên thanh thông báo hoặc thanh công cụ nổi. Video được lưu vào thư mục đã chọn (mặc định `Movies/My recordings`).
3. **Quay một vùng:** vào **Cài đặt → Vùng quay**, chọn **Chọn vùng quay…**, kéo khung đến khu vực muốn quay rồi lưu. Sau đó chạm nút nổi để bắt đầu quay.
4. **Vẽ khi quay:** bật **Cài đặt → Vẽ → Vẽ trên màn hình** và cấp quyền hiển thị trên ứng dụng khác.
5. **Cắt video:** mở video trong tab **Bản ghi**, bấm **Cắt**, kéo hai tay nắm để chọn đoạn cần giữ, xem trước rồi bấm **Lưu đoạn cắt**.
6. **Xóa nhiều video:** bấm **Chọn**, tích các video cần xóa rồi xác nhận một lần.

## Quyền ứng dụng

| Quyền | Dùng để làm gì |
| --- | --- |
| Quay màn hình | Android yêu cầu xác nhận cho mỗi phiên ghi hình |
| Micrô | Chỉ dùng khi chọn thu âm bằng micrô |
| Thông báo | Hiển thị trạng thái và điều khiển phiên quay |
| Hiển thị trên ứng dụng khác | Nút nổi, thanh vẽ và khung chọn vùng |
| Tệp / phương tiện | Lưu và đọc video đã quay |
| Pin (không bắt buộc) | Giúp phiên quay dài không bị hệ thống dừng |
| Sửa cài đặt hệ thống (không bắt buộc) | Khóa hướng màn hình khi quay nếu bạn chọn |
| Cài đặt gói (không bắt buộc) | Tự cập nhật bản mới trong app |
| Shizuku (không bắt buộc) | Chỉ cho tính năng Super Island beta trên Xiaomi |

## Giấy phép & ghi công

- Phát hành theo [MIT License](LICENSE).
- Giao diện lấy cảm hứng từ dự án [Sakuga VFX](https://github.com/finktheartist/sakuga-vfx) của Justin Finkelman.

Made with ♥ by **BKggDs**

---

## English

**DenRecorder** is a lightweight Android screen recorder. Record the whole screen or a selected area, capture device audio and/or microphone, then browse, play and trim videos inside the app.

### Features

- Record the full screen or a custom screen region.
- Choose resolution, frame rate (up to 120 fps), bitrate and codec (H.264/AVC or H.265/HEVC).
- Audio: device audio (Android 10+), microphone, both, or none.
- Game priority mode: native resolution at 60 fps.
- Filmstrip-style video trimming with live frame preview and selection playback; the original file is kept unless you choose to delete it.
- Recording library with search, sorting, multi-select delete, rename and share.
- Built-in player with 10-second skip and screen rotation.
- Floating drawing tools while recording, plus pause/resume and rotation lock.
- Light / dark / system themes and 19 interface languages.
- In-app update checker powered by GitHub Releases.
- Optional Super Island beta integration for Xiaomi HyperOS (requires Shizuku).

### Install

1. Download `DenRecorder-1.10.30.apk` from [Releases](https://github.com/Bkhangg/DenRecorder-APK/releases).
2. Open the APK and allow installation from unknown sources if Android asks.
3. Install and open DenRecorder, then approve screen capture when starting a recording.

**SHA-256:** `75444a2024056cc27a6304d1b3ce6e1703f7dc9bec3b28f58c6d38eb9d324180`

### Details

- Package: `com.bkggds.denrecorder`
- Version: `1.10.30` (versionCode 90)
- Minimum Android: 5.1 (API 22)
- License: MIT
