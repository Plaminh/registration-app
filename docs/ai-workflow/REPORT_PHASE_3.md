# REPORT_PHASE_3 — Server: dữ liệu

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

Tất cả nằm dưới `server/src/main/java/com/chat/server/`:

| File | Nội dung |
|---|---|
| `model/NewUser.java` | Record 8 trường đúng thứ tự; `toString()` che `passwordHash`. |
| `repository/SqlSupport.java` | Lớp `final` package-private, constructor private, chỉ `static String dbValue(Enum<?>)` dùng `Locale.ROOT`; không có `enumValue`. |
| `repository/UserRepository.java` | `@Repository`, constructor nhận `JdbcTemplate` và tạo `NamedParameterJdbcTemplate`; đúng 3 public method `insert`, `existsByUsername`, `existsByEmail`. |
| `config/DatabaseConfig.java` | `@Configuration`, một bean `JdbcTemplate jdbcTemplate(DataSource)`; không có transaction manager. |

Không sửa pom, không thêm dependency, không tạo lớp handler/TCP.

## 3. Lệnh đã chạy và kết quả thật

| # | Lệnh | Kết quả |
|---|---|---|
| 1 | `mvn -q -pl server -am compile` (lần 1) | **Thất bại** — `cannot find symbol: method dbValue(...)` tại `UserRepository` dòng 32–33. Nguyên nhân: gọi `dbValue(...)` chưa có static import (đoạn reference chỉ hiện phần thân, không hiện import). |
| 2 | Thêm `import static com.chat.server.repository.SqlSupport.dbValue;` vào `UserRepository.java` | — |
| 3 | `mvn -q -pl server -am compile` (lần 2) | Thoát mã **0**. Sinh 4 `.class`: `DatabaseConfig`, `NewUser`, `SqlSupport`, `UserRepository`. **Đạt** |
| 4 | Liệt kê file + dòng `package` | Đủ 4 file, đúng package `com.chat.server.config`, `.model`, `.repository`. **Đạt** |
| 5 | `grep -n "public " server/src/main/java/com/chat/server/repository/UserRepository.java` | 5 dòng: `public class UserRepository` (13), constructor (17), `insert` (22), `existsByUsername` (39), `existsByEmail` (47). **Đạt** (xem ghi chú tiêu chí 3). |
| 6 | Tìm `user_public_keys\|login_history` trong `server/src/main/java` | **NO_MATCH** — không có kết quả. **Đạt** |

## 4. Tiêu chí hoàn thành

1. `mvn -q -pl server -am compile` thoát mã 0 — **PASS** (đã chạy lại sau khi sửa static import; lần đầu thất bại như mục 3).
2. Đủ `UserRepository.java`, `SqlSupport.java`, `NewUser.java`, `DatabaseConfig.java` — **PASS** (đã liệt kê).
3. `grep -n "public "` chỉ có constructor, `insert`, `existsByUsername`, `existsByEmail` — **PASS (có ghi chú)**: grep trả thêm dòng `public class UserRepository`. Đây là khai báo lớp, không phải method, và cần `public` để `RegisterHandler` ở package khác dùng được ở phase 4. Ngoài dòng đó, chỉ có đúng constructor + 3 method, không có public method nào khác.
4. Không có `user_public_keys`/`login_history` — **PASS** (grep không kết quả).

Phase này chỉ biên dịch, không cần database/Docker/GUI, nên không có mục "needs human verification".

## 5. Ghi chú SQL so với reference/03

- Không có câu SQL nào viết khác `reference/03` mục 3.1. Câu `INSERT` giữ nguyên danh sách cột, thứ tự, tham số camelCase và `RETURNING user_id`; hai câu `EXISTS` giữ nguyên `lower(...) = lower(:...)`.
- Khác biệt duy nhất ngoài SQL: phải thêm static import `SqlSupport.dbValue` để gọi `dbValue(...)` như đoạn reference. Không đổi tên cột/tham số.
- `existsByEmail` không có tham số `exceptUserId` theo đúng bản rút gọn.

## 6. Quyết định

- `SqlSupport` là lớp package-private, chỉ có `dbValue`; bỏ `enumValue` vì luồng đăng ký chỉ ghi enum xuống DB, không đọc lại.
- `DatabaseConfig` chỉ có bean `JdbcTemplate`, không tạo `DataSourceTransactionManager` (đăng ký chỉ một câu insert).
- Enum được ghi xuống DB qua `dbValue` (chữ thường `male`/`female`/`other`, `user`) để khớp CHECK của schema.
- Không log mật khẩu hay `passwordHash`; `NewUser.toString()` che hash.

## 7. Trạng thái git

- Không chạy `git add`, `git commit`, `git push`.
- `git status -uall --short` sau phase: 4 file mới dưới `server/src/main/java/com/chat/server/` (người dùng tự commit).
