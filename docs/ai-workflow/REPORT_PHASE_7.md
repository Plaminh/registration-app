# REPORT PHASE 7 — Test và chuẩn bị đóng gói

Trạng thái: **HOÀN THÀNH** (mọi tiêu chí đã chạy thật; hai mục GUI/Ctrl+C cần người kiểm tra được
ghi rõ bên dưới).

## Môi trường đo

- JDK: Eclipse Temurin `25.0.5` (`java -version` báo `openjdk version "25.0.5"`).
- Maven: `3.10.2`, chạy trên JDK 25.
- Docker: `29.3.1`, Compose `v5.1.1`; container `registration-app-db` đang `Up (healthy)` ở
  `127.0.0.1:55433`.
- Hệ điều hành: Windows; shell PowerShell.
- Không mở, in hay sao chép `.env`. Không đưa mật khẩu thật vào file, command line, log hay report.

## File đã tạo

| File | Nội dung |
|---|---|
| `common/src/test/java/com/chat/common/protocol/ProtocolValidatorTest.java` | 6 test cho `parseRequest` |
| `common/src/test/java/com/chat/common/dto/auth/RegisterRequestTest.java` | 5 test cho `decodePayload`, `toString`, `RegisterResult` |
| `server/src/test/java/com/chat/server/handler/impl/RegisterHandlerTest.java` | 7 test `RegisterHandler` với PostgreSQL thật |
| `server/src/test/java/com/chat/server/repository/RegexParityTest.java` | 2 test so regex email Java và PostgreSQL |
| `user-client/src/test/java/com/chat/user/view/RegistrationDialogTest.java` | 9 test headless cho `RegistrationDialog` |
| `README.md` | Hướng dẫn chạy ở thư mục gốc |
| `docs/ai-workflow/REPORT_PHASE_7.md` | Report này |

## File đã sửa

| File | Thay đổi |
|---|---|
| `docs/ai-workflow/AI_LOG.md` | Thêm một dòng cho phase 7 (cột review để trống) |

Không sửa production code, không sửa `pom.xml`, không thêm dependency. Không có thay đổi nào cần ghi
theo mục "sửa production code" vì không test nào lộ lỗi production.

## Số test theo module

### Không có DB (`TEST_DB_PASSWORD` không đặt)

| Module | Chạy | Skipped | Failures | Errors |
|---|---:|---:|---:|---:|
| `common` | 11 | 0 | 0 | 0 |
| `user-client` | 9 | 0 | 0 | 0 |
| `server` | 1 | 8 | 0 | 0 |
| **Tổng** | **21** | **8** | **0** | **0** |

- `RegisterHandlerTest`: 7 test bị skip vì thiếu `TEST_DB_PASSWORD` (dùng `Assumptions`, không fail).
- `RegexParityTest`: test Java regex chạy (1), test so với PostgreSQL bị skip (1).
- Kết quả lệnh: `mvn -q test` → `MVN_TEST_EXIT=0`. Lần chạy đầy đủ trước đó cũng `BUILD SUCCESS`.

### Có DB (`TEST_DB_PASSWORD` đặt)

| Module | Chạy | Skipped | Failures | Errors |
|---|---:|---:|---:|---:|
| `common` | 11 | 0 | 0 | 0 |
| `user-client` | 9 | 0 | 0 | 0 |
| `server` | 9 | 0 | 0 | 0 |
| **Tổng** | **29** | **0** | **0** | **0** |

- `RegisterHandlerTest`: 7/7 chạy thật, không skipped.
- Kết quả lệnh: `mvn test` → `BUILD SUCCESS`.

Cách bố trí DB cho lần chạy có DB: vì phiên này không có `TEST_DB_PASSWORD` và không được đọc
`.env`, tôi dựng một container PostgreSQL 16 dùng-một-lần (`postgres:16-alpine`, cùng image với
`compose.yaml`) ở `127.0.0.1:55434`, nạp schema từ `script/schema.sql`, đặt `TEST_DB_URL`,
`TEST_DB_USER`, `TEST_DB_PASSWORD` bằng một mật khẩu chỉ dùng cho test (không phải mật khẩu thật),
rồi xoá container sau khi chạy. DB thật của project không bị dùng cho test và không bị sửa. Khi người
dùng đặt `TEST_DB_PASSWORD` cho DB thật, test dùng mặc định
`jdbc:postgresql://localhost:55433/registration_app` / user `registration_app`.

## Số vòng BCrypt

Hash lưu trong DB sau khi đăng ký hợp lệ có dạng `$2a$10$...` → **10 vòng** (đo từ tiền tố hash, đúng
một lần chạy test đăng ký hợp lệ).

## Kết quả `DuplicateKeyException`

Insert hai lần cùng username qua `UserRepository.insert` (bỏ qua `existsByUsername`) **có ném**
`org.springframework.dao.DuplicateKeyException`. Nguyên nhân gốc là
`org.postgresql.util.PSQLException` với `SQLState = 23505`. Kết luận: Spring JDBC trong cấu hình này
dịch đúng unique violation của PostgreSQL thành `DuplicateKeyException`.

## Bảng so sánh regex email Java và PostgreSQL

