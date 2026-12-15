package vn.edu.hau.exam.lite.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Đọc file application.properties. Giá trị có thể bị ghi đè bằng -Dten.khoa=gia_tri. */
public final class Config {
    private static final Properties P = new Properties();

    static {
        try (InputStream in = Config.class.getResourceAsStream("/application.properties")) {
            P.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("Không đọc được application.properties", e);
        }
    }

    private Config() { }

    public static String get(String key) {
        String v = System.getProperty(key);
        return v != null ? v : P.getProperty(key, "");
    }

    public static int getInt(String key) {
        return Integer.parseInt(get(key).trim());
    }

    public static String authSecret() {
        String s = get("auth.secret");
        return s.isBlank() ? "hau-exam-lite-secret-2026" : s;
    }

    /** Danh sách tất cả server (1..server.count). */
    public static List<NodeInfo> nodes() {
        List<NodeInfo> list = new ArrayList<>();
        int n = getInt("server.count");
        for (int i = 1; i <= n; i++) {
            list.add(node(i));
        }
        return list;
    }

    /** Thông tin server thứ i (bắt đầu từ 1). */
    public static NodeInfo node(int i) {
        String p = "server." + i + ".";
        return new NodeInfo(i, get(p + "id"), get(p + "host"), getInt(p + "port"), get(p + "db.name"));
    }
}
