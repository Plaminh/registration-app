# REPORT_PHASE_4 — Server: handler và TCP

**Trạng thái:** PASSED (1 mục cần người dùng xác nhận: Ctrl+C)

**Ngày chạy:** 2026-12-02
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| JDK (`java -version`) | Eclipse Temurin **25.0.5** (`openjdk version "25.0.5" 2026-10-20 LTS`) — đúng JDK 25 |
| Maven (`mvn -v`) | Apache Maven **3.10.2**, `Java version: 25.0.5` |
| Docker | Docker **29.3.1**, daemon chạy |
| `.env` | Có tại thư mục gốc (`Test-Path .env` = True). **Không mở, không đọc, không in nội dung.** Docker Compose và server tự nạp. |
| Cổng 5051 trước khi chạy server | Trống (`PORT_5051_FREE`). |

Mọi lệnh Maven/Java chạy bằng JDK 25. Mật khẩu test tạm chỉ nằm trong JSON gửi qua socket; report này không ghi lại mật khẩu.

## 2. File đã tạo

Tất cả nằm dưới `server/src/main/java/com/chat/server/`:

| File | Nội dung |
|---|---|
| `handler/ActionHandler.java` | Interface `action()`, `actions()`, `handle(RequestEnvelope)`; không có `SessionContext`. |
| `handler/ActionDispatcher.java` | `@Component`, `EnumMap` từ `List<ActionHandler>`; xử lý action null, thiếu handler, `ProtocolValidationException`, `DuplicateKeyException`, `IllegalArgumentException`, lỗi khác (log ERROR, không kèm payload/mật khẩu). |
| `handler/impl/RegisterHandler.java` | `@Component`; decode → validate → check username → check email → BCrypt → insert role `USER` → trả `RegisterResult` trong `ResponseEnvelope`. |
| `config/ProtocolConfig.java` | Bean `ObjectMapper` (JavaTimeModule, tắt timestamp, tắt adjust dates) giống client. |
| `socket/TcpSocketServer.java` | `@Component`, `SmartLifecycle`; `ServerSocket` cổng `${chat.server.port:5051}`; gộp parse–dispatch–ghi; đọc bằng `JsonLineReader`; xử lý dòng quá dài và lỗi parse. |
| `ChatServerApplication.java` | `@SpringBootApplication`, chạy với `WebApplicationType.NONE`. |

Không thêm dependency, không sửa DDL/`compose.yaml`/pom.

## 3. Quyết định

- **Gộp `RequestHandler` vào `TcpSocketServer`** theo đúng lựa chọn của phase: `handle(String jsonLine)` parse request, gọi dispatcher, trả `ResponseEnvelope`; `serve` lo đọc/ghi dòng. Ít hơn một lớp, logic vẫn tách thành hàm riêng.
- **Pool luồng:** `Executors.newSingleThreadExecutor` cho acceptor (`chat-acceptor`) và **`Executors.newCachedThreadPool`** cho worker (`chat-client`), đúng phương án phase cho phép. Không giới hạn cứng 256 như đồ án lớn.
- Lỗi nội bộ chỉ log action + requestId (không log payload, mật khẩu hay hash). Lỗi parse chỉ log `exception.getMessage()`.

## 4. Lệnh đã chạy và kết quả thật

