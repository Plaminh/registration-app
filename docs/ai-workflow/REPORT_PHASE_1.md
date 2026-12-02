# REPORT_PHASE_1 — Cơ sở dữ liệu

**Trạng thái:** PASSED

**Ngày chạy:** 2026-12-02
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| Hệ điều hành | Windows 11 (amd64) |
| JDK (`java -version`) | Eclipse Temurin **25.0.5** (`openjdk version "25.0.5" 2026-10-20 LTS`) — đúng JDK 25 |
| Maven | Apache Maven **3.10.2**, chạy trên Java 25.0.5 (Eclipse Adoptium) |
| Docker | Docker version **29.3.1**, daemon đang chạy (`docker info` trả ServerVersion 29.3.1) |

Phase này không chạy lệnh Maven/Java nào (chỉ tạo file cấu hình và SQL), nhưng `java -version` đã được kiểm tra và báo 25.

## 2. File đã tạo

| File | Nội dung |
|---|---|
| `script/schema/01_accounts.sql` | Bảng `users` (15 cột) và 5 index, sao đúng nội dung `reference/01_db_users.md`. Không có `user_public_keys`, `login_history`. |
| `script/schema.sql` | Điểm vào: `\set ON_ERROR_STOP on`, `BEGIN;`, `SET client_encoding`, `SET TIME ZONE 'UTC'`, `\ir schema/01_accounts.sql`, `COMMIT;`, `\echo`. Chỉ một `\ir`. |
| `compose.yaml` | Service `postgres` (`postgres:16-alpine`, `container_name: registration-app-db`, bind `127.0.0.1:${POSTGRES_PORT:-55433}`, healthcheck) và `db-init` (chỉ chạy `schema.sql` khi `public` chưa có bảng, không seed). Volume `registration-app-data` (tên volume cũng là `registration-app-data`). |
| `.env.example` | `POSTGRES_USER=registration_app`, `POSTGRES_DB=registration_app`, `POSTGRES_PORT=55433`, `POSTGRES_HOST=localhost`, `CHAT_SERVER_PORT=5051`, `POSTGRES_PASSWORD=REPLACE_WITH_LOCAL_PASSWORD`. Không có khối SMTP. |
| `server/src/main/resources/application.properties` | Theo mục 8.2, mặc định đổi sang `55433` / `registration_app` / `registration_app` / `5051`; giữ `spring.main.web-application-type=none`, `spring.config.import`, `spring.datasource.hikari.initialization-fail-timeout=-1`. |
| `config/server.properties.example` | Phần DB và cổng với giá trị đề xuất; mật khẩu là chỗ giữ chỗ `change-me`; không có SMTP/writing assistance. |

Không tạo `.env` (đã kiểm tra `Test-Path .env` trả `False`). Không sửa pom, không thêm dependency, không tạo file ngoài danh sách.

## 3. Giá trị cổng/tên DB đã dùng

| Khoá | Giá trị |
|---|---|
| `POSTGRES_USER` | `registration_app` |
| `POSTGRES_DB` | `registration_app` |
| `POSTGRES_HOST` | `localhost` |
| `POSTGRES_PORT` (host) | `55433` → container `5432` |
| `CHAT_SERVER_PORT` | `5051` |
| `container_name` | `registration-app-db` |
| Volume | `registration-app-data` |

Các lệnh kiểm tra đều dùng `--env-file .env.example` với mật khẩu giả `REPLACE_WITH_LOCAL_PASSWORD`.

## 4. Lệnh đã chạy và kết quả thật

