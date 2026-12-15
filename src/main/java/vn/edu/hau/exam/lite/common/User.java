package vn.edu.hau.exam.lite.common;

/** Thông tin tài khoản người dùng (không trả mật khẩu về client). */
public class User {
    public String username;
    public String fullName;
    public String role;      // "TEACHER" | "STUDENT"

    public User() { }

    public User(String username, String fullName, String role) {
        this.username = username;
        this.fullName = fullName;
        this.role = role;
    }

    public boolean isTeacher() {
        return "TEACHER".equals(role);
    }

    public boolean isStudent() {
        return "STUDENT".equals(role);
    }
}