| # | Lệnh / hành động | Kết quả |
|---|---|---|
| 1 | `mvn -q -pl server -am package -DskipTests` | Thoát mã **0**; có `server/target/server.jar` (15.643.153 byte). **Đạt** |
| 2 | `docker compose up -d` (không `--env-file`, tự đọc `.env`) | Thoát mã **0**; `registration-app-db` lên `Healthy`, `db-init` chạy trên volume mới. |
| 3 | Chờ `docker compose logs db-init` | Có `Initializing schema...`, `CREATE TABLE`, 5 `CREATE INDEX`, `Registration app schema created successfully.`, `Database initialization step completed.` **Đạt** |
| 4 | `java -jar server/target/server.jar` từ gốc (chạy nền, PID 27476) | Spring Boot 3.4.4, Java 25.0.5; log `TCP chat server listening on port 5051`; tiến trình còn sống sau khi khởi động. **Đạt** |
| 5 | Gửi JSON username `ab` qua `TcpClient` | `{"requestId":"p4-t4","success":false,"data":null,"errorCode":"VALIDATION_FAILED","message":"Username must contain 3-30 letters, digits, or underscores"}`. **Đạt** |
| 6 | Gửi JSON `phase4_user1` hợp lệ | `{"requestId":"p4-t5","success":true,"data":{"userId":1,"username":"phase4_user1"},"errorCode":null,"message":null}`. **Đạt** |
| 7 | `SELECT username, role, account_status FROM users WHERE username='phase4_user1';` | 1 hàng: `phase4_user1 | user | active`. **Đạt** |
| 8 | Gửi lại `phase4_user1` với email khác | `{"requestId":"p4-t6","success":false,"data":null,"errorCode":"ALREADY_EXISTS","message":"Username already exists"}`. **Đạt** |
| 9 | Gửi action `LOGIN` | `{"requestId":"p4-t7","success":false,"data":null,"errorCode":"UNKNOWN_ACTION","message":"Unknown protocol action"}`. **Đạt** |
| 10 | Dừng server (PID 27476) | Tiến trình đã thoát, cổng 5051 trống. Dừng bằng `Stop-Process -Force` vì server chạy nền không có console tương tác. **Đạt (có ghi chú)**; phần Ctrl+C được kiểm riêng ở mục 7.4 và cần người dùng xác nhận. |
| 11 | `DELETE FROM users WHERE username LIKE 'phase4_%';` | `DELETE 1`; `SELECT count(*) ...` trả **0**. **Đạt** |
| 12 | Kiểm log server | Không có mật khẩu test trong log (`NO_PASSWORD_IN_LOG`), không có dòng ERROR/WARN. |

## 5. Tiêu chí hoàn thành

1. `mvn ... package -DskipTests` thoát mã 0, có `server.jar` — **PASS** (đã chạy).
2. DB từ phase 1 chạy được và `.env` có sẵn — **PASS** (`Test-Path` = True; không đọc nội dung).
3. `java -jar server/target/server.jar`, log có `TCP chat server listening on port 5051`, không thoát ngay — **PASS** (đã chạy).
4. Username `ab` → `success:false`, `VALIDATION_FAILED`, đúng message — **PASS** (đã gửi/nhận).
5. Username mới → `success:true`, `data.userId` > 0; DB có `role=user`, `account_status=active` — **PASS** (đã gửi và SELECT).
6. Trùng username, email khác → `ALREADY_EXISTS` "Username already exists" — **PASS**.
7. Action `LOGIN` → `UNKNOWN_ACTION` — **PASS**.
8. Dừng server và ghi lại kết quả 7 mục — **PASS (có ghi chú)** về việc dừng tiến trình, nhưng **Ctrl+C cần human verification**: môi trường chạy lệnh không gửi được CTRL_C vào JVM (kể cả Java tối giản); xem mục 7.4.

7 mục kia đều tự chạy được; riêng "Ctrl+C tắt sạch" là mục duy nhất cần người dùng xác nhận.

## 6. Trạng thái sau khi kiểm tra

- **DB vẫn đang chạy**, volume `registration-app-data` được giữ nguyên. Không chạy `down -v`, không xoá volume.
- Dữ liệu test đã xoá sạch: còn **0 hàng** `phase4_%` (lần kiểm bổ sung tạo 1 hàng `phase4_ctrlc`, đã `DELETE 1`).
- Server đã dừng; cổng 5051 trống; không còn tiến trình `java ... server/target/server.jar`.
- Không dùng giá trị mật khẩu trong `.env`; chỉ dùng mật khẩu test tạm trong JSON gửi qua socket, và mật khẩu đó không xuất hiện trong log server, report hay `AI_LOG`.

## 7. Kiểm tra bổ sung theo yêu cầu review

### 7.1 Chạy lại lệnh

| Lệnh | Kết quả thật |
|---|---|
| `java -version` | Temurin **25.0.5** — đúng JDK 25 |
| `git status -uall --short` | Đúng 6 file Java phase 4 mới + `REPORT_PHASE_4.md` + `AI_LOG.md`; không có file lạ |
| `mvn -q -pl server -am package -DskipTests` | Thoát mã **0**; `server/target/server.jar` 15.643.153 byte |
| grep các từ khóa `LOGIN`, `SessionContext`, `PING`, `Chat-System`, `System.out` trong `server/src/main/java` | **NO_MATCH** |
| grep `password` (không phân biệt hoa/thường) | 11 dòng: `BCrypt.hashpw(...)`, kiểm tra độ dài mật khẩu, `NewUser` in `passwordHash=<redacted>`, tên cột `password_hash`/tham số `:passwordHash`. Không có dòng log mật khẩu. |

