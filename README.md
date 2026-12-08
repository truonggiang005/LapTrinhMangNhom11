# Hệ Thống Thi Trắc Nghiệm Trực Tuyến Đa Máy Chủ (Nhóm 11)

Dự án **Đề 13 – Xây dựng hệ thống theo mô hình đa Server cho phép truy xuất cơ sở dữ liệu lớn**, xây dựng bằng **Java 17 (Maven multi-module)** với giao thức **TCP Socket + JSON theo dòng**, **4 Server nghiệp vụ + 4 CSDL MySQL độc lập**, bộ điều phối tải tích hợp (**Load Balancer**) và ứng dụng desktop **Swing + FlatLaf** tổ chức theo kiến trúc **MVVM**.

---

## 1. Công nghệ sử dụng

- **Ngôn ngữ & Build**: Java 17, Maven multi-module (`mvnw.cmd`)
- **Mạng & Giao thức**: Java TCP Socket (`ServerSocket` / `Socket`), Jackson `2.17.1` (JSON từng dòng kết thúc bằng `\n`), xác thực HMAC-SHA256
- **Cơ sở dữ liệu**: MySQL 8.0, HikariCP `5.1.0`, jBCrypt `0.4`
- **Giao diện Desktop (Client)**: Java Swing + FlatLaf `3.4.1`, kiến trúc **MVVM** (`PropertyChangeSupport`, tách biệt `View -> ViewModel -> Service/Repository -> Model`)
- **Kiểm thử & Logging**: JUnit 5 (`junit-jupiter 5.10.2`), SLF4J + Logback

---

## 2. Cấu trúc thư mục

```text
LapTrinhMangNhom11/
├── pom.xml                             # POM gốc quản lý 5 module và dependencies
├── mvnw.cmd                            # Maven wrapper cho Windows
├── docker-compose.yml                  # Khởi tạo 4 container MySQL 8.0 (exam_db_1..4)
├── database/
│   ├── subjects.json                   # Danh mục môn thi cục bộ của Client
│   ├── mysql/                          # Script SQL đang sử dụng cho 4 CSDL
│   │   ├── init_4_databases.sql        # Tạo exam_db_1 .. exam_db_4
│   │   ├── schema.sql                  # Lược đồ bảng đầy đủ
│   │   └── sample_data.sql             # Dữ liệu mẫu (admin, giảng viên, 20 SV, 50 câu, 1 ca thi)
│   └── legacy/                         # Script SQL đơn-CSDL cũ (exam_system_db, tham khảo)
├── scripts/
│   ├── setup_databases.ps1             # Script PowerShell tạo và nạp dữ liệu 4 CSDL cục bộ
│   ├── run_server_1.bat                # Khởi động Server 1 (9001) + Load Balancer (9000)
│   ├── run_server_2.bat                # Khởi động Server 2 (9002)
│   ├── run_server_3.bat                # Khởi động Server 3 (9003)
│   ├── run_server_4.bat                # Khởi động Server 4 (9004)
│   ├── run_all_servers.bat             # Khởi động đồng thời cả 4 Server (9001..9004) + LB (9000)
│   └── run_client.bat                  # Mở ứng dụng Desktop Client (Swing UI)
└── modules/
    ├── shared/
    │   └── common/                     # DTO, enum, model, Config, HmacUtil, JsonUtil, application.properties
    ├── client/
    │   ├── client-lib/                 # ExamService, ExamClient, SocketConnection, FileSubjectRepository
    │   └── client-ui/                  # AppMain, common (AppNavigator/UITheme/BaseViewModel), view, viewmodel, unit tests
    ├── server/                         # ServerMain, network, handler, service, persistence, loadbalancer, sync
    └── tools/                          # GenerateSampleData, UpdateDatabase, CommandLineClient
```

---

## 3. Kiến trúc chính

### Mô hình đa Server (4 Node + 4 Database)
- **Load Balancer** (nhúng cùng Server 1 tại cổng `9000`): kiểm tra sức khỏe định kỳ bằng Heartbeat (`PING`/`PONG`), hỗ trợ thuật toán **Round Robin** (`ROUND_ROBIN`) và **Ít kết nối nhất theo trọng số** (`WEIGHTED_LEAST_CONNECTIONS`), sticky session và tự động failover sang server còn sống.
- **4 Business Server**: chạy trên các cổng `9001`–`9004`, kết nối tới `exam_db_1`–`exam_db_4`.
- **Đồng bộ dữ liệu (`sync`)**: ghi nhận biến động qua bảng `sync_log` / `sync_applied`, đẩy bản ghi giữa các peer qua cổng `9101`–`9104` và bắt kịp (catch-up) khi một server kết nối lại.

### Kiến trúc Client (MVVM)
```text
View (LoginFrame, StudentMainFrame, ExamTakingFrame, AdminMainFrame, LecturerMainFrame)
  │  (binding qua PropertyChangeSupport + SwingUtilities.invokeLater)
  ▼
ViewModel (LoginViewModel, StudentMainViewModel, ExamTakingViewModel, AdminMainViewModel, LecturerMainViewModel)
  │
  ▼
Service / Repository (ExamService / ExamClient, SubjectRepository / FileSubjectRepository)
  │
  ▼
Network & Model (SocketConnection, common DTO/Enum)
```

---

## 4. Chức năng chính

