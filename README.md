# Nhắc nhở – app Android cá nhân

App gom nhắc nhở, sự kiện, báo thức, việc cần làm, ghi chú, chi tiêu, điểm rèn luyện và ghi âm vào một chỗ. Chạy hoàn toàn offline, dữ liệu chỉ nằm trên điện thoại.

## Tính năng

Mở menu **☰** ở góc trái để chuyển giữa các mục:

| Mục | Làm được gì |
|---|---|
| 🏠 Trang chủ | Chú mèo tự vẽ: chớp mắt, vẫy đuôi; **chạm là kêu meo, giữ lâu là rừ rừ**, có nút tắt tiếng. Nút **🐾 Dùng tiếng mèo nhà mình**: chọn bản ghi trong mục Ghi âm hoặc file âm thanh, mèo sẽ kêu bằng tiếng thật. Đổi được sang ảnh mèo nhà bạn. Hai **lối tắt**: 📷 **Chụp ảnh** (mở camera, ảnh lưu vào Ghi chú ngày hôm nay) và 📝 **Ghi chú nhanh**. Bên dưới là tóm tắt trong ngày, GPA/CPA, ĐRL |
| 🤖 Chat với AI | Trò chuyện với **Gemini** (Google, gói miễn phí). Lấy key ở **aistudio.google.com** → Get API key → Create API key, rồi bấm ⚙ dán vào. Mặc định Gemini 3.8 Flash; đổi được sang 3.6 Flash / 3.5 Flash-Lite hoặc bấm "Tải danh sách model" để chọn model khác mà key dùng được (cũng là cách kiểm tra key). Câu trả lời hiện dần, có nút Dừng; giữ lâu một tin để chép. Key và lịch sử chat chỉ lưu trong máy. Gói miễn phí giới hạn số lượt mỗi phút/ngày (hết lượt thì báo lỗi 429, đợi rồi thử lại) |
| 📨 Thông báo Facebook | Gom thông báo **Facebook** và **Messenger** gửi tới máy vào một danh sách theo ngày, lọc theo app, chạm để xem đầy đủ và mở app. Cần bật **Quyền truy cập thông báo** cho app (có nút mở cài đặt). Chỉ lưu thông báo của Facebook/Messenger, tối đa 500 cái |
| 🗓 Lịch | Lịch tháng có chấm màu cho ngày có nhắc nhở, sự kiện, sự kiện ĐRL, ghi chú, chi tiêu. Chạm một ngày để xem mọi thứ trong ngày (cả báo thức), chạm dòng để mở; nút + thêm sự kiện vào ngày đang chọn |
| 📚 Lịch học | Thời khoá biểu kỳ 20261 nạp sẵn (tuần 1 từ 31/08/2026), có cả các buổi đổi/học bù. **Theo ngày**: hôm nay học gì, tích Đi học / Vắng, đếm lên bảng; **Theo môn**: số buổi vắng + ngày vắng, số lần lên bảng + ngày; môn thí nghiệm hiện từng buổi, vắng thì đã làm bù chưa, đủ 3 buổi chưa. **📝 Thi**: lịch thi cuối kỳ 20261 nạp sẵn (lọc từ lịch thi toàn trường theo mã lớp trong TKB), đếm ngược, môn thi sắp tới tô đỏ; nhập lịch thi kỳ mới bằng cách chọn file .txt lịch thi toàn trường hoặc dán vài dòng. **TKB**: chỉnh số tuần, dán thời khoá biểu kỳ mới. **＋ Học bù**: tự thêm buổi học bù, đổi buổi, báo nghỉ; sửa / xoá được cả các thay đổi đọc từ TKB. Buổi học và môn thi cũng hiện trên 🗓 Lịch và Trang chủ. **Thông báo**: nhắc trước mỗi buổi học, **chọn được nhiều mốc** (đúng giờ, 5, 10, 15, 30, 60, 90, 120 phút; mặc định 15 phút; nút 🔔 ở tab Ngày), 21:00 tối hôm trước báo mai học gì (cả buổi đổi / nghỉ); nhắc thi 3 ngày trước và tối hôm trước (20:00), và 60 phút trước giờ thi. Chỉnh được trong tab TKB / Thi |
| 🔔 Nhắc nhở | Nhắc 1 lần theo giờ, kèm ghi chú, ảnh, file, lời nhắc ghi âm |
| 📅 Sự kiện | Ngày giờ, địa điểm, báo trước; đính kèm ảnh và file |
| ⏰ Báo thức | Lặp theo thứ, chuông kêu liên tục, hiện toàn màn hình khi khoá máy, Tắt / Báo lại 5 phút |
| ✅ Việc cần làm | Gõ để thêm, tích là xong (gạch ngang, chuyển xuống dưới), có thanh tiến độ |
| 🛒 Cần mua | Danh sách những thứ cần mua: gõ để thêm, chạm vào món để ghi số lượng và giá, tích khi đã mua (tổng tiền còn dự kiến ở trên). Món có giá khi tích đã mua sẽ hỏi **ghi vào Chi tiêu** hôm nay (loại Mua sắm) |
| 📒 Ghi chú ngày | Ghi lại điều khó hiểu trong ngày (chữ + ảnh + file), chuyển ngày ◀ ▶, lọc theo **phân loại**. Chạm vào ghi chú là **mở toàn màn hình** (trang vở kẻ dòng, gõ thẳng, bấm ← là tự lưu). **✍️ Viết tay bằng bút cảm ứng** ngay trong ghi chú: bút nhiều màu, đậm nhạt theo lực ấn (bút có hỗ trợ), tô sáng, tẩy (cả nút trên thân bút), hoàn tác; trang tự dài ra khi viết. Bút thường hoặc ngón tay cũng viết được, cuộn bằng hai ngón |
| 💸 Chi tiêu | Ghi khoản chi theo ngày, tổng ngày/tháng; biểu đồ cột theo ngày trong tháng, theo 6 tháng, và tỉ lệ theo loại. **Tự thêm loại** (＋ Loại mới: emoji + tên, vd ☕ Cà phê), bỏ loại tự thêm; trong tab Theo tháng chạm một loại để xem các khoản chi của loại đó |
| 🎓 Kết quả học tập | Ba tab. **📋 Điểm chính thức**: QT, CK, điểm học phần, **điểm chữ**, hệ 4, GPA thực tế, CPA, tín chỉ tích lũy, biểu đồ GPA. **🎯 Mục tiêu**: QT mục tiêu, CK mục tiêu, điểm chữ mục tiêu (tự quy đổi từ QT/CK mục tiêu nếu không chọn), **GPA dự kiến của kỳ**, và điểm cuối kỳ cần đạt dựa trên điểm QT chính thức. **🎓 Tích lũy**: tín chỉ đã đạt theo từng nhóm của chương trình 1734 (Điện tử - Viễn thông 2023), chọn mô đun, CPA; điền QT/CK từng môn thì điểm chữ tự nhảy; **📄 Nhập từ PDF** (trang Chương trình đào tạo của CTTBK, in bằng Ctrl+P) để đánh dấu các môn đã qua. Theo Quy chế đào tạo ĐHBK Hà Nội 2023 |
| 🏅 Điểm rèn luyện | Hai tab. **📋 Bảng điểm**: khung iCTSV cố định (5 phần, tổng 100), luôn hiện đủ, mục đạt có ✅, sửa điểm và minh chứng, xoá minh chứng, xếp loại, mục tiêu, biểu đồ. **📅 Sự kiện ĐRL**: hoạt động sắp tham gia (tên, tiêu chí, số điểm, địa điểm, giờ, thứ), **nhắc trước giờ**; tích "đã tham gia" là tự cộng điểm và ghi minh chứng vào tiêu chí. Có **thời gian kết thúc** (hạn nộp minh chứng): app **nhắc trước khi hết hạn** để bổ sung minh chứng, sự kiện sắp hết hạn hiện đỏ ở đầu danh sách; tích "đã nộp minh chứng" để tắt nhắc |
| 🎙 Ghi âm | Máy ghi âm riêng: vẫn ghi khi tắt màn hình, tạm dừng/tiếp tục; nghe lại có tua và đổi tốc độ 1x/1.5x/2x; đổi tên, chia sẻ, **lưu theo phân loại** |
| 🧮 Máy tính | Máy tính khoa học: phân số đúng (1/3 + 1/6 = 1/2), sin/cos/tan và hàm ngược, DEG/RAD và đổi độ ⇄ radian, số phức (a + bi, dạng cực), √, ln, log, n!; tab vẽ đồ thị tối đa 3 hàm y = f(x) và tab vẽ đường Lissajous (mẫu sin có thanh trượt, hoặc **tự nhập x(t), y(t)**, kèm mẫu trái tim, hoa hồng, xoắn ốc...) |
| 📄 Đọc PDF · 📷 Scan tài liệu | Mở PDF trong máy (cả file từ Zalo / Drive / Messenger), hoặc từ app khác bấm **Mở bằng / Chia sẻ → Nhắc nhở**; ghi chú, tô sáng, vẽ lên trang. **📑 Mục lục**: hiện các chương, mục (bookmark) có sẵn trong file, bấm là nhảy đến. Mở lại file là về đúng chỗ đang đọc / sửa dở. **Tải về máy**: lưu vào thư mục Tải xuống, chọn bản kèm ghi chú hoặc file gốc. Không mở được thì app báo rõ lý do (có mật khẩu, không phải PDF, file hỏng) và có nút **Mở bằng app khác**. **📷 Scan**: dùng trình scan của Google (tự cắt khung giấy, làm thẳng, nhiều trang) rồi lưu thành PDF trong mục này |
| 🔳 Mã QR · 🔗 Đường dẫn | Lưu QR sinh viên, QR chuyển khoản... mở toàn màn hình sáng tối đa. Nút ⋮ trên mỗi mã và thanh nút khi xem to: **Chia sẻ / Gửi app ngân hàng** (ảnh QR kèm số tài khoản), **Lưu ảnh** vào Thư viện (để chọn trong app ngân hàng → Quét QR → Chọn ảnh), **Đổi tên**, **Xoá**. Tab **Đường dẫn**: lưu link (tự điền link vừa sao chép, hoặc Chia sẻ → Nhắc nhở từ Chrome / Facebook), chạm để mở, sao chép, hiện thành mã QR |
| 📷 Quét QR mở link · 🕘 Lịch sử link | Trong mục Mã QR: **Quét mở link** bằng camera (hoặc từ ảnh trong máy), xem địa chỉ rồi mở; link quét được và link mở từ mục này tự lưu vào tab **Lịch sử** |
| ☁️ Tài khoản Google & sao lưu | Chọn tài khoản Google của máy; dữ liệu tự sao lưu lên tài khoản đó (Android Auto Backup, trừ ghi âm), cài lại app là tự về. Thêm nút **Xuất file** / **Khôi phục** (.zip, lưu lên Google Drive được) |
| 🗑 Thùng rác | Mọi thứ bị xoá đều vào đây (bấm "Hoàn tác" ngay sau khi xoá cũng được). Có thể khôi phục hoặc xoá vĩnh viễn; tự dọn sau 30 ngày |

