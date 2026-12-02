# REPORT_PHASE_2 — Module common

**Trạng thái:** PASSED

**Ngày chạy:** 2026-12-02
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| JDK (`java -version`) | Eclipse Temurin **25.0.5** (`openjdk version "25.0.5" 2026-10-20 LTS`) — đúng JDK 25 |
| Maven (`mvn -v`) | Apache Maven **3.10.2**, `Java version: 25.0.5`, vendor Eclipse Adoptium |

Mọi lệnh Maven của phase này chạy bằng JDK 25.

## 2. File đã tạo

Tất cả nằm dưới `common/src/main/java/com/chat/common/`:

| File | Nội dung |
|---|---|
| `enums/ActionType.java` | Enum chỉ có `REGISTER`. |
| `enums/ErrorCode.java` | 9 giá trị: `INVALID_JSON`, `INVALID_REQUEST`, `MESSAGE_TOO_LARGE`, `UNKNOWN_ACTION`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`, `ALREADY_EXISTS`, `UNSUPPORTED_OPERATION`, `INTERNAL_ERROR`. Không có `CONFLICT`. |
| `enums/Gender.java` | `MALE`, `FEMALE`, `OTHER`. |
| `enums/UserRole.java` | `ADMIN`, `USER`. |
| `dto/RequestEnvelope.java` | Record `(requestId, action, data)` + compact constructor như reference 4.2; `toString()` che data. |
| `dto/ResponseEnvelope.java` | Record `(requestId, success, data, errorCode, message)` + compact constructor như reference 4.2. |
| `dto/auth/RegisterRequest.java` | Record 7 trường; `ContractChecks.text` cho 5 trường text, `dateOfBirth` không null; `toString()` che mật khẩu. |
| `dto/auth/RegisterResult.java` | Record `(long userId, String username)`; `userId > 0`, username qua `ContractChecks.text`. |
| `exception/ProtocolValidationException.java` | Checked exception giữ `errorCode` và `requestId`. |
| `protocol/ContractChecks.java` | Chỉ hàm `text(String, String)`. |
| `protocol/ProtocolConstants.java` | `MAX_MESSAGE_CHARS = 64 * 1024`. |
| `protocol/ProtocolValidator.java` | `parseRequest` + `decodePayload` và các helper; không có `parseEvent`/`readEventType`. |
| `protocol/MessageTooLargeException.java` | Checked exception (`extends Exception`), constructor nhận message. |
| `protocol/JsonLineReader.java` | `readLine(Reader, int)` đọc từng ký tự, bỏ `\r` cuối dòng, trả `null` ở EOF, ném `MessageTooLargeException` khi vượt giới hạn. |

Không sửa pom, không thêm dependency, không tạo file ngoài `common/src/main/java/com/chat/common/` (ngoài REPORT này).

## 3. Lệnh đã chạy và kết quả thật

| # | Lệnh | Kết quả |
|---|---|---|
| 1 | `mvn -q -pl common -am compile` | Thoát mã **0**. Sinh 14 file `.class` trong `common/target/classes`, khớp 14 file nguồn. **Đạt** |
| 2 | `mvn -q -pl common test` | Thoát mã **0** (chưa có test, đúng như phase dự kiến). **Đạt** |
| 3 | Liệt kê file + dòng `package` đầu file | Đủ 14 file, package đúng: `com.chat.common.dto`, `.dto.auth`, `.enums`, `.exception`, `.protocol`. **Đạt** (còn `.gitkeep` từ phase 0, không phải file nguồn) |
| 4 | Tìm `EventEnvelope\|AuthenticationResult\|PresenceStatus\|AccountStatus` trong `common/src/main/java` | **NO_MATCH** — không có kết quả. **Đạt** |
| 5 | Tìm `import org.springframework\|javax.swing\|java.awt` trong `common/src/main/java` | **NO_MATCH** — không có kết quả. **Đạt** |

## 4. Tiêu chí hoàn thành

1. `mvn -q -pl common -am compile` thoát mã 0 — **PASS** (đã chạy).
2. `mvn -q -pl common test` thoát mã 0 — **PASS** (đã chạy).
3. Đủ file, đúng package — **PASS** (đã liệt kê).
4. Không có `EventEnvelope`/`AuthenticationResult`/`PresenceStatus`/`AccountStatus` — **PASS** (grep không kết quả).
5. Không có import Spring/Swing/AWT — **PASS** (grep không kết quả).

Không có mục nào cần database, Docker hay GUI, nên không có mục "needs human verification".

## 5. Quyết định

- **Không có `CONFLICT` trong `ErrorCode`.** Bản rút gọn chỉ có REGISTER; dispatcher trả `ALREADY_EXISTS` khi trùng username/email, nên `CONFLICT` không có chỗ dùng.
- **`MessageTooLargeException` là checked exception** (`extends Exception`). Lý do: vượt giới hạn dòng là tình huống protocol có thể dự đoán và caller phải xử lý (gửi `MESSAGE_TOO_LARGE` rồi đóng kết nối, như `readMessage` ở reference 9.4). Vì checked nên `JsonLineReader.readLine` khai báo `throws IOException, MessageTooLargeException`.
- **`JsonLineReader` tự đọc từng ký tự**, không dùng `BufferedReader.readLine()`. Giới hạn được kiểm tra theo số ký tự của dòng sau khi bỏ `\r` cuối dòng: dòng đúng `maxChars` ký tự hợp lệ, dòng `maxChars + 1` ném lỗi; ký tự `\r` của CRLF không bị tính vào giới hạn.
- Không có `AccountStatus`, `PresenceStatus`, `UserSummary`, `AuthenticationResult`, `EventEnvelope`, `MessageType`.

## 6. Ghi chú

- `RegisterResult` validate `userId > 0` và username không rỗng ngay trong compact constructor, nên server không thể tạo phản hồi thành công với ID không hợp lệ.
- `ProtocolValidator` giữ nguyên cách phân biệt lỗi: JSON hỏng → `INVALID_JSON`; thiếu `requestId`/`action` → `INVALID_REQUEST`; action lạ → `UNKNOWN_ACTION`; thiếu `data` object → `INVALID_PAYLOAD`; payload sai contract → `VALIDATION_FAILED`. Ngày sinh sai định dạng là `INVALID_PAYLOAD` (khớp reference: `DateTimeParseException` không phải `IllegalArgumentException`).

### Kiểm tra hành vi bằng jshell

Chạy `jshell --class-path "common/target/classes;<dependency>"` với script tạm trong `%TEMP%` (không thêm file vào repo), JDK 25:

| Nhóm | Ca kiểm | Kết quả thật |
|---|---|---|
| `JsonLineReader` | `"12345\n"`, maxChars 5 | `12345` — đọc được |
| `JsonLineReader` | `"123456\n"`, maxChars 5 | ném `MessageTooLargeException` |
| `JsonLineReader` | `"12345\r\n"`, maxChars 5 | `12345` — `\r` không bị tính |
| `JsonLineReader` | `"123456\r\n"`, maxChars 5 | ném `MessageTooLargeException` |
| `JsonLineReader` | luồng rỗng | `null` |
| `JsonLineReader` | `"12345"` không newline, maxChars 5 | `12345` |
| `JsonLineReader` | `"123456"` không newline, maxChars 5 | ném `MessageTooLargeException` |
| `JsonLineReader` | `"\n"`, `"\r\n"` với maxChars 0 | `""` (dòng rỗng hợp lệ) |
| `RegisterRequest` | `toString()` | `password=<redacted>`, không chứa mật khẩu gốc |
| `RegisterRequest` | blank `username`/`password`/`fullName`/`address`, null `email` | đều ném `IllegalArgumentException` đúng tên trường |
| `RegisterRequest` | `dateOfBirth` null | ném `IllegalArgumentException("dateOfBirth is required")` |
| `ProtocolValidator` | JSON hỏng | `INVALID_JSON`, requestId `null` |
| `ProtocolValidator` | thiếu `requestId` | `INVALID_REQUEST`, requestId `null` |
| `ProtocolValidator` | action `LOGIN` | `UNKNOWN_ACTION`, requestId `r1` |
| `ProtocolValidator` | `data` là mảng / thiếu `data` | `INVALID_PAYLOAD`, requestId `r1` |
| `ProtocolValidator` | root là mảng | `INVALID_REQUEST`, requestId `null` |
| `ProtocolValidator` | request hợp lệ | action `REGISTER` |
| `ProtocolValidator.decodePayload` | payload hợp lệ | `alice`, `2000-01-01`, `FEMALE` |
| `ProtocolValidator.decodePayload` | thiếu trường | `VALIDATION_FAILED`, requestId `r3` |
| `ProtocolValidator.decodePayload` | `dateOfBirth` sai định dạng | `INVALID_PAYLOAD`, requestId `r4` (khớp reference) |

Chưa có test tự động trong repo (phase 7 mới viết); các ca biên trên mới được kiểm tạm bằng jshell.

## 7. Trạng thái git

- Không chạy `git add`, `git commit`, `git push`.
- `git status --short` sau phase: `?? common/src/main/java/com/` (người dùng tự commit). Các file phase 1 và docs đã ở các commit trước.
