package vn.edu.hau.exam.lite.server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import vn.edu.hau.exam.lite.common.User;

/** Truy cập bảng users để đăng nhập và kiểm tra quyền. */
public class UserDao {
    private final Db db;

    public UserDao(Db db) {
        this.db = db;
    }

    public User authenticate(String username, String rawPassword) throws SQLException {
        if (username == null || username.isBlank() || rawPassword == null) {
            return null;
        }
        String sql = "SELECT username, password, full_name, role FROM users WHERE username = ?";
        try (Connection c = db.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String stored = rs.getString("password");
                if (!rawPassword.equals(stored)) {
                    return null;
                }
                return new User(rs.getString("username"), rs.getString("full_name"), rs.getString("role"));
            }
        }
    }

    public User findByUsername(String username) throws SQLException {
        if (username == null || username.isBlank()) {
            return null;
        }
        String sql = "SELECT username, full_name, role FROM users WHERE username = ?";
        try (Connection c = db.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? new User(rs.getString("username"), rs.getString("full_name"), rs.getString("role"))
                        : null;
            }
        }
    }
}
