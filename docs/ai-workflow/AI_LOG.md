# AI_LOG — registration-app: tính năng đăng ký tài khoản

Ghi lại việc AI hỗ trợ theo từng phase (0 đến 7, xem `CONTEXT.md` mục 13). Mỗi phase thêm một dòng sau khi xong. Cột "Tôi review/sửa gì" do người phát triển điền sau khi đọc code. Mọi code do AI sinh ra phải được người phát triển xem lại và chịu trách nhiệm.

| Phase | Công cụ/model | Việc AI làm | Tôi review/sửa gì |
|---|---|---|---|
| 0 | Big Pickle (OpenCode) | Tạo pom gốc và 3 pom module, `.gitignore`, thư mục `src` với `.gitkeep`; kiểm tra JDK 25/Maven và chạy `mvn validate` | Tự chạy lại git status và mvn -q validate (JDK 25), kết quả khớp report. Đọc pom.xml gốc, server/pom.xml và .gitignore, thấy đúng danh sách module, có junit-jupiter cho server, .gitignore có .env/.claude. Phát hiện JDK mặc định trong terminal OpenCode là 26, đặt JAVA_HOME về JDK 25 trước các phase sau. |
