package vn.edu.hau.exam.lite.lb;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.Json;
import vn.edu.hau.exam.lite.common.Log;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeInfo;
import vn.edu.hau.exam.lite.common.NodeStatus;

/**
 * Bộ cân bằng tải (Load Balancer) cổng 9000.
 *  - Round Robin: yêu cầu thứ 1 -> server 1, thứ 2 -> server 2, ..., thứ 5 -> server 1 ...
 *  - Heartbeat : cứ vài giây gửi PING tới từng server; server không trả lời bị đánh dấu "chết" và bị bỏ qua.
 *  - Failover  : nếu chuyển tiếp thất bại giữa chừng, đánh dấu chết và thử server kế tiếp.
 */
public class LoadBalancer {

    private static class Backend {
        final NodeInfo node;
        volatile boolean alive = false;
        final AtomicLong requests = new AtomicLong();

        Backend(NodeInfo node) {
            this.node = node;
        }
    }

    private final List<Backend> backends = new ArrayList<>();
    private final AtomicInteger next = new AtomicInteger();    // con trỏ Round Robin
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public LoadBalancer() {
        for (NodeInfo n : Config.nodes()) {
            backends.add(new Backend(n));
        }
    }

    public static void main(String[] args) throws Exception {
        new LoadBalancer().start();
    }

    public void start() throws IOException {
        heartbeatOnce();                                        // kiểm tra ngay lúc khởi động
        ScheduledExecutorService hb = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "heartbeat");
            t.setDaemon(true);
            return t;
        });
        long period = Config.getInt("lb.heartbeatMs");
        hb.scheduleAtFixedRate(this::heartbeatOnce, period, period, TimeUnit.MILLISECONDS);

        try (ServerSocket ss = new ServerSocket(Config.getInt("lb.port"))) {
            Log.info("LB", "Load Balancer lắng nghe cổng " + Config.getInt("lb.port") + " (Round Robin)");
            while (true) {
                Socket s = ss.accept();
                pool.submit(() -> serve(s));
            }
        }
    }

    // ------------------------------------------------------------------ heartbeat
    private void heartbeatOnce() {
        for (Backend b : backends) {
            boolean now;
            try {
                Message r = Net.request(b.node.host(), b.node.port(), Message.request("PING"));
                now = Boolean.TRUE.equals(r.ok);
            } catch (IOException e) {
                now = false;
            }
            if (now != b.alive) {
                Log.info("LB", b.node.id() + (now ? " ĐÃ SỐNG LẠI" : " KHÔNG PHẢN HỒI -> loại khỏi vòng xoay"));
            }
            b.alive = now;
        }
    }

    // ------------------------------------------------------------------ xử lý client
    private void serve(Socket s) {
        try (s;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                out.write(route(line));
                out.write('\n');
                out.flush();
            }
        } catch (IOException ignored) {
            // client ngắt kết nối
        }
    }

    private String route(String line) {
        String cmd;
        try {
            Message req = Json.parse(line);
            cmd = req.cmd == null ? "" : req.cmd;
            if ("STATUS".equals(cmd)) {                         // LB tự trả lời, không chuyển tiếp
                return Json.toLine(status());
            }
        } catch (IOException e) {
            return Json.toLine(Message.fail("Gói tin không đúng định dạng JSON"));
        }
        return forward(line, cmd);
    }

    /** Round Robin + failover: chọn server sống kế tiếp, chuyển nguyên dòng JSON cho nó. */
    private String forward(String line, String cmd) {
        int n = backends.size();
        int start = Math.floorMod(next.getAndIncrement(), n);
        for (int i = 0; i < n; i++) {
            Backend b = backends.get((start + i) % n);
            if (!b.alive) {
                continue;
            }
            try {
                String resp = Net.requestRaw(b.node.host(), b.node.port(), line);
                b.requests.incrementAndGet();
                Log.info("LB", "Chuyển " + cmd + " -> " + b.node.id() + " (" + b.node.host() + ":" + b.node.port() + ")");
                return resp;
            } catch (IOException e) {
                b.alive = false;                                // server vừa chết -> thử server kế tiếp
                Log.info("LB", b.node.id() + " lỗi kết nối, chuyển sang server khác");
            }
        }
        return Json.toLine(Message.fail("Không có server nào đang hoạt động"));
    }

    private Message status() {
        Message m = Message.ok();
        m.server = "LOAD_BALANCER";
        m.cluster = new ArrayList<>();
        for (Backend b : backends) {
            m.cluster.add(new NodeStatus(b.node.id(), b.node.port(), b.alive, b.requests.get()));
        }
        return m;
    }
}
