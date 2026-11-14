package vn.edu.hau.exam.tool;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Công cụ Java khởi tạo dữ liệu mẫu cho hệ thống thi trắc nghiệm (HAU).
 * Xuất dữ liệu ra file SQL (db/sample_data.sql).
 */
public class GenerateSampleData {

    private static final String BCRYPT_HASH = "$2a$10$eACCYoNOHEqgkVE8aBG7NuS9V8KjJ3p2Cq9eQ3gT1vD8g7y4z0YTu";

    private record QuestionItem(String content, String optA, String optB, String optC, String optD, String correctOpt) {}

    public static void main(String[] args) {
        String outputPath = args.length > 0 ? args[0] : "db/sample_data.sql";
        generateSqlFile(outputPath);
    }

    public static void generateSqlFile(String outputPath) {
        List<String> lines = new ArrayList<>();
        lines.add("-- =====================================================================");
        lines.add("-- DỮ LIỆU MẪU KHỞI TẠO (db/sample_data.sql)");
        lines.add("-- 1 Admin, 2 Giảng viên, 20 Sinh viên, 50 Câu hỏi, 1 Ca thi (20 câu)");
        lines.add("-- Mật khẩu mặc định tất cả tài khoản: 123456");
        lines.add("-- =====================================================================\n");

        // 1. Schema version
        lines.add("INSERT INTO `schema_version` (`version`, `description`, `applied_at`, `applied_by`)\n" +
                "VALUES ('1.0.0', 'Khoi tao luoc do CSDL chung cho 4 Server', NOW(), 'SYSTEM')\n" +
                "ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);\n");

        // 2. Users
        lines.add("-- 2. TÀI KHOẢN NGƯỜI DÙNG");
        lines.add("INSERT INTO `users` (`id`, `username`, `password_hash`, `full_name`, `email`, `role`, `class_name`, `status`, `version`) VALUES");
        lines.add(String.format("('u-admin-001', 'admin', '%s', 'Quản trị viên Hệ thống', 'admin@hau.edu.vn', 'ADMIN', NULL, 'ACTIVE', 1),", BCRYPT_HASH));
        lines.add(String.format("('u-gv-001', 'gv_giang', '%s', 'ThS. Nguyễn Trường Giang', 'giang@hau.edu.vn', 'LECTURER', NULL, 'ACTIVE', 1),", BCRYPT_HASH));
        lines.add(String.format("('u-gv-002', 'gv_huy', '%s', 'ThS. Trần Quang Huy', 'huy@hau.edu.vn', 'LECTURER', NULL, 'ACTIVE', 1),", BCRYPT_HASH));

        for (int i = 1; i <= 20; i++) {
            String sid = String.format("u-sv-%03d", i);
            String uname = String.format("sv_%02d", i);
            String cname = (i <= 10) ? "23CN1" : "23CN2";
            String comma = (i < 20) ? "," : "";
            lines.add(String.format("('%s', '%s', '%s', 'Sinh viên %02d', '%s@student.hau.edu.vn', 'STUDENT', '%s', 'ACTIVE', 1)%s",
                    sid, uname, BCRYPT_HASH, i, uname, cname, comma));
        }
        lines.add("ON DUPLICATE KEY UPDATE `full_name` = VALUES(`full_name`);\n");

        // 3. 50 Questions & Options
        List<QuestionItem> questions = getQuestionsData();

        lines.add("-- 3. NGÂN HÀNG 50 CÂU HỎI & PHƯƠNG ÁN");
        lines.add("INSERT INTO `questions` (`id`, `subject`, `chapter`, `difficulty`, `content`, `is_deleted`, `version`, `created_by`) VALUES");
        for (int idx = 1; idx <= questions.size(); idx++) {
            QuestionItem q = questions.get(idx - 1);
            String qid = String.format("q-%03d", idx);
            int chap = (idx % 5) + 1;
            String diff = (idx % 3 == 1) ? "EASY" : ((idx % 3 == 2) ? "MEDIUM" : "HARD");
            String creator = (idx % 2 == 1) ? "u-gv-001" : "u-gv-002";
            String comma = (idx < questions.size()) ? "," : "";
            String escapedContent = q.content().replace("'", "\\'");
            lines.add(String.format("('%s', 'Lập trình mạng', %d, '%s', '%s', FALSE, 1, '%s')%s",
                    qid, chap, diff, escapedContent, creator, comma));
        }
        lines.add("ON DUPLICATE KEY UPDATE `content` = VALUES(`content`);\n");

        // 4. Options
        lines.add("-- 4. CÁC PHƯƠNG ÁN LỰA CHỌN CHO 50 CÂU HỎI");
        lines.add("INSERT INTO `question_options` (`id`, `question_id`, `option_key`, `content`, `is_correct`, `order_num`) VALUES");
        List<String> optRows = new ArrayList<>();
        for (int idx = 1; idx <= questions.size(); idx++) {
            QuestionItem q = questions.get(idx - 1);
            String qid = String.format("q-%03d", idx);
            String[][] opts = {
                    {"A", q.optA()},
                    {"B", q.optB()},
                    {"C", q.optC()},
                    {"D", q.optD()}
            };
            for (int order = 1; order <= opts.length; order++) {
                String key = opts[order - 1][0];
                String optText = opts[order - 1][1];
                String optId = String.format("opt-%03d-%s", idx, key);
                String isCorrect = key.equals(q.correctOpt()) ? "TRUE" : "FALSE";
                String escapedOpt = optText.replace("'", "\\'");
                optRows.add(String.format("('%s', '%s', '%s', '%s', %s, %d)", optId, qid, key, escapedOpt, isCorrect, order));
            }
        }
        lines.add(String.join(",\n", optRows) + "\nON DUPLICATE KEY UPDATE `content` = VALUES(`content`);\n");

        // 5. Exam
        lines.add("-- 5. CA THI MẪU (OPEN - SẴN SÀNG THI)");
        lines.add("INSERT INTO `exams` (`id`, `title`, `subject`, `duration_minutes`, `start_time`, `end_time`, `exam_type`, `total_questions`, `max_score`, `show_score_type`, `status`, `version`, `created_by`)\n" +
                "VALUES ('exam-001', 'Thi kết thúc học phần Lập trình mạng', 'Lập trình mạng', 45, \n" +
                "        DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 3 HOUR), \n" +
                "        'FIXED', 20, 10.00, 'IMMEDIATE', 'OPEN', 1, 'u-gv-001')\n" +
                "ON DUPLICATE KEY UPDATE `title` = VALUES(`title`);\n");

        // 6. Exam questions
        lines.add("-- 6. GÁN 20 CÂU HỎI VÀO ĐỀ THI");
        lines.add("INSERT INTO `exam_questions` (`id`, `exam_id`, `question_id`, `question_order`, `points`) VALUES");
        List<String> eqRows = new ArrayList<>();
        for (int order = 1; order <= 20; order++) {
            String eqId = String.format("eq-001-%02d", order);
            String qid = String.format("q-%03d", order);
            eqRows.add(String.format("('%s', 'exam-001', '%s', %d, 0.50)", eqId, qid, order));
        }
        lines.add(String.join(",\n", eqRows) + "\nON DUPLICATE KEY UPDATE `points` = VALUES(`points`);\n");

        // 7. Exam assignments
        lines.add("-- 7. PHÂN CÔNG 20 SINH VIÊN VÀO CA THI");
        lines.add("INSERT INTO `exam_assignments` (`id`, `exam_id`, `student_id`, `version`) VALUES");
        List<String> eaRows = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String eaId = String.format("ea-001-%03d", i);
            String sid = String.format("u-sv-%03d", i);
            eaRows.add(String.format("('%s', 'exam-001', '%s', 1)", eaId, sid));
        }
        lines.add(String.join(",\n", eaRows) + "\nON DUPLICATE KEY UPDATE `version` = VALUES(`version`);\n");

