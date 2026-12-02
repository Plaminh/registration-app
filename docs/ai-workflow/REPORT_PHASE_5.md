# REPORT_PHASE_5 — Client: dialog đăng ký và màn hình chủ tối thiểu

**Trạng thái:** PASSED (tiêu chí 1–6 đã chạy thật, gồm điều khiển GUI thật trên màn hình 1920×1080; ảnh chụp từng trạng thái để người dùng xem lại trực quan)

**Ngày chạy:** 2026-12-02
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| JDK (`java -version`) | Eclipse Temurin **25.0.5** (`openjdk version "25.0.5" 2026-10-20 LTS`) — đúng JDK 25 |
| Maven (`mvn -v`) | Apache Maven **3.10.2**, `Java version: 25.0.5` |
| Màn hình | Có desktop thật 1920×1080. Agent không đọc được ảnh, nhưng đã chạy driver tạm trên display thật: bấm nút và mũi tên spinner thật, đọc trạng thái component, render ảnh bằng `printAll`. Ảnh ở `%TEMP%\opencode\phase5_gui\` (ngoài repo). Cảnh báo khi chạy `user.jar` là cảnh báo native-access của JDK 25 do FlatLaf gọi `System::load`, không phải lỗi. |
| `.env` | Có tại thư mục gốc (`Test-Path .env` = True). **Không mở, không đọc, không in nội dung.** Client không cần đọc `.env`; chỉ đọc `client.properties` nếu có. |

Mọi lệnh Maven/Java chạy bằng JDK 25. Không có mật khẩu thật hay nội dung `.env` trong report này.

## 2. File đã tạo

| File | Nội dung |
|---|---|
| `common/src/main/java/com/chat/common/ui/ChatTheme.java` | Tập con theo `reference/06`: màu, khoảng cách, font, `applyGlobalDefaults()` (không có `Table.*`), `createPrimaryButton`, `createSecondaryButton`, `createTextField`, `createComboBox`, `createButton` private. |
| `user-client/src/main/java/com/chat/user/network/SocketClient.java` | Kết nối TCP mặc định `localhost:5051`, đọc `client.properties` hoặc `-Dchat.client.config`; `connect()`, `connect(host, port)`, `sendAsync`, `sendAsyncConnecting`, `isConnected`, `close`; luồng đọc daemon; ghép phản hồi theo `requestId`; log WARNING chỉ có độ dài dòng khi không đọc được. |
| `user-client/src/main/java/com/chat/user/view/RegistrationDialog.java` | Form 8 trường, nhãn lỗi riêng từng trường, `feedbackLabel` chung, kiểm tra client tách riêng trả `Map<Field, String>`, xử lý `char[]` mật khẩu, gọi mạng bất đồng bộ, xử lý phản hồi. |
| `user-client/src/main/java/com/chat/user/view/HomeFrame.java` | Tiêu đề, nút "Create Account" mở dialog với `SocketClient`, nhãn "No account registered in this session.", method `showRegisteredUser(String)`. Không nối `onRegistered`. |
| `user-client/src/main/java/com/chat/user/UserApplication.java` | `main` gọi `FlatLightLaf.setup()`, `ChatTheme.applyGlobalDefaults()`, tạo `JFrame` 480×320 tên "Chat System - Registration" và đặt `HomeFrame`. |
| `config/client.properties.example` | `chat.server.host=localhost`, `chat.server.port=5051`. |

Không thêm dependency. Không sửa `server/`, DDL, `compose.yaml` hay pom.

## 3. Quyết định

- **Không tạo model `UserProfile`.** Dialog chỉ giữ `usernameFromLastSubmit` (dòng 86) để báo lại username khi server trả thành công.
- **Không nối `onRegistered` vào `HomeFrame`.** `HomeFrame.openRegistrationDialog()` chỉ tạo dialog và `setVisible(true)`; phase 6 mới nối callback.
- **Cổng mặc định 5051.** `SocketClient` đọc `client.properties` ở thư mục làm việc, hoặc đường dẫn trong `-Dchat.client.config`; thiếu file thì dùng `localhost:5051`.
- **Log bằng `java.util.logging`.** Không thêm thư viện log. Dòng phản hồi không đọc được chỉ log `length=<n>`, không log nội dung.
- **Xác nhận mật khẩu để trống cũng báo lỗi.** Điều kiện là `confirmationEmpty || !passwordsMatch`, nhờ vậy khi bấm "Create Account" lúc để trống, cả trường Password và Confirm password đều có thông báo dưới ô của mình.
- **Ngày sinh parse lỗi dùng cùng thông báo với ngoài khoảng**, theo đúng câu chữ phase 5: "Date of birth must be between 1900-01-01 and yesterday."

## 4. Lệnh đã chạy và kết quả thật

| # | Lệnh / hành động | Kết quả |
|---|---|---|
| 1 | `mvn -q -pl common,user-client -am compile` | Thoát mã **0**. **Đạt** |
| 2 | `mvn -q -pl user-client -am package -DskipTests` | Thoát mã **0**; có `user-client/target/user.jar` (3.423.372 byte). **Đạt** |
| 3 | `java -jar user-client/target/user.jar` (smoke launch, dừng sau 6 giây) | Tiến trình còn sống; `MainWindowTitle` = **Chat System - Registration**; sau đó đã dừng tiến trình. |
| 4 | Kiểm tra headless `validateInputs` và `submitRegistration` (chương trình tạm trong `%TEMP%`, không thêm file vào repo) | Kết quả ở mục 4.1. |
| 5 | Grep `new Color` và `Color.` trong `user-client/src/main/java` | **NO_HARDCODED_COLOR** |
| 6 | Grep `System.out`, `System.err`, `printStackTrace`, `LOGIN`, `SessionContext`, `PING`, `Chat-System` trong client và `ChatTheme` | **NO_FORBIDDEN_PATTERN** (chuỗi "Chat System - Registration" có khoảng trắng nên không khớp `Chat-System`) |
| 7 | Grep `password` trong client | Chỉ thấy `JPasswordField`, tên field/label, xử lý `char[]`, điều kiện độ dài, thông báo lỗi. Không có dòng log mật khẩu hay `RegisterRequest.toString()`. |
| 8 | `git status -uall --short` | Đúng **6 file mới** của phase 5; không có file lạ. |
| 9 | Driver GUI thật (chương trình tạm trong `%TEMP%`, không thêm file vào repo): mở app, bấm "Create Account", submit từng ca, bấm mũi tên spinner 9831 lần, bấm Cancel, và chạy thêm một dialog với sender giả để kiểm luồng thành công | **75/75 kiểm tra PASS, 0 FAIL**. Chi tiết ở mục 4.2. |

### 4.1 Kết quả kiểm tra headless

| Ca kiểm | Kết quả |
|---|---|
| Tất cả trường để trống, bấm gửi | 7 lỗi: Full name, Username, Email, Address, Gender, Password, Confirm password. Ngày sinh không lỗi vì spinner mặc định 2000-01-01. `SENDER_CALLS=0` (không mở kết nối). |
| Username `ab`, các trường khác hợp lệ | Chỉ lỗi Username. `SENDER_CALLS=0`. |
| Mật khẩu 7 ký tự | Chỉ lỗi Password. |
| Mật khẩu 8 ký tự nhưng toàn khoảng trắng | Lỗi Password. |
| Ngày sinh là hôm nay | Lỗi Date of birth. |
| Ngày sinh là hôm qua, dữ liệu hợp lệ | Không lỗi. |
| Giới hạn trên của `SpinnerDateModel` | `SPINNER_END=2026-12-01`, `TODAY=2026-12-02`, `ALLOWS_TODAY=false`. |
| Mô phỏng bấm mũi tên lên từ 2000-01-01 | 9831 bước, giá trị cuối là **2026-12-01** (hôm qua), `ALLOWS_TODAY=false`. |

Các kiểm tra trên là kiểm tra logic/model. Phần bấm thật trên GUI được kiểm ở mục 4.2.

### 4.2 Kết quả điều khiển GUI thật

Driver chạy trên display thật (không headless), dùng đúng `HomeFrame`/`RegistrationDialog` của app, bấm nút bằng `doClick()` và bấm mũi tên spinner thật; ảnh chụp render bằng `printAll` sau mỗi trạng thái. Tổng **75 kiểm tra PASS, 0 FAIL**.

| Việc người dùng yêu cầu | Kết quả thật | Ảnh |
|---|---|---|
| Mở app, bấm "Create Account" | Cửa sổ `Chat System - Registration`; dialog mở, tiêu đề "Create Account", kích thước 560×760. | `01_home.png`, `02_dialog_initial.png` |
| Dialog đủ 8 trường | 4 `JTextField` + 2 `JPasswordField` + 1 `JSpinner` + 1 `JComboBox` = 8; đủ 8 nhãn: Full name, Username, Email address, Address, Date of birth (YYYY-MM-DD), Gender, Password, Confirm password. | `02_dialog_initial.png` |
| Để trống rồi bấm "Create Account" | 7 lỗi hiện dưới đúng ô: Full name, Username, Email, Address, Gender, Password, Confirm password. Ngày sinh không lỗi vì spinner mặc định 2000-01-01 hợp lệ. `feedbackLabel` trống; không có chuỗi "Could not connect". Trong dialog thứ hai có sender đếm, bấm submit khi để trống gọi sender **0 lần** — xác nhận không mở kết nối. | `03_blank_errors_top.png`, `04_blank_errors_bottom.png` |
| Username `ab` | Chỉ trường Username lỗi: "Username must contain 3-30 letters, digits, or underscores."; không mở kết nối. | `05_username_error.png` |
| Mật khẩu 7 ký tự | Chỉ trường Password lỗi: "Password must contain at least 8 characters."; không mở kết nối. | `06_password_error.png` |
| Mật khẩu và xác nhận khác nhau | Chỉ trường Confirm password lỗi: "The passwords do not match." | `07_mismatch_error.png` |
| Bấm mũi tên lên liên tục | Bấm thật 9831 lần, dừng ở **2026-12-01** (hôm qua); `getNextValue()` trả `null`; không bao giờ tới 2026-12-02. | `09_spinner_at_max.png` |
| Gõ tay hôm nay `2026-12-02` | Lỗi Date of birth: "Date of birth must be between 1900-01-01 and yesterday." | `08_dob_today_error.png` |
| Gõ `02/12/2026` và `not-a-date` | Cả hai đều lỗi Date of birth với cùng thông báo (định dạng spinner là `yyyy-MM-dd`). | — |
| Bấm "Cancel" | Dialog đóng; cửa sổ chủ vẫn mở. Ảnh sau Cancel giống hệt ảnh màn hình chủ ban đầu (cùng SHA-256). | `10_after_cancel.png` |
| (Bổ sung) Dữ liệu hợp lệ | Dialog thứ hai dùng sender giả (không gọi mạng, không đụng DB): không còn lỗi validation, feedback "Account created successfully.", dialog tự đóng, handler nhận đúng username, sender gọi đúng 1 lần. | `11_valid_inputs.png` |

Ảnh nằm ngoài repo tại `C:\Users\amanh\AppData\Local\Temp\opencode\phase5_gui\`. Agent không đọc được ảnh, nên phần **thẩm mỹ/hiển thị trực quan** (font, màu, căn lề, có bị che hay không) vẫn nên được người dùng mở ảnh xem lại; các hành vi ở bảng trên đã được chạy thật và kiểm bằng trạng thái component.

## 5. Tiêu chí hoàn thành

1. `mvn -q -pl common,user-client -am compile` thoát mã 0 — **PASS** (đã chạy).
2. `mvn -q -pl user-client -am package -DskipTests` thoát mã 0 và có `user-client/target/user.jar` — **PASS** (đã chạy).
3. `java -jar user-client/target/user.jar` mở cửa sổ có nút "Create Account", bấm nút mở dialog đủ 8 trường — **PASS**. Driver bấm thật nút trên `HomeFrame`, dialog mở đúng tiêu đề, đủ 8 trường và 8 nhãn (mục 4.2).
4. Bấm "Create Account" khi để trống, mỗi trường trống có thông báo dưới ô, không mở kết nối — **PASS**. 7 nhãn lỗi hiện đúng dưới ô của mình; ngày sinh mặc định hợp lệ nên không lỗi; feedback trống; không có "Could not connect"; sender đếm được gọi 0 lần.
5. Username `ab` báo lỗi ở trường Username; mật khẩu 7 ký tự báo lỗi ở trường Password — **PASS**. Đúng hai thông báo, không mở kết nối; thêm ca xác nhận sai báo "The passwords do not match.".
6. Spinner ngày sinh không cho chọn hôm nay, dừng ở hôm qua — **PASS**. Bấm thật mũi tên lên 9831 lần dừng ở 2026-12-01; gõ tay 2026-12-02 hoặc giá trị rác đều báo lỗi ở trường ngày sinh.
7. Ghi rõ mục 3–6 nếu agent không xem được màn hình — **ĐÃ XỬ LÝ**. Agent không đọc được ảnh, nên 3–6 được xác nhận bằng cách điều khiển GUI thật và đọc trạng thái component; ảnh chụp được lưu ngoài repo để người dùng xem lại phần hiển thị.

## 6. Hai cải tiến bắt buộc và vị trí trong code

### (a) Ngày sinh tối đa là hôm qua

- **Spinner:** `RegistrationDialog.createDateOfBirthSpinner()`, `RegistrationDialog.java:409-431`. Đoạn `:417-430` lấy `Calendar latest`, trừ 1 ngày, đặt `23:59:59.999` rồi truyền làm cận trên của `SpinnerDateModel`, nên không thể chọn hôm nay.
- **Kiểm tra lại phía client:** `RegistrationDialog.validateInputs()`, `RegistrationDialog.java:223-231`. `latest = LocalDate.now(ZoneId.systemDefault()).minusDays(1)`; ngày sinh phải parse được và nằm trong `1900-01-01` đến `latest`.

### (b) Kiểm tra mật khẩu ≥ 8 và regex username, lỗi theo từng trường

- **Username regex:** `RegistrationDialog.validateInputs()`, `RegistrationDialog.java:210-213` — `[A-Za-z0-9_]{3,30}`, thông báo "Username must contain 3-30 letters, digits, or underscores."
- **Mật khẩu ≥ 8 và không toàn khoảng trắng:** `RegistrationDialog.validateInputs()`, `RegistrationDialog.java:237-239`.
- **Xác nhận mật khẩu:** `RegistrationDialog.java:241-243`.
- **Mỗi trường một nhãn lỗi:** khai báo `RegistrationDialog.java:71-78`; tạo nhãn bằng `createErrorLabel()` tại `:401-407` (font `FONT_SMALL`, màu `ChatTheme.DANGER`); gắn ngay dưới ô nhập qua các lời gọi `addField(...)` tại `:288-295` và phần thân `addField` tại `:333-347`; hiện lỗi bằng `displayErrors()` tại `:356-360`.
- **Chạy trước khi tạo `RegisterRequest`:** `submitRegistration()` tại `:123-189`; nếu `errors` không rỗng thì hiện lỗi và `return` trước khi gọi `registrationSender`.

## 7. Ràng buộc khác

- Không hard-code `Color` trong client: chỉ dùng `ChatTheme.*`; `ChatTheme` là nơi định nghĩa màu.
- Không log mật khẩu hay `RegisterRequest.toString()` đầy đủ. `SocketClient` chỉ log độ dài dòng khi parse lỗi.
- Không gọi `onRegistered` từ `HomeFrame`; chỉ có comment nhắc việc này sẽ làm ở phase 6.
- Không tạo đăng nhập, màn hình đăng nhập, action ngoài `REGISTER`, hay model `UserProfile`.
- `mvn package` có tạo `user-client/dependency-reduced-pom.xml` (sản phẩm của maven-shade-plugin); file này **đã xoá** sau khi chạy, không nằm trong git. Lần kiểm GUI này nó xuất hiện lại (có thể do lần `package` trước), đã xoá lại; nếu chạy lại `package`, file sẽ được tạo lại.
- Driver GUI và ảnh chụp chỉ nằm trong `%TEMP%\opencode\` (mã nguồn driver, class, ảnh), **không** thêm file nào vào repo.
- Ca "dữ liệu hợp lệ" dùng `RegistrationDialog` với sender giả trả `ResponseEnvelope` thành công; không gọi mạng, không ghi DB, không đụng `server/`.

## 8. Trạng thái git

- Không chạy `git add`, `git commit`, `git push`.
- `git status -uall --short` sau phase: đúng 6 file mới (5 file Java và `config/client.properties.example`) + `REPORT_PHASE_5.md` mới + `AI_LOG.md` đã sửa; không có `dependency-reduced-pom.xml`, không có file driver/ảnh. Người dùng tự commit.