| # | Lệnh | Kết quả |
|---|---|---|
| 1 | `docker compose --env-file .env.example config` | Thoát mã **0**. Cấu hình render đúng: container `registration-app-db`, cổng `127.0.0.1:55433`, volume `registration-app-data`, `db-init` không có seed. **Đạt** |
| 2 | `docker compose --env-file .env.example up -d` | Thoát mã **0**. `registration-app-db` lên `Healthy`, `db-init` chạy và kết thúc. **Đạt** |
| 3 | `docker compose --env-file .env.example logs db-init` | Có dòng `Initializing schema...`, `CREATE TABLE`, 5 `CREATE INDEX`, `Registration app schema created successfully.` và dòng cuối `Database initialization step completed.` **Đạt** |
| 4 | `docker compose --env-file .env.example exec postgres psql -U registration_app -d registration_app -c "\d users"` | Liệt kê đúng **15 cột** từ `user_id` đến `updated_at`; hiện 6 index và 11 CHECK. **Đạt** |
| 5 | `docker compose --env-file .env.example exec postgres psql ... -c "SELECT indexname FROM pg_indexes WHERE tablename='users' ORDER BY 1;"` | Trả về **6 dòng**: `idx_users_account_status`, `idx_users_created_at`, `idx_users_full_name_ci`, `uq_users_email_ci`, `uq_users_username_ci`, `users_pkey`. **Đạt** |
| 6 | `docker compose --env-file .env.example exec postgres psql ... -c "INSERT INTO users (...) VALUES ('ab','x','bad','A',' ','2000-01-01');"` | Thoát mã **1**, báo lỗi CHECK (xem mục 5). **Đạt** (lệnh phải lỗi) |
| 7 | `docker compose --env-file .env.example down -v` | Thoát mã **0**; container, network `registration-app_default` và volume `registration-app-data` đều bị xoá. `docker volume ls` không còn volume `registration-app-*`. **Đạt** |

## 5. Thông báo lỗi CHECK (nguyên văn)

```
ERROR:  new row for relation "users" violates check constraint "chk_users_address"
DETAIL:  Failing row contains (1, ab, x, bad, A,  , 2000-01-01, null, user, active, null, null, 2026-12-02 04:09:54.570696+00, 2026-12-02 04:09:54.570696+00, 2026-12-02 04:09:54.570696+00).
```

PostgreSQL dừng ở CHECK đầu tiên bị vi phạm (`chk_users_address`). Câu INSERT còn vi phạm cả `chk_users_username`, `chk_users_password_hash`, `chk_users_email`, `chk_users_full_name`, nhưng chỉ thông báo lỗi đầu tiên được trả về.

## 6. Tiêu chí hoàn thành

1. `docker compose --env-file .env.example config` thoát mã 0 — **PASS** (đã chạy).
2. `up -d` và `logs db-init` có dòng `Database initialization step completed.` — **PASS** (đã chạy, Docker có sẵn).
3. `\d users` liệt kê đúng 15 cột — **PASS** (đã chạy).
4. Truy vấn `pg_indexes` trả về 6 dòng gồm `users_pkey` và 5 index — **PASS** (đã chạy).
5. INSERT vi phạm CHECK báo lỗi — **PASS** (đã chạy, thông báo ở mục 5).
6. Không áp dụng: máy có Docker nên không cần ghi BLOCKED.

Tất cả tiêu chí đều được chạy thật trên máy, không có mục nào cần "needs human verification" ở phase này.

## 7. Quyết định và ghi chú

- `script/schema/01_accounts.sql` giữ nguyên cả dòng comment `-- Phase 02: users` và toàn bộ tên cột/CHECK/index như reference.
- `compose.yaml` không có `seed.sql`; `db-init` chỉ chạy `schema.sql` khi `table_count = 0`, và vẫn in dòng `Database initialization step completed.` ở cả hai nhánh.
- Sau khi kiểm tra đã chạy `down -v`, nên volume khởi tạo bằng mật khẩu giả `REPLACE_WITH_LOCAL_PASSWORD` không còn. Lần chạy thật với `.env` sẽ tạo volume mới và PostgreSQL nhận mật khẩu thật ở lần khởi tạo đầu.
- Không có mật khẩu thật trong bất kỳ file nào; chỉ có `REPLACE_WITH_LOCAL_PASSWORD` và `change-me`.
- `.gitignore` có `.env` nhưng không khớp `.env.example`, nên `.env.example` sẽ được commit như mong muốn.

## 8. Trạng thái git

- Không chạy `git add`, `git commit`, `git push`.
- `git status --short` sau phase: untracked `.env.example`, `compose.yaml`, `config/`, `script/`, `server/src/main/resources/` (người dùng tự commit).

## 9. Chưa xác định

- Chưa kiểm chứng hành vi `db-init` khi `public` đã có bảng (nhánh skip). Phase này chỉ chạy trên volume mới. Có thể kiểm ở phase sau nếu cần.
- Chưa chạy server đọc `application.properties`/`server.properties.example` vì phase 1 chưa có mã Java (phase 3–4).
