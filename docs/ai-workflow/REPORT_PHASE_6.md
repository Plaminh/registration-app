# REPORT_PHASE_6 — Nối callback và chạy end-to-end với DB thật

**Trạng thái:** HOÀN THÀNH — tiêu chí 1, 2, 3, 4 đều **ĐẠT**. Toàn bộ **S1–S8 đã chạy thật** trên GUI production, server thật và PostgreSQL thật; cả 8 kịch bản **ĐẠT**, không có kịch bản nào còn "CẦN NGƯỜI KIỂM TRA".

**Ngày chạy:** 2026-12-02 (lần chạy cuối khoảng 13:04–13:08 giờ máy)
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| JDK (`java -version`) | Eclipse Temurin **25.0.5** (`openjdk version "25.0.5" 2026-10-20 LTS`) — đúng JDK 25 |
| Maven (`mvn -v`) | Apache Maven **3.10.2**, `Java version: 25.0.5` |
| Docker | Docker **29.3.1**, Docker Compose **v5.1.1** |
| `.env` | Có ở thư mục gốc (`Test-Path .env` = True). **Không mở, không đọc, không in nội dung.** `docker compose` và server tự nạp file này. |
| Database | `docker compose up -d` thoát mã **0**. `db-init` tạo schema mới (`Initializing schema...` → `Registration app schema created successfully.`) rồi ghi `Database initialization step completed.`; container `registration-app-db` đang **Up (healthy)** và được giữ chạy. |
| Server | `java -jar server/target/server.jar` ghi `TCP chat server listening on port 5051` ở cả hai lần chạy S1–S6 và S7–S8; server đã dừng sau mỗi lần. |
| Client | `java -jar user-client/target/user.jar` đã được smoke launch: cửa sổ có tiêu đề **Chat System - Registration**, sau đó dừng. Phần thao tác S1–S8 dùng một driver Java tạm **ngoài repo** nạp đúng `HomeFrame`/`RegistrationDialog` production từ `user-client/target/classes` và `common/target/classes`; driver mở GUI thật trên display thật, bấm nút và đọc nhãn thật. Driver không nằm trong git. |

Tên DB/user dùng trong các lệnh SQL bên dưới là `registration_app`, lấy từ biến môi trường của container (`printenv POSTGRES_USER POSTGRES_DB`), **không đọc `.env`**. Không có mật khẩu nào trong report này.

## 2. File đã sửa

| File | Thay đổi |
|---|---|
| `user-client/src/main/java/com/chat/user/view/HomeFrame.java` | `openRegistrationDialog()` (dòng 68–74) nối callback: `new RegistrationDialog(socketClient).onRegistered(this::showRegisteredUser).createDialog(SwingUtilities.getWindowAncestor(this))`. Không đổi chữ ký `RegistrationDialog`. |
| `user-client/src/main/java/com/chat/user/UserApplication.java` | **Không sửa.** File đã tạo `SocketClient` và truyền vào `new HomeFrame(socketClient)` từ phase 5, đúng yêu cầu "nếu cần". |

Không sửa protocol, `RegisterRequest`, schema, `compose.yaml`, pom hay thêm dependency. Không tạo file mã nguồn mới trong repo.

## 3. Lệnh đã chạy và kết quả thật

| # | Lệnh / hành động | Kết quả |
|---|---|---|
| 1 | `java -version` | Temurin **25.0.5** — đúng JDK 25. |
| 2 | `docker compose up -d` (không `--env-file`) | Thoát mã **0**; `db-init` tạo schema mới rồi ghi `Database initialization step completed.`; `postgres` healthy. |
| 3 | `mvn -q -DskipTests package` ở gốc | Thoát mã **0**. |
| 4 | Kiểm tra jar | `server/target/server.jar` = **15.645.467** byte; `user-client/target/user.jar` = **3.423.444** byte. Cả hai tồn tại. |
| 5 | Xoá `user-client/dependency-reduced-pom.xml` sau `package` | File có xuất hiện (sản phẩm của `maven-shade-plugin`) và **đã xoá**; không nằm trong git. |
| 6 | Chạy server nền cho S1–S6 | Log thật: `TCP chat server listening on port 5051`; sau đó dừng server. |
| 7 | Chạy driver GUI S1–S6 | **25 PASS, 0 FAIL** (`RESULT passed=25 failed=0`), gồm S1–S6 và các kiểm tra phụ. |
| 8 | Kiểm DB ngay sau S1–S6 | 1 hàng: username `e2e_user1`, email `e2e1@example.com`, gender `female`, DOB `2000-01-01`, hash `$2a$` — đúng S1; S2–S6 không thêm hàng. |
| 9 | Tắt server rồi chạy driver GUI S7–S8 | **10 PASS, 0 FAIL** (`RESULT passed=10 failed=0`); server được driver bật lại và log `TCP chat server listening on port 5051`; sau đó server dừng. |
| 10 | Kiểm DB sau S8 | 2 hàng `e2e_user1` và `e2e_user7`; cả hai `gender = female`, hash bắt đầu `$2a$`; S8 tạo đúng `e2e_user7`. |
| 11 | `DELETE FROM users WHERE username ILIKE 'e2e_%';` | `DELETE 2` — xoá đúng hai hàng test. |
| 12 | `SELECT count(*) FROM users WHERE username ILIKE 'e2e_%';` | **0**. |
| 13 | `git status -uall --short` sau commit | Chỉ còn `AI_LOG.md` sửa và `REPORT_PHASE_6.md` mới; `HomeFrame.java` đã commit. Không có file lạ, không có `dependency-reduced-pom.xml`. |
| 14 | `mvn -q -DskipTests package` lần kiểm cuối | Thoát mã **0**; đã xoá lại `user-client/dependency-reduced-pom.xml`. |
| 15 | `Select-String` trong `HomeFrame.java` | Dòng **71**: `.onRegistered(this::showRegisteredUser)`. |

