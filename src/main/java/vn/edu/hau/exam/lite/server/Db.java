package vn.edu.hau.exam.lite.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.NodeInfo;

/** Kết nối MySQL thuần (JDBC) và khởi tạo bảng + dữ liệu mẫu dùng chung cho 1 server. */
public class Db {
    private static final String OPTS = "?useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC";

    private final String serverUrl;
    private final String dbUrl;
    private final String user = Config.get("db.user");
    private final String password = Config.get("db.password");
    private final String dbName;

    public Db(NodeInfo node) {
        String base = "jdbc:mysql://" + Config.get("db.host") + ":" + Config.get("db.port") + "/";
        this.dbName = node.dbName();
        this.serverUrl = base + OPTS;
        this.dbUrl = base + dbName + OPTS;
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(dbUrl, user, password);
    }

    /** Tạo database + các bảng (questions, users, attempts) và tài khoản mẫu nếu chưa có. */
    public void initSchema() throws SQLException {
        try (Connection c = DriverManager.getConnection(serverUrl, user, password);
             Statement st = c.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + dbName + "` CHARACTER SET utf8mb4");
        }
        try (Connection c = open(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS questions ("
                    + " id VARCHAR(36) PRIMARY KEY,"
                    + " content TEXT NOT NULL,"
                    + " option_a VARCHAR(500) NOT NULL,"
                    + " option_b VARCHAR(500) NOT NULL,"
                    + " option_c VARCHAR(500) NOT NULL,"
                    + " option_d VARCHAR(500) NOT NULL,"
                    + " correct CHAR(1) NOT NULL,"
                    + " created_at BIGINT NOT NULL"
                    + ") CHARACTER SET utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS users ("
                    + " username VARCHAR(50) PRIMARY KEY,"
                    + " password VARCHAR(255) NOT NULL,"
                    + " full_name VARCHAR(100) NOT NULL,"
                    + " role VARCHAR(20) NOT NULL"
                    + ") CHARACTER SET utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS attempts ("
                    + " id VARCHAR(36) PRIMARY KEY,"
                    + " username VARCHAR(50) NOT NULL,"
                    + " full_name VARCHAR(100) NOT NULL,"
                    + " score DOUBLE NOT NULL,"
                    + " correct_cnt INT NOT NULL,"
                    + " total_cnt INT NOT NULL,"
                    + " duration_sec INT NOT NULL,"
                    + " submitted_at BIGINT NOT NULL,"
                    + " detail_json MEDIUMTEXT NOT NULL"
                    + ") CHARACTER SET utf8mb4");

            boolean firstUserSeed = countRows(st, "users") == 0;
            seedUsers(c);
            if (firstUserSeed && countRows(st, "questions") == 0) {
                seedSampleQuestions(c);
            }
            SampleQuestions.seed(c);
        }
    }

    private static int countRows(Statement st, String table) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void seedUsers(Connection c) throws SQLException {
        // Chuyển các tài khoản mẫu cũ (nếu từng lưu hash SHA-256 của 123456) về mật khẩu thường cho dễ đọc
        try (Statement st = c.createStatement()) {
            st.executeUpdate("UPDATE users SET password = '123456' "
                    + "WHERE password = '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92'");
        }
        String sql = "INSERT INTO users (username, password, full_name, role) VALUES (?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE full_name = VALUES(full_name)";
        Object[][] rows = {
                {"gv1", "123456", "Giáo Viên A", "TEACHER"},
                {"sv1", "123456", "Lưu Trường Giang", "STUDENT"},
                {"sv2", "123456", "Hoàng Mạnh Huy", "STUDENT"}
        };
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (Object[] r : rows) {
                ps.setString(1, (String) r[0]);
                ps.setString(2, (String) r[1]);
                ps.setString(3, (String) r[2]);
                ps.setString(4, (String) r[3]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void seedSampleQuestions(Connection c) throws SQLException {
        String sql = "INSERT IGNORE INTO questions (id, content, option_a, option_b, option_c, option_d, correct, created_at)"
                + " VALUES (?,?,?,?,?,?,?,?)";
        long baseTime = 1700000000000L;
        String[][] rows = {
                {"00000000-0000-0000-0000-000000000001",
                        "Giao thức nào đảm bảo truyền dữ liệu tin cậy, theo đúng thứ tự trong TCP/IP?",
                        "UDP", "TCP", "ICMP", "ARP", "B"},
                {"00000000-0000-0000-0000-000000000002",
                        "Trong Java Socket, lớp nào dùng ở phía Server để lắng nghe kết nối TCP đến?",
                        "Socket", "DatagramSocket", "ServerSocket", "InetAddress", "C"},
                {"00000000-0000-0000-0000-000000000003",
                        "Thuật toán cân bằng tải Round Robin hoạt động như thế nào?",
                        "Chọn server có ít kết nối nhất", "Phân phối yêu cầu lần lượt xoay vòng qua các server",
                        "Luôn gửi về server đầu tiên", "Chọn ngẫu nhiên theo địa chỉ IP", "B"},
                {"00000000-0000-0000-0000-000000000004",
                        "Cổng mặc định của dịch vụ HTTP là cổng nào?",
                        "21", "22", "80", "443", "C"},
                {"00000000-0000-0000-0000-000000000005",
                        "Lớp JDBC nào dùng để thực thi câu lệnh SQL có tham số (?) chống SQL Injection?",
                        "Statement", "PreparedStatement", "ResultSet", "DriverManager", "B"}
        };
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < rows.length; i++) {
                String[] r = rows[i];
                ps.setString(1, r[0]);
                ps.setString(2, r[1]);
                ps.setString(3, r[2]);
                ps.setString(4, r[3]);
                ps.setString(5, r[4]);
                ps.setString(6, r[5]);
                ps.setString(7, r[6]);
                ps.setLong(8, baseTime + i * 1000L);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
