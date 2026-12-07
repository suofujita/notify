# Nhắc nhở – app Android cá nhân

App gom nhắc nhở, sự kiện, báo thức, việc cần làm, ghi chú, chi tiêu, điểm rèn luyện và ghi âm vào một chỗ. Chạy hoàn toàn offline, dữ liệu chỉ nằm trên điện thoại.

## Tính năng

Mở menu **☰** ở góc trái để chuyển giữa các mục:

| Mục | Làm được gì |
|---|---|
| 🏠 Trang chủ | Chú mèo tự vẽ: chớp mắt, vẫy đuôi, chạm vào thì kêu meo. Có thể đổi sang ảnh mèo nhà bạn. Bên dưới là tóm tắt: việc sắp tới, việc còn lại, chi hôm nay, ghi chú, bản ghi âm |
| 🔔 Nhắc nhở | Nhắc 1 lần theo giờ, kèm ghi chú, ảnh, file, lời nhắc ghi âm |
| 📅 Sự kiện | Ngày giờ, địa điểm, báo trước; đính kèm ảnh và file |
| ⏰ Báo thức | Lặp theo thứ, chuông kêu liên tục, hiện toàn màn hình khi khoá máy, Tắt / Báo lại 5 phút |
| ✅ Việc cần làm | Gõ để thêm, tích là xong (gạch ngang, chuyển xuống dưới), có thanh tiến độ |
| 📒 Ghi chú ngày | Ghi lại điều khó hiểu trong ngày (chữ + ảnh + file), chuyển ngày ◀ ▶, lọc theo **phân loại** |
| 💸 Chi tiêu | Ghi khoản chi theo ngày, tổng ngày/tháng; biểu đồ cột theo ngày trong tháng, theo 6 tháng, và tỉ lệ theo loại |
| 🏅 Điểm rèn luyện | Theo khung chấm iCTSV của ĐH Bách khoa Hà Nội (5 phần, tổng 100). Đã điền sẵn kỳ 2026.1 (48 điểm). Tự cộng điểm có giới hạn trần từng nhóm, tự xếp loại, đặt mục tiêu và xem còn thiếu bao nhiêu, lọc ra các mục còn kiếm được điểm. Mỗi mục có minh chứng (chữ, ảnh, file). Biểu đồ điểm qua các kỳ |
| 🎙 Ghi âm | Máy ghi âm riêng: vẫn ghi khi tắt màn hình, tạm dừng/tiếp tục; nghe lại có tua và đổi tốc độ 1x/1.5x/2x; đổi tên, chia sẻ, **lưu theo phân loại** |
| 🧮 Máy tính | + − × ÷ % ±, tính đúng thứ tự ưu tiên |
| 🗑 Thùng rác | Mọi thứ bị xoá đều vào đây (bấm "Hoàn tác" ngay sau khi xoá cũng được). Có thể khôi phục hoặc xoá vĩnh viễn; tự dọn sau 30 ngày |

## Công nghệ

- Kotlin 2.0.21 + Jetpack Compose (Material 3), Android Gradle Plugin 8.7.3, Gradle 8.11.1 (có sẵn `gradlew`).
- JDK 17. `minSdk 26` (Android 8.0), `targetSdk`/`compileSdk 35`.
- Không cần mạng, không có tài khoản: mọi dữ liệu lưu trên máy (SharedPreferences dạng JSON, ảnh/file/ghi âm trong bộ nhớ riêng của app).

## Chạy app

### Bằng Android Studio

1. Tải mã nguồn: `git clone https://github.com/suofujita/notify.git` (hoặc tải ZIP trên GitHub rồi giải nén).
2. Mở thư mục `notify` bằng **Android Studio** (File → Open), chờ Gradle sync xong. Nếu Studio gợi ý nâng cấp AGP/Gradle thì cứ đồng ý.
3. Cắm điện thoại (đã bật USB debugging) → bấm ▶ Run.
   Muốn có file APK: Build → Build App Bundle(s)/APK(s) → Build APK(s).

### Bằng dòng lệnh

Cần JDK 17 và Android SDK (đặt `ANDROID_HOME` hoặc `sdk.dir` trong `local.properties`):

```bash
./gradlew assembleDebug        # APK ở app/build/outputs/apk/debug/
./gradlew installDebug         # cài thẳng lên máy đang cắm
./gradlew assembleRelease      # bản release, ký bằng key debug để cài được ngay
```

