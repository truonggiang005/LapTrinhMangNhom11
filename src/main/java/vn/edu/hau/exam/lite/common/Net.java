package vn.edu.hau.exam.lite.common;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Gửi 1 dòng JSON qua TCP và đọc 1 dòng phản hồi (mỗi lần gọi mở 1 kết nối mới), kèm tiện ích mạng LAN. */
public final class Net {
    private Net() { }

    public static String requestRaw(String host, int port, String line) throws IOException {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), Config.getInt("net.connectTimeoutMs"));
            s.setSoTimeout(Config.getInt("net.readTimeoutMs"));
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.write(line);
            out.write('\n');
            out.flush();
            String resp = in.readLine();
            if (resp == null) {
                throw new IOException("Server đóng kết nối");
            }
            return resp;
        }
    }

    public static Message request(String host, int port, Message m) throws IOException {
        return Json.parse(requestRaw(host, port, Json.toLine(m)));
    }

    /** Kiểm tra PING qua TCP và đo độ trễ (ms); ném IOException nếu không kết nối được. */
    public static double pingLatencyMs(String host, int port) throws IOException {
        long t0 = System.nanoTime();
        Message r = request(host, port, Message.request("PING"));
        if (!Boolean.TRUE.equals(r.ok)) {
            throw new IOException(r.error != null ? r.error : "Phản hồi không hợp lệ");
        }
        return Math.round(((System.nanoTime() - t0) / 1_000_000.0) * 100.0) / 100.0;
    }

    /** Lấy danh sách địa chỉ IPv4 LAN đang hoạt động trên máy hiện tại (bỏ loopback). */
    public static List<String> detectLanIps() {
        List<String> result = new ArrayList<>();
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        result.add(addr.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (result.isEmpty()) {
            try {
                result.add(InetAddress.getLocalHost().getHostAddress());
            } catch (Exception ignored) {
                result.add("127.0.0.1");
            }
        }
        return result;
    }

    public static String localHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "localhost";
        }
    }
}
