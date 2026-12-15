package vn.edu.hau.exam.lite.server;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.AttemptDetail;
import vn.edu.hau.exam.lite.common.Json;

/** Truy cập bảng attempts (lịch sử nộp bài và chấm điểm). */
public class AttemptDao {
    private final Db db;

    public AttemptDao(Db db) {
        this.db = db;
    }

    public void upsert(Attempt a) throws SQLException {
        String sql = "INSERT INTO attempts (id, username, full_name, score, correct_cnt, total_cnt, duration_sec, submitted_at, detail_json)"
                + " VALUES (?,?,?,?,?,?,?,?,?)"
                + " ON DUPLICATE KEY UPDATE score=VALUES(score), correct_cnt=VALUES(correct_cnt),"
                + " total_cnt=VALUES(total_cnt), duration_sec=VALUES(duration_sec),"
                + " submitted_at=VALUES(submitted_at), detail_json=VALUES(detail_json)";
        try (Connection c = db.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, a);
            ps.executeUpdate();
        }
    }

    public List<Attempt> findAll() throws SQLException {
        List<Attempt> list = new ArrayList<>();
        try (Connection c = db.open();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM attempts ORDER BY submitted_at DESC, id")) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public List<Attempt> findByUsername(String username) throws SQLException {
        List<Attempt> list = new ArrayList<>();
        String sql = "SELECT * FROM attempts WHERE username = ? ORDER BY submitted_at DESC, id";
        try (Connection c = db.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public void replaceAll(List<Attempt> list) throws SQLException {
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM attempts");
            }
            String sql = "INSERT INTO attempts (id, username, full_name, score, correct_cnt, total_cnt, duration_sec, submitted_at, detail_json)"
                    + " VALUES (?,?,?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (Attempt a : list) {
                    bind(ps, a);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            c.commit();
        }
    }

    private static void bind(PreparedStatement ps, Attempt a) throws SQLException {
        ps.setString(1, a.id);
        ps.setString(2, a.username);
        ps.setString(3, a.fullName);
        ps.setDouble(4, a.score);
        ps.setInt(5, a.correctCount);
        ps.setInt(6, a.totalCount);
        ps.setInt(7, a.durationSec);
        ps.setLong(8, a.submittedAt);
        ps.setString(9, Json.toLine(a.details == null ? List.of() : a.details));
    }

    private static Attempt map(ResultSet rs) throws SQLException {
        Attempt a = new Attempt();
        a.id = rs.getString("id");
        a.username = rs.getString("username");
        a.fullName = rs.getString("full_name");
        a.score = rs.getDouble("score");
        a.correctCount = rs.getInt("correct_cnt");
        a.totalCount = rs.getInt("total_cnt");
        a.durationSec = rs.getInt("duration_sec");
        a.submittedAt = rs.getLong("submitted_at");
        String json = rs.getString("detail_json");
        try {
            a.details = (json == null || json.isBlank())
                    ? List.of()
                    : Json.parseList(json, AttemptDetail.class);
        } catch (IOException e) {
            a.details = List.of();
        }
        return a;
    }
}