Regex Java của `RegisterHandler`: `^[^\s@]+@[^\s@]+\.[^\s@]+$` (lấy qua reflection từ
`EMAIL_PATTERN`). Regex POSIX trong DB: `^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$`, chạy bằng
`SELECT ?::text ~ ?`.

| Email | Java | PostgreSQL | Khớp |
|---|---|---|---|
| `a@b.c` | true | true | có |
| `a@@b.co` | false | false | có |
| `a b@c.de` | false | false | có |
| `a@b` | false | false | có |
| `user.name+tag@example.co.uk` | true | true | có |

Không có khác biệt trên 5 chuỗi biên; không sửa production code.

## Mã lỗi thật cho `dateOfBirth` sai định dạng

`decodePayload` với `"dateOfBirth":"2000/01/01"` trả **`INVALID_PAYLOAD`** (không phải
`VALIDATION_FAILED`). Test chấp nhận cả hai mã theo đặc tả và in mã thật; report ghi mã đo được.

## Tiêu chí hoàn thành

| # | Tiêu chí | Kết quả |
|---|---|---|
| 1 | `mvn test` ở gốc thoát mã 0 | **ĐẠT**. Không DB: 21 chạy / 8 skipped, exit 0. Có DB: 29 chạy / 0 skipped, `BUILD SUCCESS`. |
| 2 | Chạy cả có DB và không DB; có DB thì `RegisterHandlerTest` chạy thật | **ĐẠT**. Số liệu ở hai bảng trên; có DB 7/7 test handler chạy, 0 skipped. |
| 3 | `server/target/server.jar` và `user-client/target/user.jar` tồn tại sau `mvn -DskipTests package` | **ĐẠT**. `server.jar` = 15.645.467 byte; `user.jar` = 3.423.444 byte; `BUILD SUCCESS`. Đã xoá `user-client/dependency-reduced-pom.xml` sinh thêm. |
| 4 | `java -jar server/target/server.jar` khởi động, log có `listening on port 5051`, dừng bằng Ctrl+C | **Một phần — cần người kiểm tra**. Đã chạy từ thư mục gốc: log có `TCP chat server listening on port 5051`, cổng 5051 ở trạng thái `Listen`, sau đó đóng. Phiên này không gửi được Ctrl+C vào tiến trình nên đã dừng bằng `Stop-Process`; hành vi Ctrl+C cần người dùng xác nhận. |
| 5 | `java -jar user-client/target/user.jar` mở được cửa sổ | **Một phần — cần người kiểm tra**. Tiến trình chạy, `MainWindowTitle = 'Chat System - Registration'`; chưa quan sát được nội dung render nên cần người kiểm tra bằng mắt. |
| 6 | `README.md` tồn tại, `grep -i password` chỉ thấy tên biến/chỗ giữ chỗ | **ĐẠT**. Chỉ thấy `POSTGRES_PASSWORD` và `TEST_DB_PASSWORD` (tên biến, không có giá trị); không có mật khẩu thật. |
| 7 | `REPORT_PHASE_7.md` đủ các mục | **ĐẠT**. File này. |

## Ghi chú thêm về test client headless

- Màn hình trống: 7 nhãn lỗi (Full name, Username, Email, Address, Gender, Password, Confirm
  password). Nhãn ngày sinh không lỗi vì spinner luôn có giá trị hợp lệ mặc định `2000-01-01`;
  đúng như quan sát GUI ở phase 5/6. Sender không được gọi.
- `dialog.dispose()` sau phản hồi thành công **không quan sát được headless** vì không thể tạo
  `JDialog` khi `java.awt.headless=true`. Test kiểm `onRegistered` nhận đúng username và thông báo
  thành công; việc đóng dialog đã được xác nhận ở lần chạy GUI phase 6 và bằng đọc mã
  `handleRegistrationResponse`. Không thêm cờ vào production code để tránh sửa ngoài phạm vi.
- Các ca chờ callback trên EDT đều dùng `SwingUtilities.invokeAndWait(() -> {})` để đồng bộ.

## Dọn dữ liệu test

- Test DB dùng tiền tố `junit_`; `@AfterEach` xoá đúng các hàng đó bằng
  `username LIKE 'junit\_%' ESCAPE '\'`.
- Container test tạm và volume dữ liệu ẩn danh của nó đã được xoá, nên không còn dữ liệu test.
- DB thật của project: kiểm tra `left(username, 6) = 'junit_'` → **0 hàng**;
  `left(username, 4) = 'e2e_'` → **0 hàng**. Không xoá dữ liệu nào khác.

## Rủi ro còn lại

- **Chưa có TLS** cho socket TCP; dữ liệu đăng ký đi qua mạng dạng rõ.
- **Mật khẩu gửi dạng chữ rõ** trong JSON trên TCP (trước khi server băm bằng BCrypt).
- **`String` mật khẩu tạm trong bộ nhớ Swing**: `new String(char[])` không xoá được; chỉ giảm thiểu
  bằng cách xoá `char[]` gốc, chờ GC.
- **Không có đăng nhập/phiên**: bản rút gọn chỉ đăng ký; không có xác thực sau khi tạo tài khoản.
- **Ctrl+C** và **kiểm tra GUI bằng mắt** cần người dùng xác nhận (mục 4 và 5 ở trên).
