package vn.edu.hau.exam.lite.common;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Gửi 1 dòng JSON qua TCP và đọc 1 dòng phản hồi (mỗi lần gọi mở 1 kết nối mới). */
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
}
