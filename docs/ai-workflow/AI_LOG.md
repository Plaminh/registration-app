# AI_LOG — registration-app: tính năng đăng ký tài khoản

Ghi lại việc AI hỗ trợ theo từng phase (0 đến 7, xem `CONTEXT.md` mục 13). Mỗi phase thêm một dòng sau khi xong. Cột "Tôi review/sửa gì" do người phát triển điền sau khi đọc code. Mọi code do AI sinh ra phải được người phát triển xem lại và chịu trách nhiệm.

| Phase | Công cụ/model | Việc AI làm | Tôi review/sửa gì |
|---|---|---|---|
| 0 | Big Pickle (OpenCode) | Tạo pom gốc và 3 pom module, `.gitignore`, thư mục `src` với `.gitkeep`; kiểm tra JDK 25/Maven và chạy `mvn validate` | Tự chạy lại git status và mvn -q validate (JDK 25), kết quả khớp report. Đọc pom.xml gốc, server/pom.xml và .gitignore, thấy đúng danh sách module, có junit-jupiter cho server, .gitignore có .env/.claude. Phát hiện JDK mặc định trong terminal OpenCode là 26, đặt JAVA_HOME về JDK 25 trước các phase sau. |
| 1 | Big Pickle (OpenCode) | Tạo `script/schema/01_accounts.sql`, `script/schema.sql`, `compose.yaml`, `.env.example`, `server/src/main/resources/application.properties`, `config/server.properties.example`; chạy đủ 5 tiêu chí Docker với `--env-file .env.example` (config, up, logs, `\d users`, pg_indexes, INSERT lỗi CHECK) rồi `down -v` | Tự chạy lại git status, docker volume ls, Test-Path .env và grep mật khẩu, kết quả khớp report (không còn volume `registration-app-*`, không có `.env`; 6 file đã ở commit `a4fdc86`). Đọc `compose.yaml`, so `01_accounts.sql` với reference (0 khác biệt), kiểm `.env.example` và `application.properties` thấy đúng cổng/tên DB và giữ đủ 3 dòng cấu hình. Không sửa gì, code đúng đặc tả. |