- **Sinh viên**: đăng nhập, lọc/tìm kiếm danh sách ca thi được phân công, làm bài thi trực tuyến với đồng hồ đồng bộ máy chủ, bảng chuyển câu (đánh dấu xem lại), tự động lưu bài làm & khôi phục khi mất mạng, nộp bài xem điểm ngay, gửi yêu cầu xin thi lại.
- **Giảng viên**: quản lý môn thi (lưu tại `database/subjects.json`), CRUD ngân hàng câu hỏi, chọn câu hỏi tạo & phát hành ca thi, kiểm tra sẵn sàng đồng bộ 4 máy chủ, giám sát phòng thi, xem phổ điểm/bảng điểm, xuất Excel CSV (UTF-8 BOM) kèm thanh tiến độ, phê duyệt/từ chối yêu cầu thi lại.
- **Quản trị viên**: giám sát trạng thái 4 máy chủ và đổi thuật toán điều phối tải trực tiếp, quản lý tài khoản (thêm/sửa/đặt lại mật khẩu/khóa-mở khóa/nhập hàng loạt từ CSV), truy vấn nhật ký phân phối, đồng bộ và kiểm toán.

---

## 5. Yêu cầu môi trường

- **JDK 17** trở lên
- **Maven 3.x** (đã cài trên `PATH` hoặc đi kèm IntelliJ IDEA để `mvnw.cmd` tự nhận diện)
- **MySQL 8.0** (chạy cục bộ tại `127.0.0.1:3306` hoặc qua Docker Desktop)

---

## 6. Hướng dẫn cài đặt và chạy

### Bước 1: Build toàn bộ dự án & chạy Unit Test
```powershell
.\mvnw.cmd -q clean package
```
Lệnh trên biên dịch 5 module, chạy toàn bộ 35 unit test tầng ViewModel và đóng gói executable JAR tại:
- `modules/server/target/server-1.0.0.jar`
- `modules/client/client-ui/target/client-ui-1.0.0.jar`

### Bước 2: Khởi tạo 4 cơ sở dữ liệu (`exam_db_1` .. `exam_db_4`)

**Cách A — Dùng MySQL cục bộ (`127.0.0.1:3306`, khớp mặc định trong `application.properties`):**
```powershell
.\scripts\setup_databases.ps1
```
*(Nếu dùng đường dẫn `mysql.exe` khác hoặc có mật khẩu root, truyền thêm `-MySqlPath`, `-User`, `-Password`.)*

**Cách B — Dùng Docker Compose (`mysql_server1..4` tại cổng `33061`..`33064`, password `root`):**
```powershell
docker compose up -d
```
*(Nếu chạy qua Docker, hãy điều chỉnh `db.port` / `db.password` hoặc URL kết nối cho từng server trong `modules/shared/common/src/main/resources/application.properties` trước khi build.)*

### Bước 3: Khởi động Server và Client
1. **Cách 1 — Khởi động cả cụm 4 Server trên 4 cổng (`9001`–`9004` + Load Balancer `9000`):**
   ```bat
   scripts\run_all_servers.bat
   ```
   *(Hoặc chạy riêng từng cửa sổ bằng `scripts\run_server_1.bat` .. `scripts\run_server_4.bat` nếu muốn bật/tắt độc lập từng máy chủ để kiểm tra failover.)*
2. Mở Desktop Client:
   ```bat
   scripts\run_client.bat
   ```
   Kết nối mặc định qua Load Balancer tại `localhost:9000`, hoặc nhập trực tiếp cổng `9001`–`9004` để kết nối thẳng từng server.

---

## 7. Tài khoản mẫu & Cấu hình

### Tài khoản mẫu (mật khẩu mặc định: `123456`)
Theo `database/mysql/sample_data.sql`:
- **Quản trị viên**: `admin`
- **Giảng viên**: `gv_giang`, `gv_huy`
- **Sinh viên**: `sv_01` đến `sv_20`

*(Nếu bạn nạp dữ liệu bằng công cụ `UpdateDatabase`, tài khoản giảng viên sẽ là `gv_01`–`gv_03` và sinh viên `sv_01`–`sv_05`.)*

### Cấu hình cổng mặc định (`modules/shared/common/src/main/resources/application.properties`)
| Thành phần | Host | Cổng nghiệp vụ | Cổng Sync | Database | Trọng số LB |
|---|---|---|---|---|---|
| Load Balancer | `127.0.0.1` | `9000` | — | — | — |
| `SERVER_1` | `127.0.0.1` | `9001` | `9101` | `exam_db_1` | `1` |
| `SERVER_2` | `127.0.0.1` | `9002` | `9102` | `exam_db_2` | `2` |
| `SERVER_3` | `127.0.0.1` | `9003` | `9103` | `exam_db_3` | `2` |
| `SERVER_4` | `127.0.0.1` | `9004` | `9104` | `exam_db_4` | `2` |

---

## 8. Chạy Unit Test riêng cho Client UI
```powershell
.\mvnw.cmd -pl modules/client/client-ui test
```
Bộ test hiện kiểm tra 5 ViewModel (`LoginViewModelTest`, `StudentMainViewModelTest`, `ExamTakingViewModelTest`, `AdminMainViewModelTest`, `LecturerMainViewModelTest`) với `FakeExamService` và `FakeSubjectRepository`.