## 4. Kịch bản S1–S8

Tất cả đã chạy thật trên GUI production, không phải mô phỏng. Cột "Kết quả thực tế" ghi đúng những gì driver đọc được từ component/nhãn và DB.

| # | Trạng thái | Thao tác | Kết quả thực tế |
|---|---|---|---|
| S1 | **ĐẠT** | Điền đủ: username `e2e_user1`, email `e2e1@example.com`, giới tính Female, ngày sinh `2000-01-01`, mật khẩu thử 8+ ký tự trùng xác nhận. Bấm "Create Account". | Feedback **"Account created successfully."**; dialog **đóng**; màn hình chủ hiện **"Account created: e2e_user1"**. DB có 1 hàng: username `e2e_user1`, email `e2e1@example.com`, gender `female`, DOB `2000-01-01`, hash `$2a$`. |
| S2 | **ĐẠT** | Lặp lại S1 với username `E2E_USER1` (khác hoa thường), email khác. | Feedback chung **"Username already exists"**; dialog vẫn mở; nút "Create Account" bật lại; không có lỗi kết nối; **không có hàng mới**. |
| S3 | **ĐẠT** | Username `e2e_user2`, email `e2e1@example.com` (trùng email S1). | Feedback **"Email already exists"**; dialog vẫn mở; nút bật lại; không có lỗi kết nối; **không có hàng mới**. |
| S4 | **ĐẠT** | Dùng username `e2e_user4`, mật khẩu 7 ký tự. | Lỗi tại trường Password: **"Password must contain at least 8 characters."**; dialog vẫn mở; feedback chung trống; **không có hàng mới**. |
| S5 | **ĐẠT** | Username `e2e-user` (có dấu gạch ngang). | Lỗi tại trường Username: **"Username must contain 3-30 letters, digits, or underscores."**; dialog vẫn mở; feedback chung trống; **không có hàng mới**. |
| S6 | **ĐẠT** | Ngày sinh hôm nay (2026-12-02). | Spinner có cận trên là **hôm qua (2026-12-01)**; gõ tay hôm nay bị lỗi tại trường Date of birth: **"Date of birth must be between 1900-01-01 and yesterday."**; dialog vẫn mở; **không có hàng mới**. |
| S7 | **ĐẠT** | Tắt server (server không mở cổng 5051), rồi bấm "Create Account" với dữ liệu hợp lệ mới, username `e2e_user7`. | Feedback **"Could not connect to the server."**; dialog vẫn mở; nút "Create Account" bật lại; **không có hàng mới**. |
| S8 | **ĐẠT** | Bật lại server, chờ `TCP chat server listening on port 5051`, gửi lại đúng dữ liệu S7. | **"Account created successfully."**; dialog đóng; màn hình chủ hiện **"Account created: e2e_user7"**; DB có 1 hàng: username `e2e_user7`, email `e2e7@example.com`, gender `female`, hash `$2a$`. |

Ghi chú S7/S8: sau khi server bị dừng, `SocketClient` ghi warning `Connection to the server was lost: Connection reset` (đúng kỳ vọng), rồi **kết nối lại thành công** khi server được bật lại. Không có hiện tượng treo nút hay treo dialog.

### 4.1 Lệnh SQL đã dùng để kiểm chứng

Chạy trong PowerShell tại thư mục gốc `registration-app/`. Các lệnh dùng `docker compose exec` nên không cần nhập mật khẩu; không in nội dung `.env`.

**S1 — hàng vừa tạo:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -F '|' -c "SELECT username, email, gender, date_of_birth, left(password_hash, 4) AS hash_prefix FROM users WHERE username = 'e2e_user1';"
```

Kết quả thật: 1 hàng `e2e_user1|e2e1@example.com|female|2000-01-01|$2a$`.

**S2 — không thêm hàng khi trùng username khác hoa thường:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE lower(username) = lower('e2e_user1');"
```

