package vn.edu.hau.exam.lite.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Nạp thêm 100 câu hỏi mẫu (Lập trình mạng, Java, CSDL, Hệ điều hành) bằng INSERT IGNORE. */
public final class SampleQuestions {
    private SampleQuestions() { }

    private static final String[][] QUESTIONS = {
            {"Mô hình OSI gồm bao nhiêu tầng?", "5 tầng", "6 tầng", "7 tầng", "8 tầng", "C"},
            {"Tầng nào trong mô hình OSI chịu trách nhiệm định tuyến gói tin?", "Tầng Vật lý", "Tầng Liên kết dữ liệu", "Tầng Mạng", "Tầng Giao vận", "C"},
            {"Giao thức nào hoạt động ở tầng Giao vận (Transport)?", "IP", "TCP", "ARP", "HTTP", "B"},
            {"Cổng mặc định của giao thức HTTPS là bao nhiêu?", "80", "21", "443", "8080", "C"},
            {"Cổng mặc định của giao thức SSH là bao nhiêu?", "22", "23", "25", "110", "A"},
            {"Cổng mặc định của MySQL Server là bao nhiêu?", "1433", "3306", "5432", "1521", "B"},
            {"Địa chỉ IPv4 có độ dài bao nhiêu bit?", "16 bit", "32 bit", "64 bit", "128 bit", "B"},
            {"Địa chỉ IPv6 có độ dài bao nhiêu bit?", "32 bit", "64 bit", "128 bit", "256 bit", "C"},
            {"Địa chỉ loopback chuẩn của IPv4 là gì?", "192.168.1.1", "10.0.0.1", "127.0.0.1", "255.255.255.0", "C"},
            {"Giao thức DNS dùng để làm gì?", "Cấp phát IP động", "Phân giải tên miền sang địa chỉ IP", "Truyền tệp tin", "Gửi email", "B"},
            {"Giao thức DHCP dùng để làm gì?", "Cấp phát địa chỉ IP tự động", "Mã hóa dữ liệu", "Định tuyến liên mạng", "Kiểm tra kết nối", "A"},
            {"Lệnh ping sử dụng giao thức nào?", "TCP", "UDP", "ICMP", "ARP", "C"},
            {"Quá trình bắt tay 3 bước (3-way handshake) của TCP gồm các gói nào?", "SYN - ACK - FIN", "SYN - SYN/ACK - ACK", "ACK - SYN - RST", "FIN - ACK - SYN", "B"},
            {"Ưu điểm chính của UDP so với TCP là gì?", "Đảm bảo không mất gói", "Tốc độ nhanh, độ trễ thấp", "Có kiểm soát tắc nghẽn", "Tự động truyền lại gói lỗi", "B"},
            {"Trong Java, lớp nào đại diện cho địa chỉ IP?", "Socket", "ServerSocket", "InetAddress", "URLConnection", "C"},
            {"Trong Java, phương thức nào của ServerSocket dùng để chờ và chấp nhận kết nối?", "connect()", "listen()", "accept()", "bind()", "C"},
            {"Trong Java, lớp nào dùng để đọc dữ liệu văn bản theo dòng từ InputStream?", "FileReader", "BufferedReader", "PrintStream", "DataOutputStream", "B"},
            {"Trong Java, phương thức flush() trên OutputStream dùng để làm gì?", "Đóng luồng", "Đẩy ngay dữ liệu trong bộ đệm ra ngoài", "Xóa dữ liệu cũ", "Tạo luồng mới", "B"},
            {"Khi dùng Socket TCP, ngoại lệ nào xảy ra nếu cổng đích không có tiến trình lắng nghe?", "NullPointerException", "ConnectException", "SQLException", "ClassNotFoundException", "B"},
            {"Phương thức setSoTimeout(int ms) trên Socket dùng để làm gì?", "Giới hạn thời gian chờ đọc dữ liệu", "Giới hạn số kết nối", "Tăng băng thông", "Đóng socket ngay lập tức", "A"},
            {"Trong lập trình đa luồng Java, interface nào biểu diễn tác vụ không trả về giá trị?", "Callable", "Runnable", "Future", "Executor", "B"},
            {"Lớp nào trong java.util.concurrent giúp tạo nhóm luồng (Thread Pool)?", "ThreadGroup", "Executors", "Timer", "Semaphore", "B"},
            {"Từ khóa synchronized trong Java dùng để làm gì?", "Tăng tốc CPU", "Đồng bộ hóa truy cập tài nguyên dùng chung", "Kế thừa lớp", "Biên dịch nhanh hơn", "B"},
            {"Trong Java, AtomicInteger đảm bảo điều gì?", "Tăng/giảm giá trị an toàn luồng không cần synchronized", "Lưu số thực chính xác", "Tự động ghi ra file", "Nén dữ liệu số nguyên", "A"},
            {"Cấu trúc JSON biểu diễn đối tượng bằng cặp ký tự nào?", "()", "[]", "{}", "<>", "C"},
            {"Cấu trúc JSON biểu diễn mảng (danh sách) bằng cặp ký tự nào?", "()", "[]", "{}", "<>", "B"},
            {"Thư viện Jackson trong Java dùng ObjectMapper để làm gì?", "Kết nối MySQL", "Chuyển đổi qua lại giữa Object Java và JSON", "Vẽ giao diện Swing", "Mã hóa mật khẩu", "B"},
            {"Annotation @JsonInclude(Include.NON_NULL) của Jackson có tác dụng gì?", "Bỏ qua các trường null khi xuất JSON", "Bắt buộc mọi trường phải null", "Đổi tên trường thành chữ hoa", "Sắp xếp trường theo alphabet", "A"},
            {"Trong SQL, lệnh nào dùng để lấy dữ liệu từ bảng?", "INSERT", "UPDATE", "SELECT", "DELETE", "C"},
            {"Trong SQL, mệnh đề nào dùng để lọc các dòng thỏa điều kiện?", "ORDER BY", "GROUP BY", "WHERE", "HAVING", "C"},
            {"Trong SQL, mệnh đề ORDER BY mặc định sắp xếp theo thứ tự nào?", "Giảm dần (DESC)", "Tăng dần (ASC)", "Ngẫu nhiên", "Theo độ dài chuỗi", "B"},
            {"Trong MySQL, câu lệnh ON DUPLICATE KEY UPDATE dùng để làm gì?", "Xóa bảng nếu trùng", "Cập nhật bản ghi nếu khóa chính/duy nhất đã tồn tại", "Tạo thêm chỉ mục", "Đổi tên cột", "B"},
            {"Trong JDBC, phương thức executeQuery() dùng cho loại câu lệnh nào?", "INSERT", "UPDATE", "DELETE", "SELECT", "D"},
            {"Trong JDBC, phương thức executeUpdate() trả về giá trị gì?", "ResultSet", "Số dòng bị ảnh hưởng", "Tên bảng", "Chuỗi JSON", "B"},
            {"Vì sao nên dùng PreparedStatement thay cho Statement khi truyền tham số?", "Ngắn gọn hơn thôi", "Chống lỗi SQL Injection và biên dịch trước câu lệnh", "Không cần đóng kết nối", "Chạy được không cần driver", "B"},
            {"Trong JDBC, giao dịch (Transaction) được bật bằng cách nào?", "setAutoCommit(false)", "setReadOnly(true)", "close()", "rollback()", "A"},
            {"Khi gặp lỗi giữa chừng trong Transaction JDBC, ta gọi phương thức nào?", "commit()", "rollback()", "flush()", "execute()", "B"},
            {"Khóa chính (PRIMARY KEY) trong bảng quan hệ có tính chất gì?", "Cho phép giá trị NULL", "Cho phép trùng lặp", "Duy nhất và không NULL", "Chỉ dùng được kiểu số nguyên", "C"},
            {"UUID là viết tắt của cụm từ nào?", "Universal Unique Identifier", "Unified User ID", "Unique Unit Index", "User Utility Identifier", "A"},
            {"Độ dài chuẩn của chuỗi UUID dạng có dấu gạch ngang là bao nhiêu ký tự?", "16", "32", "36", "64", "C"},
            {"Thuật toán cân bằng tải Round Robin hoạt động theo nguyên tắc nào?", "Luôn chọn server rảnh nhất", "Phân phối lần lượt xoay vòng qua các server đang sống", "Chọn ngẫu nhiên theo giờ", "Gửi tới tất cả server cùng lúc", "B"},
            {"Cơ chế Heartbeat giữa Load Balancer và các Server dùng để làm gì?", "Truyền file lớn", "Kiểm tra định kỳ xem Server còn sống hay đã tắt", "Mã hóa mật khẩu", "Sao lưu toàn bộ ổ cứng", "B"},
            {"Failover trong hệ thống đa Server nghĩa là gì?", "Tắt toàn bộ hệ thống khi 1 máy lỗi", "Tự động chuyển yêu cầu sang Server khỏe mạnh khác khi có nút lỗi", "Xóa dữ liệu cũ", "Tăng gấp đôi thời gian chờ", "B"},
            {"Trong hệ thống phân tán, nhân bản (Replication) giúp ích gì?", "Giảm dung lượng đĩa", "Đồng bộ dữ liệu giữa các nút, tăng độ sẵn sàng", "Loại bỏ nhu cầu mạng", "Chỉ chạy trên 1 máy", "B"},
            {"Trong Java Swing, luồng nào chịu trách nhiệm cập nhật giao diện người dùng?", "Main Thread", "Event Dispatch Thread (EDT)", "Garbage Collector", "Heartbeat Thread", "B"},
            {"Lớp nào trong Java Swing giúp chạy tác vụ mạng nền mà không làm đơ giao diện?", "SwingWorker", "JTable", "CardLayout", "BorderLayout", "A"},
            {"Layout nào trong Swing chia khung chứa thành 5 vùng North, South, East, West, Center?", "FlowLayout", "GridLayout", "BorderLayout", "CardLayout", "C"},
            {"Layout nào trong Swing cho phép chuyển đổi qua lại giữa nhiều màn hình (panel)?", "FlowLayout", "BorderLayout", "CardLayout", "GridLayout", "C"},
            {"Thành phần Swing nào dùng để hiển thị dữ liệu dạng bảng nhiều hàng nhiều cột?", "JList", "JTable", "JComboBox", "JTextArea", "B"},
            {"Để các JRadioButton chỉ chọn được 1 đáp án tại một thời điểm, ta gom chúng vào lớp nào?", "JPanel", "ButtonGroup", "CardLayout", "JScrollPane", "B"},
            {"Giao thức HTTP thuộc tầng nào trong mô hình TCP/IP?", "Tầng Mạng", "Tầng Giao vận", "Tầng Ứng dụng", "Tầng Liên kết", "C"},
            {"Mã trạng thái HTTP 200 có ý nghĩa gì?", "Không tìm thấy trang", "Yêu cầu thành công", "Lỗi máy chủ nội bộ", "Chưa xác thực", "B"},
            {"Mã trạng thái HTTP 404 có ý nghĩa gì?", "Thành công", "Không tìm thấy tài nguyên", "Bị từ chối quyền", "Hết thời gian chờ", "B"},
            {"Mã trạng thái HTTP 500 biểu thị điều gì?", "Lỗi từ phía Client", "Lỗi nội bộ phía Server", "Chuyển hướng URL", "Đang tải dữ liệu", "B"},
            {"Trong mô hình Client-Server, bên nào chủ động mở cổng lắng nghe kết nối?", "Client", "Server", "Cả hai không mở cổng", "Router", "B"},
            {"Cổng (Port) TCP/UDP có giá trị từ bao nhiêu đến bao nhiêu?", "0 đến 1023", "0 đến 65535", "1 đến 10000", "1024 đến 9999", "B"},
            {"Dải cổng Well-known Ports nằm trong khoảng nào?", "0 – 1023", "1024 – 49151", "49152 – 65535", "8000 – 9000", "A"},
            {"Địa chỉ MAC có độ dài bao nhiêu bit?", "32 bit", "48 bit", "64 bit", "128 bit", "B"},
            {"Thiết bị mạng nào hoạt động chủ yếu ở tầng Mạng (Layer 3) dựa trên địa chỉ IP?", "Hub", "Repeater", "Router", "Bridge", "C"},
            {"Thiết bị Switch thông thường hoạt động ở tầng nào của mô hình OSI?", "Tầng 1", "Tầng 2", "Tầng 4", "Tầng 7", "B"},
            {"Trong Java, từ khóa try-with-resources dùng để làm gì?", "Tăng tốc vòng lặp", "Tự động đóng tài nguyên (Socket, Connection...) sau khi dùng xong", "Tạo đa luồng", "Bỏ qua mọi lỗi", "B"},
            {"Interface nào một lớp phải triển khai để dùng được trong try-with-resources?", "Serializable", "Cloneable", "AutoCloseable", "Comparable", "C"},
            {"Lớp nào trong Java dùng để đọc dữ liệu cấu hình dạng key=value từ file .properties?", "Properties", "HashMap", "Scanner", "FileWriter", "A"},
            {"Bảng mã UTF-8 dùng để làm gì?", "Nén ảnh", "Mã hóa ký tự Unicode hỗ trợ đầy đủ tiếng Việt", "Tạo khóa công khai", "Định tuyến gói tin", "B"},
            {"HMAC-SHA256 thường được sử dụng cho mục đích nào?", "Nén dữ liệu JSON", "Xác thực tính toàn vẹn và nguồn gốc thông điệp bằng khóa bí mật", "Sắp xếp danh sách", "Tạo giao diện đồ họa", "B"},
            {"Phân quyền RBAC (Role-Based Access Control) kiểm soát quyền dựa trên yếu tố nào?", "Địa chỉ MAC của máy", "Vai trò (Role) của người dùng", "Kích thước màn hình", "Tốc độ mạng", "B"},
            {"Trong hệ thống thi trực tuyến, vì sao không gửi trường đáp án đúng về Client khi sinh viên đang làm bài?", "Để giảm dung lượng RAM", "Tránh sinh viên xem gói tin để gian lận", "Vì JSON không hỗ trợ kiểu ký tự", "Để tăng tốc độ gõ phím", "B"},
            {"Khi dùng Load Balancer kiểu Round Robin, vì sao cần Token tự xác thực (như HMAC) thay vì chỉ lưu session trên RAM 1 Server?", "Vì Java không có HashMap", "Vì các request tiếp theo có thể đi sang Server khác không có session đó", "Để tiết kiệm điện", "Để không cần dùng MySQL", "B"},
            {"Trong MySQL, kiểu dữ liệu VARCHAR(36) thường phù hợp để lưu giá trị nào?", "Văn bản dài nhiều trang", "Mã định danh UUID", "Ảnh nhị phân", "Số thực dấu phẩy động", "B"},
            {"Trong MySQL, bộ ký tự utf8mb4 có ưu điểm gì so với utf8 cũ?", "Lưu được đầy đủ Unicode 4 byte (tiếng Việt, emoji...)", "Không cần khóa chính", "Chạy không cần RAM", "Tự động sao lưu sang cloud", "A"},
            {"Trong Java, Collections.shuffle(list) thực hiện thao tác gì?", "Sắp xếp tăng dần", "Đảo ngẫu nhiên thứ tự các phần tử trong danh sách", "Xóa phần tử trùng", "Đảo ngược danh sách", "B"},
            {"Cấu trúc dữ liệu nào trong Java lưu trữ cặp khóa - giá trị (Key - Value)?", "ArrayList", "HashSet", "HashMap", "LinkedList", "C"},
            {"Để loại bỏ các phần tử trùng lặp và giữ nguyên thứ tự chèn, ta có thể dùng lớp nào?", "LinkedHashMap", "TreeSet", "PriorityQueue", "Stack", "A"},
            {"Trong Java, phương thức String.isBlank() trả về true khi nào?", "Chuỗi chỉ có khoảng trắng hoặc rỗng", "Chuỗi có độ dài > 10", "Chuỗi chứa số", "Chuỗi null", "A"},
            {"Biểu thức chính quy (Regex) \"[ABCD]\" khớp với chuỗi nào?", "Mọi chuỗi bắt đầu bằng A", "Đúng 1 ký tự là A, B, C hoặc D", "Chuỗi có độ dài 4", "Mọi chữ cái thường", "B"},
            {"Trong hệ điều hành, Tiến trình (Process) khác Luồng (Thread) ở điểm nào?", "Thread nặng hơn Process", "Các Thread trong cùng Process dùng chung không gian bộ nhớ", "Process không thể chạy song song", "Thread không có ngăn xếp riêng", "B"},
            {"Deadlock (Bế tắc) xảy ra khi nào?", "CPU đạt 100%", "Hai hay nhiều luồng chờ đợi tài nguyên của nhau vô hạn", "Ổ cứng đầy", "Mất kết nối Internet", "B"},
            {"Trong Maven, tệp cấu hình chính của dự án tên là gì?", "build.gradle", "package.json", "pom.xml", "settings.ini", "C"},
            {"Lệnh Maven nào vừa xóa thư mục target cũ vừa đóng gói lại dự án?", "mvn compile", "mvn clean package", "mvn test", "mvn site", "B"},
            {"Trong Git, lệnh nào dùng để tạo một nhánh mới và chuyển sang nhánh đó?", "git init", "git checkout -b <ten-nhanh>", "git status", "git pull", "B"},
            {"Trong Git, lệnh git add . có tác dụng gì?", "Đẩy code lên GitHub", "Đưa toàn bộ thay đổi vào vùng chờ (Staging Area)", "Xóa lịch sử commit", "Tạo nhánh mới", "B"},
            {"Trong Git, tệp .gitignore dùng để làm gì?", "Lưu mật khẩu GitHub", "Khai báo các tệp/thư mục không muốn Git theo dõi (như target/)", "Chạy kiểm thử tự động", "Định dạng code Java", "B"},
            {"Trong thiết kế phần mềm, mẫu DAO (Data Access Object) dùng để làm gì?", "Tạo giao diện đẹp", "Tách biệt logic truy xuất CSDL khỏi phần xử lý nghiệp vụ", "Cân bằng tải mạng", "Nén gói tin", "B"},
            {"Kiến trúc 3 tầng (3-Tier) gồm những tầng nào?", "Presentation - Business Logic - Data Access", "CPU - RAM - Disk", "HTML - CSS - JS", "TCP - IP - MAC", "A"},
            {"Trong Java, giá trị System.currentTimeMillis() trả về đơn vị gì?", "Giây", "Mili giây (ms) tính từ 01/01/1970 UTC", "Nano giây", "Phút", "B"},
            {"Khi chấm điểm thang 10 cho 40 câu hỏi, mỗi câu đúng được bao nhiêu điểm?", "0.2 điểm", "0.25 điểm", "0.5 điểm", "1.0 điểm", "B"},
            {"Trong Java Swing, javax.swing.Timer phù hợp để làm gì trên giao diện?", "Kết nối MySQL", "Đếm ngược thời gian thi và cập nhật JLabel an toàn trên EDT", "Nén file ZIP", "Quét cổng mạng", "B"},
            {"Phương thức JOptionPane.showConfirmDialog(...) trả về giá trị nào khi người dùng chọn Yes?", "JOptionPane.OK_OPTION / YES_OPTION (0)", "JOptionPane.NO_OPTION (1)", "JOptionPane.CANCEL_OPTION (2)", "-1", "A"},
            {"Trong Java, từ khóa final đặt trước một biến có ý nghĩa gì?", "Biến có thể đổi giá trị nhiều lần", "Biến chỉ được gán giá trị một lần (hằng số)", "Biến tự động đồng bộ mạng", "Biến toàn cục", "B"},
            {"Trong Java, từ khóa static đặt trước một phương thức có ý nghĩa gì?", "Phương thức thuộc về lớp, gọi trực tiếp không cần tạo đối tượng", "Phương thức không thể trả về giá trị", "Phương thức chỉ chạy 1 lần", "Phương thức bị ẩn", "A"},
            {"Ngoại lệ SocketTimeoutException xảy ra khi nào?", "Sai tên lớp", "Quá thời gian chờ kết nối hoặc chờ đọc dữ liệu từ Socket", "Thiếu thư viện JDBC", "Tràn bộ nhớ Heap", "B"},
            {"Trong TCP, cơ chế nào giúp đảm bảo dữ liệu không bị tràn bộ đệm bên nhận?", "DNS", "Flow Control (Sliding Window)", "ARP", "NAT", "B"},
            {"NAT (Network Address Translation) dùng để làm gì?", "Chuyển đổi địa chỉ IP nội bộ sang IP công cộng và ngược lại", "Mã hóa mật khẩu", "Tạo bảng trong MySQL", "Biên dịch mã nguồn Java", "A"},
            {"Firewall (Tường lửa) có vai trò chính là gì trong hệ thống mạng?", "Tăng tốc độ CPU", "Kiểm soát và lọc lưu lượng mạng ra/vào theo quy tắc cổng và IP", "Lưu trữ cơ sở dữ liệu", "Thay thế bộ nhớ RAM", "B"},
            {"Trong Java, lớp StringBuilder hiệu quả hơn nối chuỗi bằng dấu '+' trong vòng lặp vì sao?", "Không tạo ra nhiều đối tượng String trung gian trong bộ nhớ", "Hỗ trợ đa luồng tự động", "Tự động lưu vào DB", "Ngắn hơn về cú pháp", "A"},
            {"Trong SQL, câu lệnh DELETE FROM attempts không có mệnh đề WHERE sẽ làm gì?", "Xóa 1 dòng đầu tiên", "Xóa toàn bộ các dòng trong bảng attempts", "Báo lỗi cú pháp", "Xóa cả database", "B"},
            {"Trong SQL, từ khóa COUNT(*) trả về giá trị gì?", "Tổng giá trị cột đầu tiên", "Tổng số dòng thỏa mãn điều kiện truy vấn", "Giá trị lớn nhất", "Số cột của bảng", "B"},
            {"Để kết nối Java tới MySQL 8 bằng JDBC, tên lớp driver hiện đại là gì?", "com.mysql.jdbc.Driver", "com.mysql.cj.jdbc.Driver", "org.postgresql.Driver", "java.sql.Driver", "B"},
            {"Khi đóng gói ứng dụng Java bằng Maven, thư mục mặc định chứa các file .class sau biên dịch là gì?", "src/main", "target/classes", "bin/debug", "dist/out", "B"},
            {"Trong hệ thống đa Server có cân bằng tải, mục đích chính của việc dùng 4 Server kết nối 4 DB là gì?", "Tăng độ phức tạp cho vui", "Phân tải người dùng, chịu lỗi khi có nút sập và đồng bộ dữ liệu", "Giảm số lượng câu hỏi", "Không cần dùng mạng LAN", "B"}
    };

    public static void seed(Connection c) throws SQLException {
        String sql = "INSERT IGNORE INTO questions (id, content, option_a, option_b, option_c, option_d, correct, created_at)"
                + " VALUES (?,?,?,?,?,?,?,?)";
        long baseTime = 1700001000000L;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < QUESTIONS.length; i++) {
                String[] q = QUESTIONS[i];
                String id = String.format("00000000-0000-0000-0000-%012d", 101 + i);
                ps.setString(1, id);
                ps.setString(2, q[0]);
                ps.setString(3, q[1]);
                ps.setString(4, q[2]);
                ps.setString(5, q[3]);
                ps.setString(6, q[4]);
                ps.setString(7, q[5]);
                ps.setLong(8, baseTime + i * 1000L);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