        // Write to file with UTF-8
        File file = new File(outputPath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            for (String l : lines) {
                writer.println(l);
            }
            System.out.println("Java GenerateSampleData successfully generated: " + outputPath);
        } catch (IOException e) {
            System.err.println("Error writing sample data SQL file: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List<QuestionItem> getQuestionsData() {
        List<QuestionItem> list = new ArrayList<>();
        list.add(new QuestionItem("Giao thức nào cung cấp dịch vụ truyền dữ liệu tin cậy hướng kết nối?", "TCP", "UDP", "IP", "ICMP", "A"));
        list.add(new QuestionItem("Cổng (Port) mặc định cho dịch vụ truyền tải web bảo mật HTTPS là?", "80", "443", "8080", "22", "B"));
        list.add(new QuestionItem("Lớp nào trong java.net dùng để lắng nghe kết nối từ Client phía Server TCP?", "Socket", "ServerSocket", "DatagramSocket", "HttpURLConnection", "B"));
        list.add(new QuestionItem("Phương thức nào của ServerSocket trả về một Socket kết nối với Client?", "connect()", "listen()", "accept()", "bind()", "C"));
        list.add(new QuestionItem("Mô hình kiến trúc nào cho phép gửi thông điệp không cần duy trì kết nối liên tục?", "TCP Socket", "UDP Datagram", "HTTP 1.0", "FTP", "B"));
        list.add(new QuestionItem("Trong kiến trúc đa luồng xử lý socket, giải pháp nào kiểm soát số lượng luồng tối đa?", "Thread.sleep()", "ThreadPoolExecutor", "Object.wait()", "ForkJoinPool", "B"));
        list.add(new QuestionItem("Thuật toán cân bằng tải nào phân phối yêu cầu tới server có ít kết nối nhất?", "Round Robin", "Least Connections", "IP Hash", "Random", "B"));
        list.add(new QuestionItem("Mục đích của việc gửi bản tin PING/PONG (Heartbeat) định kỳ giữa LB và Server là gì?", "Đo nhiệt độ CPU", "Phát hiện sớm Server gặp sự cố (Down)", "Nén dữ liệu", "Đồng bộ đồng hồ", "B"));
        list.add(new QuestionItem("Thuật toán HMAC-SHA256 sử dụng yếu tố nào để đảm bảo tính toàn vẹn và xác thực?", "Khóa bí mật dùng chung", "Khóa công khai", "Chứng chỉ SSL", "Địa chỉ IP", "A"));
        list.add(new QuestionItem("Tại sao cần xáo trộn câu hỏi và đáp án bằng Random(seed) thay vì Random()?", "Để đề thi dễ hơn", "Để tái lập cùng một thứ tự đề khi khôi phục bài", "Để mã hóa dữ liệu", "Để tiết kiệm bộ nhớ", "B"));
        list.add(new QuestionItem("Kỹ thuật Idempotent trong xử lý mạng có ý nghĩa gì?", "Gửi nhiều lần cùng yêu cầu không đổi kết quả", "Gửi yêu cầu nhanh gấp đôi", "Mã hóa hai lần", "Tự động nén dữ liệu", "A"));
        list.add(new QuestionItem("Trong mô hình ServerSocket, gọi accept() trong luồng chính khi chưa tạo luồng con sẽ dẫn đến?", "Tắc nghẽn kết nối của client tiếp theo", "Sập JVM lập tức", "Client bị từ chối kết nối", "Rò rỉ bộ nhớ RAM", "A"));
        list.add(new QuestionItem("Để đọc dữ liệu văn bản theo từng dòng từ Socket InputStream, ta nên bọc qua lớp nào?", "BufferedReader & InputStreamReader", "DataInputStream", "ObjectInputStream", "ByteArrayInputStream", "A"));
        list.add(new QuestionItem("Ký tự kết thúc nào thường được dùng để phân định các dòng thông điệp JSON thuần?", "\\0 (NULL)", "\\n (Newline)", "\\t (Tab)", "EOF", "B"));
        list.add(new QuestionItem("Bất biến attempts có UNIQUE(student_id, exam_id) nhằm ngăn chặn điều gì?", "Sinh viên thi lại nhiều lần trong cùng ca thi", "Giảng viên xem điểm", "Lỗi tràn bộ nhớ", "Xung đột mạng", "A"));
        list.add(new QuestionItem("Độ trễ mạng RTT (Round Trip Time) được đo bằng công thức nào khi gửi PING/PONG?", "t_nhan + t_gui", "t_nhan - t_gui", "(t_nhan - t_gui) / 2", "t_gui * 2", "B"));
        list.add(new QuestionItem("Độ lệch đồng hồ offset giữa Client và Server được ước lượng theo công thức nào?", "serverTime - (t_gui + t_nhan)/2", "serverTime + t_nhan", "t_nhan - serverTime", "(serverTime + t_gui)/2", "A"));
        list.add(new QuestionItem("Chuỗi băm BCrypt bao gồm những thành phần nào?", "Version, Cost, Salt, Hash", "Chỉ mã Hash", "Public key và Private key", "Salt và MD5", "A"));
        list.add(new QuestionItem("Cơ chế nào giúp hệ thống đa Server đồng bộ các thay đổi CSDL theo thứ tự tăng dần?", "Sequence Number đơn điệu (Seq)", "Random UUID", "Địa chỉ MAC", "Số cổng socket", "A"));
        list.add(new QuestionItem("Bảng sync_applied lưu thông tin gì để đảm bảo tính Idempotent của đồng bộ?", "origin và seq đã áp dụng", "Mật khẩu server", "Nội dung câu hỏi", "Địa chỉ IP client", "A"));
        list.add(new QuestionItem("Khi hai Server cùng cập nhật câu hỏi, quy tắc nào thường giải quyết xung đột?", "Version cao hơn thắng (Optimistic Locking)", "Xóa cả hai", "Báo lỗi sập hệ thống", "Server nào tạo sau thắng", "A"));
        list.add(new QuestionItem("Trong giao thức TCP, cờ FIN và ACK trong quá trình đóng kết nối gọi là?", "Bắt tay 3 bước", "Bắt tay 4 bước (Four-way Handshake)", "Keep-Alive", "RST flag", "B"));
        list.add(new QuestionItem("Kích thước tối đa của một UDP Datagram là bao nhiêu byte?", "1500 bytes", "65535 bytes", "4096 bytes", "Không giới hạn", "B"));
        list.add(new QuestionItem("Giao thức nào cho phép phân giải tên miền thành địa chỉ IP?", "DHCP", "DNS", "ARP", "NAT", "B"));
        list.add(new QuestionItem("Địa chỉ loopback mặc định của máy cục bộ IPv4 là gì?", "192.168.1.1", "10.0.0.1", "127.0.0.1", "255.255.255.255", "C"));
        list.add(new QuestionItem("Cổng dịch vụ MySQL mặc định là bao nhiêu?", "1433", "3306", "5432", "1521", "B"));
        list.add(new QuestionItem("Trong lập trình Socket Java, phương thức setSoTimeout() dùng để làm gì?", "Giới hạn thời gian kết nối của server", "Đặt thời gian timeout tối đa khi đọc từ socket", "Giới hạn tốc độ mạng", "Tự động đóng socket", "B"));
        list.add(new QuestionItem("Khi tải START_EXAM vượt quá 50, Load Balancer xử lý như thế nào?", "Từ chối ngay lập tức", "Xếp hàng FIFO và trả phản hồi QUEUED", "Tạo thêm 50 luồng mới", "Chuyển sang UDP", "B"));
        list.add(new QuestionItem("Trong giao thức HTTP/1.1, cờ Keep-Alive có tác dụng gì?", "Tái sử dụng kết nối TCP cho nhiều yêu cầu", "Nén ảnh tự động", "Tăng bảo mật dữ liệu", "Chuyển đổi giao thức sang WebSocket", "A"));
        list.add(new QuestionItem("Cơ chế kết nối lại với thời gian chờ tăng theo số mũ (Exponential Backoff) nhằm mục đích?", "Tránh làm tê liệt server sau sự cố", "Tăng tốc độ kết nối", "Tiết kiệm băng thông", "Đảm bảo bảo mật", "A"));
        list.add(new QuestionItem("Mã trạng thái HTTP nào biểu thị tài nguyên không tìm thấy?", "400", "403", "404", "500", "C"));
        list.add(new QuestionItem("Mã lỗi 429 biểu thị trạng thái nào của hệ thống?", "Hết hạn token", "Hệ thống đang bận (BUSY / Too Many Requests)", "Không có quyền truy cập", "Dữ liệu xung đột", "B"));
        list.add(new QuestionItem("Trọng số của Server 1 trong Load Balancer được thiết lập là 1 (so với 2 của các server khác) vì lý do gì?", "Server 1 cấu hình yếu hơn", "Server 1 kiêm nhiệm tiến trình Load Balancer", "Server 1 chỉ lưu CSDL", "Server 1 chỉ nhận sinh viên nữ", "B"));
        list.add(new QuestionItem("Để đảm bảo an toàn luồng trong biến đếm số kết nối, lớp Java nào phù hợp nhất?", "Integer", "AtomicInteger", "Long", "volatile int", "B"));
        list.add(new QuestionItem("Bộ đệm HikariCP trong ứng dụng có vai trò gì?", "Quản lý bộ nhớ RAM", "Quản lý hồ bơi kết nối CSDL (Connection Pool)", "Quản lý session người dùng", "Mã hóa dữ liệu CSDL", "B"));
        list.add(new QuestionItem("Mô hình nào giúp tách biệt giữa giao diện đồ họa và xử lý mạng không gây đơ (freeze)?", "Gọi socket trực tiếp trên luồng JavaFX Application", "Chạy tác vụ mạng trên luồng nền (Worker/Task)", "Dùng vòng lặp while(true)", "Dùng Thread.sleep() trên UI", "B"));
        list.add(new QuestionItem("Phương thức nào đưa công việc cập nhật UI trở lại luồng giao diện JavaFX an toàn?", "Platform.runLater()", "Thread.yield()", "SwingUtilities.invokeAndWait()", "Task.cancel()", "A"));
        list.add(new QuestionItem("Trong bảng attempts, trường status có thể nhận các giá trị nào?", "ACTIVE, INACTIVE", "IN_PROGRESS, SUBMITTED, EXPIRED", "PENDING, SUCCESS, FAILED", "NEW, OPEN, CLOSED", "B"));
        list.add(new QuestionItem("Phương án xóa mềm (Soft Delete) trong bảng questions sử dụng cột nào?", "status", "is_deleted", "deleted_at", "active", "B"));
        list.add(new QuestionItem("Để chấm điểm bài thi trắc nghiệm có tính xác định, công thức chuẩn là?", "(số câu đúng / tổng số câu) * thang điểm", "số câu đúng * 1.5", "tổng số câu - số câu sai", "ngẫu nhiên trong khoảng 5-10", "A"));
        list.add(new QuestionItem("Dung sai thời gian nộp bài muộn sau deadline trong đặc tả hệ thống là bao nhiêu giây?", "1 giây", "5 giây", "15 giây", "30 giây", "B"));
        list.add(new QuestionItem("Chu kỳ tự động quét các bài thi quá hạn để tự động nộp và chấm điểm trên Server là?", "1 giây", "5 giây", "10 giây", "60 giây", "C"));
        list.add(new QuestionItem("Thời hạn hiệu lực của Token đăng nhập HMAC là bao nhiêu giờ?", "1 giờ", "2 giờ", "4 giờ", "24 giờ", "C"));
        list.add(new QuestionItem("Khi sinh viên mất mạng lúc làm bài, Client sẽ ứng xử như thế nào?", "Đóng ứng dụng ngay", "Cho làm bài tiếp và lưu cục bộ, tự động kết nối lại", "Hủy toàn bộ kết quả bài thi", "Chấm điểm 0 ngay", "B"));
        list.add(new QuestionItem("Khi Server quản lý bài thi bị DOWN, Load Balancer thực hiện cơ chế gì?", "Failover chuyển Client sang Server UP khác", "Hủy bỏ ca thi", "Khởi động lại toàn bộ mạng", "Chờ người dùng tự đổi cổng", "A"));
        list.add(new QuestionItem("Thông điệp nào được gửi từ LB tới Server mới để khôi phục bài làm của sinh viên?", "START_EXAM", "RESUME_REQUEST", "LOGIN_RETRY", "SYNC_RECOVER", "B"));
        list.add(new QuestionItem("Trong trường hợp Server mới chưa có dữ liệu bài làm, thông tin được tái lập từ đâu?", "Vé bài làm (ExamTicket) có chữ ký HMAC do Client gửi", "Hỏi toàn bộ sinh viên trong phòng", "Dữ liệu mặc định rỗng", "Không khôi phục được", "A"));
        list.add(new QuestionItem("Gói tin đồng bộ giữa các Server được gửi theo lô (Batch) với giới hạn nào?", "Tối đa 10 thao tác hoặc 1 giây", "Tối đa 100 thao tác hoặc 200 mili giây", "Tối đa 500 thao tác", "Gửi từng thao tác rời", "B"));
        list.add(new QuestionItem("Cổng TCP dùng cho Load Balancer đón Client trong hệ thống là cổng nào?", "8080", "9000", "9001", "3306", "B"));
        list.add(new QuestionItem("Các cổng nghiệp vụ của 4 Server lần lượt là các cổng nào?", "8001 - 8004", "9001 - 9004", "9101 - 9104", "7001 - 7004", "B"));
        return list;
    }
}