Kết quả thật: `1` (không phải `2`).

**S3 — email S1 vẫn chỉ có 1 hàng; username `e2e_user2` không được tạo:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE lower(email) = lower('e2e1@example.com');"
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username = 'e2e_user2';"
```

Kết quả thật: `1` rồi `0`.

**S4 — mật khẩu 7 ký tự không tạo hàng:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username = 'e2e_user4';"
```

Kết quả thật: `0`.

**S5 — username có dấu gạch ngang không tạo hàng:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username = 'e2e-user';"
```

Kết quả thật: `0`.

**S6 — ngày sinh hôm nay không tạo hàng:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username = 'e2e_user6';"
```

Kết quả thật: `0`.

**S7 — khi server tắt, không tạo hàng:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username = 'e2e_user7';"
```

Kết quả thật: `0` trước khi bật lại server.

**S8 — sau khi bật lại server và gửi lại, hàng được tạo:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -F '|' -c "SELECT username, gender, left(password_hash, 4) AS hash_prefix FROM users WHERE username = 'e2e_user7';"
```

Kết quả thật: 1 hàng `e2e_user7|female|$2a$`.

**Kiểm tra tổng hợp sau S1–S8 (trước khi dọn):**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -F '|' -c "SELECT username, email, gender, left(password_hash, 4) AS hash_prefix FROM users WHERE username ILIKE 'e2e_%' ORDER BY username;"
```

Kết quả thật: 2 hàng — `e2e_user1|e2e1@example.com|female|$2a$` và `e2e_user7|e2e7@example.com|female|$2a$`; S2–S7 không thêm hàng.

**Dọn dữ liệu test:**

```powershell
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "DELETE FROM users WHERE username ILIKE 'e2e_%';"
docker compose exec -T postgres psql -U registration_app -d registration_app -X -A -t -c "SELECT count(*) FROM users WHERE username ILIKE 'e2e_%';"
```

Kết quả thật: `DELETE 2` rồi `0`.

## 5. Tiêu chí hoàn thành

1. `mvn -q -DskipTests package` ở gốc thoát mã 0 — **ĐẠT** (đã chạy, exit 0).
2. `server/target/server.jar` và `user-client/target/user.jar` tồn tại — **ĐẠT** (15.645.467 byte và 3.423.444 byte).
3. Có bảng kết quả S1–S8 trong REPORT với trạng thái ĐẠT / KHÔNG ĐẠT / CẦN NGƯỜI KIỂM TRA, kèm thông báo thực tế — **ĐẠT**: bảng ở mục 4 có đủ 8 kịch bản, cả 8 ghi **ĐẠT** kèm thông báo thực tế và bằng chứng DB.
4. Sau khi dọn dữ liệu test, `SELECT count(*) FROM users WHERE username ILIKE 'e2e_%';` trả về 0 — **ĐẠT** (đã chạy `DELETE` = 2 hàng và `SELECT` = 0).

## 6. Ghi chú và rủi ro

- **Không có mật khẩu trong report.** Các kịch bản chỉ nói "mật khẩu thử 8+ ký tự"; mật khẩu thật chỉ nằm trong input test tạm thời.
- **Wiring đã compile và chạy thật:** `HomeFrame` gọi `onRegistered(this::showRegisteredUser)` trước `createDialog`, nên khi server trả thành công, `showRegisteredUser` chạy trước khi dialog `dispose()` và nhãn màn hình chủ đổi thành "Account created: <username>".
- **S7/S8 hoạt động đúng:** sau khi server tắt, client báo "Could not connect to the server." thay vì treo; khi server bật lại, client kết nối lại và gửi lại thành công. Không thấy lỗi cần chuyển sang phase sau.
- **Driver GUI là file tạm ngoài repo**, không commit, không phải dependency mới. Nó dùng đúng class production đã đóng trong `user.jar`; `java -jar user-client/target/user.jar` vẫn được smoke launch riêng.
- **FlatLaf:** cảnh báo native-access của JDK 25 (nếu có) không phải lỗi ứng dụng; các lần chạy driver dùng `--enable-native-access=ALL-UNNAMED`.
- **DB để chạy tiếp:** container `registration-app-db` vẫn Up (healthy); server và client đã dừng. Không dùng `docker compose down -v`.
- **Không sửa** `server/`, DDL, `compose.yaml`, protocol, `RegisterRequest`, pom; không thêm dependency.

## 7. Trạng thái git

- Đã commit phần code theo yêu cầu: `dd14449 feat: wire registration flow end to end` (chỉ `HomeFrame.java`).
- Sau commit: `AI_LOG.md` sửa và `REPORT_PHASE_6.md` mới vẫn chưa commit; người dùng có thể commit phần tài liệu.
- Không có `dependency-reduced-pom.xml`, không có file test/driver trong repo.
- Không commit `.env` và không đọc nội dung `.env`.
