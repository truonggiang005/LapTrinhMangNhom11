# Quản lý & Thi trắc nghiệm đa Server có cân bằng tải (Nhóm 11 – bản rút gọn)

Hệ thống đa Server truy xuất CSDL cho bài toán thi trắc nghiệm:
**Đăng nhập & phân quyền (Giáo viên / Sinh viên)**, **CRUD câu hỏi**, **Trang làm bài thi có đếm ngược & chấm điểm**, **cân bằng tải**, **4 server + 4 CSDL**.

## 1. Kiến trúc

```
                       ┌──► SERVER_1 (9001) ── exam_lite_db_1
Client ──► LOAD BALANCER├──► SERVER_2 (9002) ── exam_lite_db_2
           (9000)       ├──► SERVER_3 (9003) ── exam_lite_db_3
        Round Robin     └──► SERVER_4 (9004) ── exam_lite_db_4
        + Heartbeat           ▲ lệnh ghi (câu hỏi & bài làm) được nhân bản giữa 4 server
```

- Giao thức: **TCP Socket**, mỗi gói tin là **1 dòng JSON** kết thúc bằng `\n`.
- Xác thực: `LOGIN` trả về token ký `HMAC-SHA256` dùng chung giữa 4 server để không mất phiên khi Load Balancer xoay vòng Round Robin.
- Phân quyền ở Server (`NodeServer`):
  - **Giáo viên (`TEACHER`)**: `LIST`, `ADD`, `UPDATE`, `DELETE`, `ALL_ATTEMPTS` (xem bảng điểm toàn bộ sinh viên).
  - **Sinh viên (`STUDENT`)**: `START_EXAM` (server trộn câu hỏi và ẩn đáp án đúng), `SUBMIT_EXAM` (server chấm điểm, lưu & nhân bản `SAVE_ATTEMPT`), `MY_ATTEMPTS` (xem lịch sử làm bài của riêng mình).
  - Hệ thống: `PING`, `SYNC_ALL` (đồng bộ cả `questions` và `attempts`), `STATUS` (chỉ Load Balancer).

## 2. Tài khoản mẫu (tự tạo sẵn trong 4 CSDL MySQL)

| Vai trò | Tên đăng nhập | Mật khẩu |
|---|---|---|
| Giáo viên | `gv1` | `123456` |
| Sinh viên | `sv1` | `123456` |
| Sinh viên | `sv2` | `123456` |

## 3. Cấu trúc mã nguồn

| File | Việc làm |
|---|---|
| `common/Config`, `NodeInfo`, `NodeStatus` | Đọc `application.properties` và trạng thái cụm |
| `common/Question`, `User`, `Attempt`, `AttemptDetail`, `ExamAnswer` | Các đối tượng câu hỏi, tài khoản, bài làm và chấm điểm |
| `common/Message`, `Json`, `Net`, `TokenUtil` | Gói tin JSON, giao tiếp TCP và ký/kiểm tra token |
| `server/Db`, `QuestionDao`, `UserDao`, `AttemptDao` | Tạo schema/dữ liệu mẫu & thao tác SQL thuần (JDBC) |
| `server/NodeServer` | Xác thực, phân quyền, CRUD, phát đề/chấm điểm, nhân bản & bắt kịp dữ liệu |
| `lb/LoadBalancer` | Round Robin, heartbeat, failover, lệnh `STATUS` |
| `client/SwingClient`, `LoginPanel`, `TeacherPanel`, `StudentPanel`, `AttemptViewHelper` | Giao diện đăng nhập, trang Giáo viên và trang làm bài thi Sinh viên |
| `client/ConsoleClient` | Client dòng lệnh (hỗ trợ đăng nhập & cả 2 vai trò) |

## 4. Yêu cầu và cách chạy (Windows)

Cần: **JDK 17+**, **Maven 3.x** (hoặc dùng Maven đi kèm IntelliJ IDEA), **MySQL 8** chạy ở `127.0.0.1:3306`.
Nếu user `root` có mật khẩu hoặc MySQL ở cổng khác, sửa `db.password` / `db.port` trong
`src/main/resources/application.properties` **trước khi build**.

```bat
scripts\build.bat          :: biên dịch, tải thư viện vào target\lib
scripts\run_all.bat        :: mở 4 cửa sổ server + 1 cửa sổ Load Balancer
scripts\run_client.bat     :: mở giao diện (hoặc scripts\run_console.bat)
```

Không cần chạy script SQL: server tự tạo `exam_lite_db_1..4`, các bảng `questions`, `users`, `attempts` và dữ liệu mẫu khi khởi động
(file `database/schema.sql` chỉ để tham khảo).