### 7.2 Đọc 3 file

- **`RegisterHandler.java`**: thứ tự đúng 1 decode → 2 `validate` → 3 `existsByUsername` → 4 `existsByEmail` → 5 `BCrypt.hashpw` → 6 `insert` + trả `RegisterResult`. Thông báo lỗi và thứ tự kiểm tra khớp `reference/02` mục 2.2 (username, email, họ tên 2–100, địa chỉ, mật khẩu ≥ 8, ngày sinh trước hôm nay). Role luôn `UserRole.USER`; client không chọn được.
- **`ActionDispatcher.java`**: bắt đúng thứ tự `ProtocolValidationException` → `DuplicateKeyException` → `IllegalArgumentException` → `Exception`; thông báo `"Username or email already exists"`, `"Invalid request arguments"`, `"An internal server error occurred"` khớp đặc tả. Dòng 53 `log.error` truyền **action + requestId + đối tượng `exception`** (stack trace), không truyền payload/mật khẩu.
- **`TcpSocketServer.java`**: dòng 116 `log.debug("Client disconnected: {}", exception.getMessage())`; dòng 132 `log.warn("Could not process protocol message: {}", exception.getMessage())`; dòng 78 `"Rejected connection: server is at capacity"`. Nhánh `MessageTooLargeException` (dòng 99–109) ghi `MESSAGE_TOO_LARGE` rồi `return` (đóng kết nối). Vì pool là `newCachedThreadPool`, nhánh "at capacity" gần như không xảy ra — đúng như phase cho phép.

### 7.3 Ca thật: JSON hỏng có chữ `password`

Chạy server trong console riêng (`start /min ... --logging.file.name=<file trong %TEMP%>`), gửi một dòng JSON hỏng có trường `password` (mật khẩu test tạm, không phải giá trị trong `.env`):

- Phản hồi: `{"requestId":null,"success":false,"data":null,"errorCode":"INVALID_JSON","message":"Malformed JSON protocol message"}`
- `Select-String` trên log server theo chuỗi mật khẩu và username test → **`NO_PAYLOAD_IN_LOG`**. Server **không** in lại nội dung dòng JSON hỏng.

### 7.4 Ctrl+C — **needs human verification**

Đã thử thật, không chỉ đọc code:

| Cách thử | Kết quả |
|---|---|
| `FreeConsole` + `AttachConsole(pid)` + `GenerateConsoleCtrlEvent(CTRL_C_EVENT, 0)` từ tiến trình phụ | `ATTACH=True`, `SENT=True`, nhưng JVM **không** tắt, không có log shutdown |
| `CTRL_BREAK_EVENT` cùng cơ chế | Tiến trình phụ bị dừng, JVM vẫn sống |
| `WM_CLOSE` vào cửa sổ console | Tiến trình tắt, cổng 5051 trống, nhưng **không** thấy log `HikariPool-1 - Shutdown...` nên không kết luận được hook đã chạy |
| Chương trình Java tối giản có shutdown hook (để loại trừ lỗi server) | `AttachConsole=True`, `GenerateConsoleCtrlEvent=True`, hook **không** chạy, tiến trình vẫn sống |

Kết luận: môi trường chạy lệnh này không gửi được CTRL_C vào JVM (kể cả Java tối giản), nên **không thể tự xác nhận** "Ctrl+C tắt sạch". Đây không phải lỗi code server. Cần người dùng bấm Ctrl+C trong terminal thật rồi xem log có `HikariPool-1 - Shutdown completed.` và tiến trình thoát.

### 7.5 Kết luận

**Không sửa gì.** Code khớp `reference/02`, `reference/09`; không phát hiện rò payload/mật khẩu ở 2 dòng log của `TcpSocketServer`.

## 8. Trạng thái git

- Không chạy `git add`, `git commit`, `git push`.
- `git status -uall --short` sau phase: 6 file Java mới dưới `server/src/main/java/com/chat/server/` (người dùng tự commit).
