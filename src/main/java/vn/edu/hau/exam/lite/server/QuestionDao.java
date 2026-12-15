package vn.edu.hau.exam.lite.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hau.exam.lite.common.Question;

/** Truy cập bảng questions trong CSDL riêng của 1 server (JDBC thuần). */
public class QuestionDao {
    private final Db db;

    public QuestionDao(Db db) {
        this.db = db;
    }

    // ---------- CREATE + UPDATE (upsert dùng chung) ----------
    public void upsert(Question q) throws SQLException {
        String sql = "INSERT INTO questions (id, content, option_a, option_b, option_c, option_d, correct, created_at)"
                + " VALUES (?,?,?,?,?,?,?,?)"
                + " ON DUPLICATE KEY UPDATE content=VALUES(content), option_a=VALUES(option_a),"
                + " option_b=VALUES(option_b), option_c=VALUES(option_c), option_d=VALUES(option_d),"
                + " correct=VALUES(correct)";
        try (Connection c = db.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, q);
            ps.executeUpdate();
        }
    }

    // ---------- READ ----------
    public List<Question> findAll() throws SQLException {
        List<Question> list = new ArrayList<>();
        try (Connection c = db.open();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM questions ORDER BY created_at, id")) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public Question findById(String id) throws SQLException {
        try (Connection c = db.open();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM questions WHERE id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    // ---------- DELETE ----------
    /** @return số dòng đã xóa (0 = không tìm thấy) */
    public int delete(String id) throws SQLException {
        try (Connection c = db.open();
             PreparedStatement ps = c.prepareStatement("DELETE FROM questions WHERE id=?")) {
            ps.setString(1, id);
            return ps.executeUpdate();
        }
    }

    /** Xóa sạch rồi nạp lại toàn bộ danh sách (dùng khi server khởi động lại để bắt kịp dữ liệu). */
    public void replaceAll(List<Question> list) throws SQLException {
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM questions");
            }
            String sql = "INSERT INTO questions (id, content, option_a, option_b, option_c, option_d, correct, created_at)"
                    + " VALUES (?,?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (Question q : list) {
                    bind(ps, q);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            c.commit();
        }
    }

    private static void bind(PreparedStatement ps, Question q) throws SQLException {
        ps.setString(1, q.id);
        ps.setString(2, q.content);
        ps.setString(3, q.optionA);
        ps.setString(4, q.optionB);
        ps.setString(5, q.optionC);
        ps.setString(6, q.optionD);
        ps.setString(7, q.correct);
        ps.setLong(8, q.createdAt);
    }

    private static Question map(ResultSet rs) throws SQLException {
        Question q = new Question();
        q.id = rs.getString("id");
        q.content = rs.getString("content");
        q.optionA = rs.getString("option_a");
        q.optionB = rs.getString("option_b");
        q.optionC = rs.getString("option_c");
        q.optionD = rs.getString("option_d");
        q.correct = rs.getString("correct");
        q.createdAt = rs.getLong("created_at");
        return q;
    }
}
