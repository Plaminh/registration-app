# registration-app — tính năng đăng ký tài khoản

Ứng dụng Java rút gọn: form Swing gửi một dòng JSON qua TCP (action `REGISTER`) tới server Spring
Boot không web; server kiểm tra, băm mật khẩu bằng BCrypt rồi ghi tài khoản vào PostgreSQL.

## Yêu cầu

- JDK 25 (`java -version` phải báo 25)
- Maven 3.9+
- Docker và Docker Compose

## Chuẩn bị cấu hình

1. Copy `.env.example` thành `.env` ở thư mục gốc.
2. Mở `.env` và đặt giá trị `POSTGRES_PASSWORD` cho môi trường local. Không commit `.env`.
3. (Tuỳ chọn) Copy `config/client.properties.example` thành `client.properties` nếu server không
   chạy ở `localhost:5051`.

## Khởi động cơ sở dữ liệu

```bash
docker compose up -d
```

Docker Compose tự đọc `.env`. Ở lần khởi tạo đầu tiên, service `db-init` tạo bảng `users` từ
`script/schema.sql`.

## Build

```bash
mvn -DskipTests package
```

Kết quả: `server/target/server.jar` và `user-client/target/user.jar`.

## Chạy server

Chạy từ thư mục gốc để server đọc `./.env`:

```bash
java -jar server/target/server.jar
```

Log mong đợi có dòng `TCP chat server listening on port 5051`. Dừng bằng Ctrl+C.

## Chạy client

```bash
java -jar user-client/target/user.jar
```

Cửa sổ `Chat System - Registration` mở ra. Bấm `Create Account` để mở form đăng ký.

## Chạy test

```bash
mvn test
```

Test của `common` và `user-client` luôn chạy. Test của `server` cần PostgreSQL thật: nếu thiếu biến
môi trường `TEST_DB_PASSWORD` hoặc không kết nối được DB, các test đó tự bỏ qua (skipped) chứ không
fail. Để chạy thật, đặt thêm `TEST_DB_URL`, `TEST_DB_USER` và `TEST_DB_PASSWORD`; mặc định URL là
`jdbc:postgresql://localhost:55433/registration_app`, user là `registration_app`.

Không ghi mật khẩu thật vào file, README hay lịch sử shell.

## Giới hạn đã biết

- Bản rút gọn chỉ có đăng ký; không có đăng nhập, đăng xuất hay phiên làm việc.
- Mật khẩu được gửi dạng chữ rõ trong JSON qua TCP; chưa có TLS.
- Client Swing giữ mật khẩu tạm thời dưới dạng `String` trong bộ nhớ cho tới khi GC.
- Server dùng một luồng cho mỗi kết nối.
- Không có xác minh email, OTP, quên mật khẩu hay đổi mật khẩu.