> Bản release được ký bằng key debug (xem `app/build.gradle.kts`) vì app dùng cá nhân. Nếu muốn đưa lên Google Play thì cần tạo key ký riêng.

## Lần đầu mở app

Cho phép **thông báo**. Lần đầu ghi âm, app sẽ xin quyền **micro**. Chọn ảnh dùng trình chọn ảnh của hệ thống nên không cần cấp quyền. Nếu app hiện thẻ đỏ "Cấp quyền" thì bấm vào:

- **Báo thức & lời nhắc** (Android 12): để kêu đúng phút.
- **Hiện toàn màn hình** (Android 14+): để màn báo thức bật lên khi máy đang khoá.

### Máy Xiaomi / Oppo / Vivo / Realme / Samsung

Các hãng này hay chặn app chạy nền, nên báo thức có thể không kêu. Vào Cài đặt → Ứng dụng → Nhắc nhở và:

- Bật **Tự khởi chạy (Autostart)**.
- Chọn Pin → **Không hạn chế** (No restrictions).
- (Xiaomi) Trong Quyền khác, bật **Hiện trên màn hình khoá** và **Hiển thị cửa sổ bật lên khi chạy nền**.

## Cấu trúc code

```
app/src/main/java/vn/nhacnho/
├── Item.kt            # mô hình dữ liệu + JSON + tiện ích ngày/thứ, các hằng số (báo lại, thùng rác)
├── Drl.kt             # khung tiêu chí điểm rèn luyện iCTSV + kỳ 2026.1 điền sẵn
├── Repo.kt            # lưu/đọc danh sách (StateFlow)
├── AlarmScheduler.kt  # hẹn giờ bằng AlarmManager + ItemManager (lưu & hẹn)
├── Media.kt           # ghi âm (MediaRecorder), nhập/thu nhỏ/xoay ảnh, xoá file
├── RecorderService.kt # ghi âm chạy nền (foreground service)
├── Notifications.kt   # kênh thông báo, thông báo nhắc / báo thức
├── Receivers.kt       # AlarmReceiver (tới giờ), ActionReceiver (Tắt/Báo lại), BootReceiver
├── AlarmActivity.kt   # màn hình báo thức toàn màn hình
├── MainActivity.kt
└── ui/
    ├── MainScreen.kt  # menu ☰, điều hướng, danh sách nhắc nhở/sự kiện/báo thức, Hoàn tác
    ├── HomeScreen.kt  # trang chủ + mèo vẽ bằng Canvas
    ├── TasksScreen.kt / NotesScreen.kt / ExpensesScreen.kt / RecorderScreen.kt / TrashScreen.kt
    ├── DrlScreen.kt   # màn hình điểm rèn luyện
    ├── Common.kt      # chọn ngày, phân loại, khối đính kèm ảnh + file
    ├── EditDialog.kt  # hộp thoại thêm/sửa (+ ghi âm, chọn ảnh)
    ├── DetailDialog.kt # xem lại: ảnh, nghe ghi âm, ghi chú
    ├── Attachments.kt # ảnh từ file, xem ảnh toàn màn hình, thanh phát ghi âm (1x/1.5x/2x)
    ├── Calculator.kt  # máy tính + bộ phân tích biểu thức
    └── Theme.kt
```

Luồng chạy: Lưu → `ItemManager.save` → `AlarmScheduler.schedule` gọi `AlarmManager` → tới giờ, `AlarmReceiver` hiện thông báo (báo thức lặp lại thì hẹn tiếp lần sau). Khi khởi động lại máy hoặc đổi giờ, `BootReceiver` hẹn lại toàn bộ.

## Muốn sửa nhanh

| Muốn đổi | Sửa ở đâu |
|---|---|
| Thời gian báo lại (mặc định 5 phút) | `SNOOZE_MINUTES` trong `Item.kt` |
| Số ngày giữ trong thùng rác (mặc định 30) | `TRASH_DAYS` trong `Item.kt` |
| Các mốc báo trước của sự kiện | `BEFORE_OPTIONS` trong `ui/EditDialog.kt` |
| Số ảnh tối đa mỗi lần chọn (mặc định 6) | `PickMultipleVisualMedia(6)` trong `ui/Common.kt` |
| Tên app | `app/src/main/res/values/strings.xml` |
| Màu chủ đạo / màu nền icon | `ui/Theme.kt` và `res/values/colors.xml` |
| Tiêu chí điểm rèn luyện, dữ liệu kỳ điền sẵn | `Drl.kt` |