## Công nghệ

- Kotlin 2.0.21 + Jetpack Compose (Material 3), Android Gradle Plugin 8.7.3, Gradle 8.11.1 (có sẵn `gradlew`).
- JDK 17. `minSdk 26` (Android 8.0), `targetSdk`/`compileSdk 35`.
- Không có tài khoản: mọi dữ liệu lưu trên máy (SharedPreferences dạng JSON, ảnh/file/ghi âm trong bộ nhớ riêng của app). Chỉ mục Chat với AI dùng mạng (gọi thẳng Gemini REST API, không cần thư viện thêm), với API key người dùng tự nhập trong app; **không đưa key vào mã nguồn**.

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
- **Tắt tối ưu pin**: để thông báo lịch học, lịch thi không bị hệ thống hoãn khi máy đang ngủ.

Mục **📨 Thông báo Facebook** cần bật **Quyền truy cập thông báo** (Cài đặt → Ứng dụng → Quyền truy cập đặc biệt → Truy cập thông báo → Nhắc nhở). Trên Android 13+, nếu mục này bị mờ, vào Cài đặt → Ứng dụng → Nhắc nhở → ⋮ → **Cho phép cài đặt bị hạn chế** rồi bật lại.

Nếu máy tắt nguồn hoặc app bị buộc dừng đúng lúc tới giờ nhắc, lần khởi động máy / mở app kế tiếp sẽ nhắc bù (nhắc nhở trong 24 giờ qua; buổi học / giờ thi chưa bắt đầu).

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
├── Ink.kt             # nét viết tay trong ghi chú ngày (lưu files/ink), màn viết ở ui/InkUi.kt
├── Media.kt           # ghi âm (MediaRecorder), nhập/thu nhỏ/xoay ảnh, xoá file
├── RecorderService.kt # ghi âm chạy nền (foreground service)
├── Timetable.kt      # đọc thời khoá biểu (TimetableSeed.kt = kỳ 20261), Attendance.kt = điểm danh
├── Drl.kt / Study.kt # khung ĐRL + sự kiện ĐRL; công thức điểm học tập
├── Exams.kt           # đọc lịch thi toàn trường, lọc theo TKB; lịch thi 20261 nạp sẵn
├── SciCalc.kt         # máy tính khoa học: phân số đúng, số phức, lượng giác, hàm cho đồ thị
├── ScheduleNotifier.kt # nhắc lịch học / lịch thi (một báo thức cho lần nhắc gần nhất, nhắc bù)
├── Notifications.kt   # kênh thông báo, thông báo nhắc / báo thức / lịch học / lịch thi
├── Receivers.kt       # AlarmReceiver (tới giờ), ActionReceiver (Tắt/Báo lại), BootReceiver
├── AlarmActivity.kt   # màn hình báo thức toàn màn hình
├── MainActivity.kt
└── ui/
    ├── MainScreen.kt  # menu ☰, điều hướng, danh sách nhắc nhở/sự kiện/báo thức, Hoàn tác
    ├── HomeScreen.kt  # trang chủ + mèo vẽ bằng Canvas
    ├── TasksScreen.kt / NotesScreen.kt / ExpensesScreen.kt / RecorderScreen.kt / TrashScreen.kt
    ├── DrlScreen.kt   # màn hình điểm rèn luyện
    ├── StudyScreen.kt # kết quả học tập (công thức ở Study.kt)
    ├── DrlScreen.kt   # điểm rèn luyện (khung tiêu chí ở Drl.kt)
    ├── CalendarScreen.kt # lịch tháng + danh sách theo ngày
    ├── ClassesScreen.kt # lịch học: điểm danh, theo dõi từng môn, thời khoá biểu
    ├── Common.kt      # chọn ngày, phân loại, khối đính kèm ảnh + file
    ├── EditDialog.kt  # hộp thoại thêm/sửa (+ ghi âm, chọn ảnh)
    ├── DetailDialog.kt # xem lại: ảnh, nghe ghi âm, ghi chú
    ├── Attachments.kt # ảnh từ file, xem ảnh toàn màn hình, thanh phát ghi âm (1x/1.5x/2x)
    ├── Calculator.kt  # màn máy tính khoa học (bàn phím, hiển thị)
    ├── GraphScreen.kt # vẽ đồ thị hàm số + đường Lissajous
    └── Theme.kt
```

Luồng chạy: Lưu → `ItemManager.save` → `AlarmScheduler.schedule` gọi `AlarmManager` → tới giờ, `AlarmReceiver` hiện thông báo (báo thức lặp lại thì hẹn tiếp lần sau). Khi khởi động lại máy hoặc đổi giờ, `BootReceiver` hẹn lại toàn bộ.

Tiếng mèo trong `res/raw/` do app tự tổng hợp (không lấy từ nguồn khác). Muốn tạo lại hoặc chỉnh thì dùng `tools/catsound.py`.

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
