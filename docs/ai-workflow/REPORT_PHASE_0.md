# REPORT_PHASE_0 — Khởi tạo project

**Trạng thái:** PASSED

**Ngày chạy:** 2026-12-02
**Công cụ/model:** Big Pickle (OpenCode)

## 1. Môi trường thực tế

| Thành phần | Kết quả |
|---|---|
| Hệ điều hành | Windows 11 (10.0, amd64) |
| JDK mặc định trên PATH | Eclipse Temurin **26.0.2.1** (`java -version` mặc định) |
| JDK 25 có sẵn | Eclipse Temurin **25.0.5+8 LTS** tại `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot` |
| JDK dùng để build phase này | JDK **25.0.5** (đặt `JAVA_HOME` và `PATH` cho từng lệnh, không sửa biến môi trường hệ thống) |
| Maven | Apache Maven **3.10.2** (yêu cầu 3.9 trở lên) |
| Maven home | `C:\Users\amanh\AppData\Roaming\Code\User\globalStorage\pleiades.java-extension-pack-jdk\maven\latest` |

Ghi chú quan trọng: máy có JDK 25 nhưng **không phải JDK mặc định**; `java`/`mvn` gọi trực tiếp sẽ dùng JDK 26. Vì vậy mọi lệnh Maven của phase này được chạy với:

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
```

Không cài thêm phần mềm, không sửa biến môi trường vĩnh viễn. Các phase sau cần đặt `JAVA_HOME` trỏ JDK 25 (hoặc người dùng tự đổi mặc định) trước khi build.

## 2. File đã tạo

| File | Nội dung |
|---|---|
| `pom.xml` | Pom gốc `com.chat:chat-system:1.0.0-SNAPSHOT`, packaging `pom`, 3 module `common`, `user-client`, `server` đúng thứ tự |
| `common/pom.xml` | Parent `chat-system`, artifactId `common`, Jackson databind + jsr310, JUnit Jupiter (test) |
| `server/pom.xml` | ArtifactId `server`, `<finalName>server</finalName>`, dependency common, spring-boot-starter, spring-boot-starter-jdbc, postgresql (runtime), jbcrypt, junit-jupiter (test); plugin `spring-boot-maven-plugin` goal `repackage`, `mainClass` = `com.chat.server.ChatServerApplication` |
| `user-client/pom.xml` | ArtifactId `user-client`, `<finalName>user</finalName>`, dependency common, flatlaf, junit-jupiter (test); plugin `maven-shade-plugin` phase `package`, `ManifestResourceTransformer` với `mainClass` = `com.chat.user.UserApplication` |
| `.gitignore` | `target/`, `.env`, `server.properties`, `client.properties`, `*.log`, `.idea/`, `*.iml`, `.vscode/`, `.claude/`, `.DS_Store`, `Thumbs.db` |
| `common/src/{main,test}/java/.gitkeep` | Giữ thư mục (2 file) |
| `server/src/{main,test}/java/.gitkeep` | Giữ thư mục (2 file) |
| `user-client/src/{main,test}/java/.gitkeep` | Giữ thư mục (2 file) |

Không tạo file `.java`, không tạo `.env`, không sửa file ngoài `registration-app/`.

## 3. Lệnh đã chạy và kết quả thật

| # | Lệnh | Kết quả |
|---|---|---|
| 1 | `java -version` (với JDK 25 trên PATH) | `openjdk version "25.0.5" 2026-10-20 LTS`, Temurin-25.0.5+8-LTS — **đạt** |
| 2 | `mvn -v` (với JDK 25) | `Apache Maven 3.10.2`; `Java version: 25.0.5, vendor: Eclipse Adoptium` — **đạt** |
| 3 | `mvn -q validate` (thư mục gốc) | Thoát mã **0** — **đạt** |
| 4 | `mvn -q -N validate` (chỉ gốc) | Thoát mã **0** — **đạt** |
| 5 | `tree /F /A` | Thấy đủ `common/pom.xml`, `server/pom.xml`, `user-client/pom.xml`, `.gitignore`, 6 file `.gitkeep` — **đạt** |
| 6 | `Select-String` trên `.gitignore` | Có dòng `target/` và `.env` — **đạt** |

Ghi chú: lần chạy `mvn -q validate` đầu tiên cần mạng để tải BOM `spring-boot-dependencies:3.4.4` (và BOM JUnit). Lệnh đã thoát 0, nên mạng và kho Maven hoạt động.

## 4. Tiêu chí hoàn thành

1. `java -version` in ra phiên bản 25 — **PASS** (25.0.5, khi trỏ PATH vào JDK 25; mặc định PATH là 26 — xem mục 1).
2. `mvn -v` in ra Maven 3.9.x trở lên — **PASS** (3.10.2).
3. `mvn -q validate` ở thư mục gốc thoát mã 0 — **PASS**.
4. `mvn -q -N validate` chỉ gốc thoát mã 0 — **PASS**.
5. Cây thư mục đủ 3 pom module và `.gitignore` — **PASS**.
6. `.gitignore` chứa `target/` và `.env` — **PASS**.

## 5. Quyết định

- Bỏ `byte-buddy.version` khỏi `<properties>` và không khai báo dependency `byte-buddy` (theo yêu cầu phase; không dùng Mockito). Không có `jfreechart` trong bản rút gọn.
- Pom gốc chỉ khai báo plugin trong `<pluginManagement>` (phiên bản + cấu hình), không gắn execution; execution thực tế nằm ở module `server` (repackage) và `user-client` (shade).
- Giữ nguyên phiên bản stack theo `reference/07_pom.md`: Jackson 2.18.3, JUnit 5.12.1, FlatLaf 3.6, Spring Boot 3.4.4, PostgreSQL driver 42.7.5, jBCrypt 0.4, compiler 3.13.0, surefire 3.5.2, shade 3.6.0, spring-boot plugin 3.4.4.
- Không thêm `spring-boot-starter-mail`, `spring-boot-starter-test`, Spotless hay Mockito.
- `<release>` của compiler đặt bằng `${java.version}` = 25.
- Surefire có `argLine` = `-Djava.awt.headless=true`.

## 6. Trạng thái git

- `registration-app/` **đã là git repository** (có thư mục `.git`), nhánh `master`, **chưa có commit nào**.
- Không chạy `git init` trong phase này.
- Không chạy `git add`, `git commit`, `git push`.
- `git status` hiện tại: các file mới của phase và `docs/` đang untracked (người dùng tự commit).

## 7. Chưa xác định / cần người dùng quyết định

- Có nên đặt `JAVA_HOME` vĩnh viễn trỏ JDK 25 trên máy này hay không. Agent không tự sửa biến môi trường hệ thống. Nếu không đổi, người dùng cần đặt `JAVA_HOME` trước mỗi lần build/ chạy các phase sau, nếu không Maven sẽ dùng JDK 26 mặc định.
- Chưa chạy `mvn compile`/`mvn package` vì phase 0 chưa có file `.java`; các plugin đóng gói sẽ được kiểm ở phase sau.
