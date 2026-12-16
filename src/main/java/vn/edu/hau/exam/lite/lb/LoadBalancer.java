package vn.edu.hau.exam.lite.lb;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.Json;
import vn.edu.hau.exam.lite.common.LoadBalancerStats;
import vn.edu.hau.exam.lite.common.Log;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeConfig;
import vn.edu.hau.exam.lite.common.NodeInfo;
import vn.edu.hau.exam.lite.common.NodeStatus;
import vn.edu.hau.exam.lite.common.RouteEvent;

/**
 * Bộ cân bằng tải (Load Balancer) cổng 9000.
 * - Round Robin: lần lượt xoay vòng qua các server đang sống.
 * - Heartbeat : cứ vài giây gửi PING tới từng server; server không trả lời bị
 * đánh dấu "chết" và bị bỏ qua.
 * - Failover : nếu chuyển tiếp thất bại giữa chừng, đánh dấu chết và thử server
 * kế tiếp.
 * - Metrics : theo dõi thuộc tính LB, thời gian cân bằng tải, tỷ lệ % phân chia
 * và nhật ký điều phối.
 */
public class LoadBalancer {
    private static final int MAX_RECENT_LOGS = 100;
    private static final String ALGORITHM_NAME = "Round Robin (kèm Heartbeat & Failover)";

    private static class Backend {
        final NodeInfo node;
        volatile boolean alive = false;
        long requests = 0;
        long failovers = 0;
        long totalResponseNs = 0;
        long minResponseNs = Long.MAX_VALUE;
        long maxResponseNs = 0;
        long lastResponseNs = 0;
        long lastRequestAt = 0;
        double heartbeatLatencyMs = 0.0;
        long lastHeartbeatAt = 0;
        String lastFailoverTo = null;

        Backend(NodeInfo node) {
            this.node = node;
        }
    }

    private final String host;
    private final int port;
    private final int heartbeatMs;
    private final List<String> lanIps = Collections.unmodifiableList(Net.detectLanIps());
    private final List<Backend> backends = new ArrayList<>();
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Object statsLock = new Object();

    private final long startedAt = System.currentTimeMillis();
    private final AtomicInteger activeConnections = new AtomicInteger();
    private final AtomicLong totalConnections = new AtomicLong();
    private final AtomicInteger activeRequests = new AtomicInteger();
    private final AtomicLong statusQueries = new AtomicLong();

    private int rrCursor = 0;
    private long totalRequests = 0;
    private long failedRequests = 0;
    private long failoverCount = 0;
    private long totalBalanceTimeNs = 0;
    private long minBalanceTimeNs = Long.MAX_VALUE;
    private long maxBalanceTimeNs = 0;
    private long lastBalanceTimeNs = 0;
    private long totalRoutingTimeNs = 0;
    private long lastRoutingTimeNs = 0;
    private long lastRequestAt = 0;
    private long lastHeartbeatAt = 0;
    private double lastHeartbeatDurationMs = 0.0;
    private long heartbeatCheckCount = 0;
    private long requestSeq = 0;
    private final Deque<RouteEvent> recentLogs = new ArrayDeque<>(MAX_RECENT_LOGS);

    private volatile ServerSocket serverSocket;
    private volatile ScheduledExecutorService heartbeatScheduler;
    private volatile boolean running = true;

    public LoadBalancer() {
        this(Config.get("lb.host"), Config.getInt("lb.port"), Config.nodes(), Config.getInt("lb.heartbeatMs"));
    }

    public LoadBalancer(String host, int port, List<NodeInfo> nodes, int heartbeatMs) {
        this.host = host;
        this.port = port;
        this.heartbeatMs = heartbeatMs;
        for (NodeInfo n : nodes) {
            backends.add(new Backend(n));
        }
    }

    public static void main(String[] args) throws Exception {
        new LoadBalancer().start();
    }

    public void start() throws IOException {
        heartbeatOnce(); // kiểm tra ngay lúc khởi động
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "heartbeat");
            t.setDaemon(true);
            return t;
        });
        heartbeatScheduler.scheduleAtFixedRate(this::heartbeatOnce, heartbeatMs, heartbeatMs, TimeUnit.MILLISECONDS);

        try (ServerSocket ss = new ServerSocket(port)) {
            this.serverSocket = ss;
            Log.info("LB", "Load Balancer lắng nghe cổng " + ss.getLocalPort() + " (Round Robin)");
            while (running) {
                Socket s = ss.accept();
                pool.submit(() -> serve(s));
            }
        } catch (IOException e) {
            if (running) {
                throw e;
            }
        }
    }

    public int getBoundPort() {
        ServerSocket ss = serverSocket;
        return ss != null ? ss.getLocalPort() : port;
    }

    public void stop() {
        running = false;
        if (heartbeatScheduler != null) {
            heartbeatScheduler.shutdownNow();
        }
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        pool.shutdownNow();
    }

    // ------------------------------------------------------------------ heartbeat
    public void heartbeatOnce() {
        List<Backend> snapshot;
        synchronized (statsLock) {
            snapshot = new ArrayList<>(backends);
        }
        long sweepStart = System.nanoTime();
        for (Backend b : snapshot) {
            boolean now;
            long pingStart = System.nanoTime();
            try {
                Message r = Net.request(b.node.host(), b.node.port(), Message.request("PING"));
                now = Boolean.TRUE.equals(r.ok);
            } catch (IOException e) {
                now = false;
            }
            double pingMs = (System.nanoTime() - pingStart) / 1_000_000.0;
            long checkedAt = System.currentTimeMillis();
            if (now != b.alive) {
                Log.info("LB", b.node.id() + (now ? " ĐÃ SỐNG LẠI" : " KHÔNG PHẢN HỒI -> loại khỏi vòng xoay"));
            }
            synchronized (statsLock) {
                b.alive = now;
                if (now) {
                    b.lastFailoverTo = null;
                }
                b.heartbeatLatencyMs = now ? round2(pingMs) : 0.0;
                b.lastHeartbeatAt = checkedAt;
            }
        }
        double sweepMs = (System.nanoTime() - sweepStart) / 1_000_000.0;
        long finishedAt = System.currentTimeMillis();
        synchronized (statsLock) {
            lastHeartbeatDurationMs = round2(sweepMs);
            lastHeartbeatAt = finishedAt;
            heartbeatCheckCount++;
        }
    }

    // ------------------------------------------------------------------ xử lý
    // client
    private void serve(Socket s) {
        activeConnections.incrementAndGet();
        totalConnections.incrementAndGet();
        try (s;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter out = new BufferedWriter(
                        new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                out.write(route(line));
                out.write('\n');
                out.flush();
            }
        } catch (IOException ignored) {
            // client ngắt kết nối
        } finally {
            activeConnections.decrementAndGet();
        }
    }

    private String route(String line) {
        String cmd;
        try {
            Message req = Json.parse(line);
            cmd = req.cmd == null ? "" : req.cmd;
            if ("STATUS".equals(cmd)) { // LB tự trả lời, không chuyển tiếp
                statusQueries.incrementAndGet();
                return Json.toLine(status());
            }
            if ("RESET_STATS".equals(cmd)) { // Đặt lại bộ đếm thống kê của LB
                resetStats();
                Log.info("LB", "Đã đặt lại bộ đếm thống kê Load Balancer");
                return Json.toLine(status());
            }
            if ("SET_NODES".equals(cmd)) { // Cập nhật danh sách máy Server từ giao diện
                return Json.toLine(setNodes(req.nodes));
            }
            if ("CHECK_NODE".equals(cmd)) { // Kiểm tra kết nối TCP từ LB tới 1 máy Server
                return Json.toLine(checkNode(req.nodes));
            }
        } catch (IOException e) {
            return Json.toLine(Message.fail("Gói tin không đúng định dạng JSON"));
        }
        return forward(line, cmd);
    }

    private Backend pickNextAlive(Set<Backend> excluded) {
        synchronized (statsLock) {
            int n = backends.size();
            if (n == 0) {
                return null;
            }
            int start = Math.floorMod(rrCursor, n);
            for (int i = 0; i < n; i++) {
                int idx = (start + i) % n;
                Backend candidate = backends.get(idx);
                if (!excluded.contains(candidate) && candidate.alive) {
                    rrCursor = (idx + 1) % n;
                    return candidate;
                }
            }
            return null;
        }
    }

    /**
     * Round Robin + failover: chọn server sống kế tiếp, chuyển nguyên dòng JSON cho
     * nó.
     */
    private String forward(String line, String cmd) {
        int maxTries;
        synchronized (statsLock) {
            maxTries = backends.size();
        }
        Set<Backend> tried = new HashSet<>();
        List<String> failedNodes = new ArrayList<>();
        List<Backend> failedBackends = new ArrayList<>();
        long reqStartNs = System.nanoTime();
        long routingNs = 0;

        activeRequests.incrementAndGet();
        try {
            for (int attempt = 0; attempt < maxTries; attempt++) {
                long r0 = System.nanoTime();
                Backend b = pickNextAlive(tried);
                routingNs += System.nanoTime() - r0;
                if (b == null) {
                    break;
                }
                tried.add(b);

                long fwdStartNs = System.nanoTime();
                try {
                    String resp = Net.requestRaw(b.node.host(), b.node.port(), line);
                    long fwdEndNs = System.nanoTime();
                    long serverNs = fwdEndNs - fwdStartNs;
                    long totalNs = fwdEndNs - reqStartNs;
                    double totalMs = totalNs / 1_000_000.0;
                    double routingMs = routingNs / 1_000_000.0;
                    long now = System.currentTimeMillis();

                    recordSuccess(b, cmd, serverNs, totalNs, routingNs, now, failedNodes, failedBackends);
                    Log.info("LB", String.format("Chuyển %s -> %s (%s:%d) [%.2f ms]",
                            cmd, b.node.id(), b.node.host(), b.node.port(), totalMs));
                    return attachLbTiming(resp, totalMs, routingMs);
                } catch (IOException e) {
                    b.alive = false; // server vừa chết -> thử server kế tiếp
                    failedNodes.add(b.node.id());
                    failedBackends.add(b);
                    synchronized (statsLock) {
                        b.failovers++;
                        failoverCount++;
                    }
                    Log.info("LB", b.node.id() + " lỗi kết nối, chuyển sang server khác");
                }
            }

            long failEndNs = System.nanoTime();
            long totalNs = failEndNs - reqStartNs;
            double totalMs = totalNs / 1_000_000.0;
            double routingMs = routingNs / 1_000_000.0;
            recordFailure(cmd, totalNs, routingNs, System.currentTimeMillis(), failedNodes);

            Message fail = Message.fail("Không có server nào đang hoạt động");
            fail.lbTimeMs = round2(totalMs);
            fail.lbRoutingMs = round3(routingMs);
            fail.lbServer = "LOAD_BALANCER (" + host + ":" + getBoundPort() + ")";
            return Json.toLine(fail);
        } finally {
            activeRequests.decrementAndGet();
        }
    }

    private void recordSuccess(Backend b, String cmd, long serverNs, long totalNs,
            long routingNs, long now, List<String> failedNodes, List<Backend> failedBackends) {
        synchronized (statsLock) {
            for (Backend fb : failedBackends) {
                fb.lastFailoverTo = b.node.id();
            }
            b.requests++;
            b.lastResponseNs = serverNs;
            b.totalResponseNs += serverNs;
            if (serverNs < b.minResponseNs) {
                b.minResponseNs = serverNs;
            }
            if (serverNs > b.maxResponseNs) {
                b.maxResponseNs = serverNs;
            }
            b.lastRequestAt = now;

            totalRequests++;
            lastBalanceTimeNs = totalNs;
            totalBalanceTimeNs += totalNs;
            if (totalNs < minBalanceTimeNs) {
                minBalanceTimeNs = totalNs;
            }
            if (totalNs > maxBalanceTimeNs) {
                maxBalanceTimeNs = totalNs;
            }
            lastRoutingTimeNs = routingNs;
            totalRoutingTimeNs += routingNs;
            lastRequestAt = now;

            RouteEvent ev = new RouteEvent();
            ev.seq = ++requestSeq;
            ev.timestamp = now;
            ev.cmd = cmd;
            ev.targetServer = b.node.id();
            ev.targetAddress = b.node.host() + ":" + b.node.port();
            ev.routingTimeMs = round3(routingNs / 1_000_000.0);
            ev.totalTimeMs = round2(totalNs / 1_000_000.0);
            ev.failoverUsed = !failedNodes.isEmpty();
            ev.ok = true;
            ev.note = failedNodes.isEmpty() ? "OK" : "Failover từ " + String.join(", ", failedNodes);
            pushLog(ev);
        }
    }

    private void recordFailure(String cmd, long totalNs, long routingNs, long now, List<String> failedNodes) {
        synchronized (statsLock) {
            failedRequests++;
            lastBalanceTimeNs = totalNs;
            lastRoutingTimeNs = routingNs;
            lastRequestAt = now;

            RouteEvent ev = new RouteEvent();
            ev.seq = ++requestSeq;
            ev.timestamp = now;
            ev.cmd = cmd;
            ev.targetServer = "NONE";
            ev.targetAddress = "-";
            ev.routingTimeMs = round3(routingNs / 1_000_000.0);
            ev.totalTimeMs = round2(totalNs / 1_000_000.0);
            ev.failoverUsed = !failedNodes.isEmpty();
            ev.ok = false;
            ev.note = failedNodes.isEmpty()
                    ? "Không có server nào đang hoạt động"
                    : "Thất bại sau khi thử: " + String.join(", ", failedNodes);
            pushLog(ev);
        }
    }

    private void pushLog(RouteEvent ev) {
        if (recentLogs.size() >= MAX_RECENT_LOGS) {
            recentLogs.removeLast();
        }
        recentLogs.addFirst(ev);
    }

    private String attachLbTiming(String resp, double totalMs, double routingMs) {
        try {
            Message parsed = Json.parse(resp);
            parsed.lbTimeMs = round2(totalMs);
            parsed.lbRoutingMs = round3(routingMs);
            parsed.lbServer = "LOAD_BALANCER (" + host + ":" + getBoundPort() + ")";
            return Json.toLine(parsed);
        } catch (IOException e) {
            return resp;
        }
    }

    public void resetStats() {
        synchronized (statsLock) {
            for (Backend b : backends) {
                b.requests = 0;
                b.failovers = 0;
                b.totalResponseNs = 0;
                b.minResponseNs = Long.MAX_VALUE;
                b.maxResponseNs = 0;
                b.lastResponseNs = 0;
                b.lastRequestAt = 0;
                b.lastFailoverTo = null;
            }
            rrCursor = 0;
            totalRequests = 0;
            failedRequests = 0;
            failoverCount = 0;
            totalBalanceTimeNs = 0;
            minBalanceTimeNs = Long.MAX_VALUE;
            maxBalanceTimeNs = 0;
            lastBalanceTimeNs = 0;
            totalRoutingTimeNs = 0;
            lastRoutingTimeNs = 0;
            lastRequestAt = 0;
            requestSeq = 0;
            recentLogs.clear();
        }
    }

    public Message status() {
        Message m = Message.ok();
        m.server = "LOAD_BALANCER";
        m.cluster = new ArrayList<>(backends.size());
        LoadBalancerStats stats = new LoadBalancerStats();

        synchronized (statsLock) {
            int n = backends.size();
            int aliveCount = 0;
            for (Backend b : backends) {
                if (b.alive) {
                    aliveCount++;
                }
            }

            int nextIdx = -1;
            if (n > 0) {
                int start = Math.floorMod(rrCursor, n);
                for (int i = 0; i < n; i++) {
                    int idx = (start + i) % n;
                    if (backends.get(idx).alive) {
                        nextIdx = idx;
                        break;
                    }
                }
            }

            double expectedShare = aliveCount > 0 ? round2(100.0 / aliveCount) : 0.0;
            String[] redirectedTo = new String[n];
            boolean[] viaFailover = new boolean[n];
            List<List<String>> takenOverFrom = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                takenOverFrom.add(new ArrayList<>());
            }

            for (int i = 0; i < n; i++) {
                Backend b = backends.get(i);
                if (b.alive || aliveCount == 0) {
                    continue;
                }
                int targetIdx = -1;
                if (b.lastFailoverTo != null) {
                    for (int k = 0; k < n; k++) {
                        if (backends.get(k).alive && b.lastFailoverTo.equals(backends.get(k).node.id())) {
                            targetIdx = k;
                            viaFailover[i] = true;
                            break;
                        }
                    }
                }
                if (targetIdx < 0) {
                    for (int step = 1; step <= n; step++) {
                        int cand = (i + step) % n;
                        if (backends.get(cand).alive) {
                            targetIdx = cand;
                            break;
                        }
                    }
                }
                if (targetIdx >= 0) {
                    redirectedTo[i] = backends.get(targetIdx).node.id();
                    takenOverFrom.get(targetIdx).add(b.node.id());
                }
            }

            int deadCount = n - aliveCount;
            for (int i = 0; i < n; i++) {
                Backend b = backends.get(i);
                NodeStatus ns = new NodeStatus(b.node.id(), b.node.port(), b.alive, b.requests);
                ns.index = b.node.index();
                ns.host = b.node.host();
                ns.dbName = b.node.dbName();
                ns.nextInQueue = (i == nextIdx);
                ns.sharePercent = totalRequests > 0 ? round2((b.requests * 100.0) / totalRequests) : 0.0;
                ns.expectedSharePercent = b.alive ? expectedShare : 0.0;
                ns.failovers = b.failovers;
                ns.avgResponseMs = b.requests > 0 ? round2((b.totalResponseNs / 1_000_000.0) / b.requests) : 0.0;
                ns.lastResponseMs = b.requests > 0 ? round2(b.lastResponseNs / 1_000_000.0) : 0.0;
                ns.minResponseMs = (b.requests > 0 && b.minResponseNs != Long.MAX_VALUE)
                        ? round2(b.minResponseNs / 1_000_000.0)
                        : 0.0;
                ns.maxResponseMs = b.requests > 0 ? round2(b.maxResponseNs / 1_000_000.0) : 0.0;
                ns.heartbeatLatencyMs = b.heartbeatLatencyMs;
                ns.lastRequestAt = b.lastRequestAt;
                ns.lastHeartbeatAt = b.lastHeartbeatAt;

                if (!b.alive) {
                    ns.redirectedTo = redirectedTo[i];
                    if (redirectedTo[i] != null) {
                        ns.transferStatus = "→ " + redirectedTo[i] + (viaFailover[i] ? " (Failover)" : " (Kế tiếp RR)");
                        ns.role = "Ngừng phục vụ (chuyển sang " + redirectedTo[i] + ") • Chờ đồng bộ";
                    } else {
                        ns.transferStatus = "Không có server khả dụng";
                        ns.role = "Ngừng phục vụ (Toàn cụm đã tắt)";
                    }
                } else {
                    ns.redirectedTo = null;
                    List<String> fromList = takenOverFrom.get(i);
                    if (deadCount == 0) {
                        ns.transferStatus = "Không (Đang hoạt động)";
                        ns.role = ns.nextInQueue
                                ? String.format(Locale.US, "Server kế tiếp (RR) • Chia tải %.2f%% • Đồng bộ", expectedShare)
                                : String.format(Locale.US, "Xử lý song song • Chia tải %.2f%% • Đồng bộ", expectedShare);
                    } else if (aliveCount == 1) {
                        ns.transferStatus = "Nhận thay: " + String.join(", ", fromList);
                        ns.role = "Server duy nhất hoạt động • Gánh 100% tải cụm";
                    } else if (!fromList.isEmpty()) {
                        String replaced = String.join(", ", fromList);
                        ns.transferStatus = "Nhận thay từ: " + replaced;
                        ns.role = String.format(Locale.US, "Gánh tải thay %s (%.2f%% tải)%s",
                                replaced, expectedShare, ns.nextInQueue ? " • Kế tiếp RR" : " • Đồng bộ");
                    } else {
                        ns.transferStatus = "Không (Chia tải cụm)";
                        ns.role = String.format(Locale.US, "Gánh tải chia sẻ cụm (%.2f%% tải)%s",
                                expectedShare, ns.nextInQueue ? " • Kế tiếp RR" : " • Đồng bộ");
                    }
                }
                m.cluster.add(ns);
            }

            stats.lbId = "LOAD_BALANCER";
            stats.host = host;
            stats.port = getBoundPort();
            stats.lanIps = lanIps;
            stats.algorithm = ALGORITHM_NAME;
            stats.heartbeatIntervalMs = heartbeatMs;
            stats.connectTimeoutMs = Config.getInt("net.connectTimeoutMs");
            stats.readTimeoutMs = Config.getInt("net.readTimeoutMs");

            stats.totalServers = n;
            stats.aliveServers = aliveCount;
            stats.deadServers = n - aliveCount;
            stats.nextPointer = nextIdx >= 0 ? nextIdx : (n > 0 ? Math.floorMod(rrCursor, n) : 0);
            stats.nextServerId = nextIdx >= 0 ? backends.get(nextIdx).node.id() : "Không có";
            stats.expectedSharePercent = expectedShare;

            stats.activeConnections = activeConnections.get();
            stats.totalConnections = totalConnections.get();
            stats.activeRequests = activeRequests.get();
            stats.totalRequests = totalRequests;
            stats.failedRequests = failedRequests;
            stats.failoverCount = failoverCount;
            stats.statusQueries = statusQueries.get();

            stats.startedAt = startedAt;
            stats.uptimeMs = Math.max(0, System.currentTimeMillis() - startedAt);
            stats.lastHeartbeatAt = lastHeartbeatAt;
            stats.lastHeartbeatDurationMs = lastHeartbeatDurationMs;
            stats.heartbeatCheckCount = heartbeatCheckCount;
            stats.lastRequestAt = lastRequestAt;
            stats.lastBalanceTimeMs = round2(lastBalanceTimeNs / 1_000_000.0);
            stats.avgBalanceTimeMs = totalRequests > 0
                    ? round2((totalBalanceTimeNs / 1_000_000.0) / totalRequests)
                    : 0.0;
            stats.minBalanceTimeMs = (totalRequests > 0 && minBalanceTimeNs != Long.MAX_VALUE)
                    ? round2(minBalanceTimeNs / 1_000_000.0)
                    : 0.0;
            stats.maxBalanceTimeMs = totalRequests > 0
                    ? round2(maxBalanceTimeNs / 1_000_000.0)
                    : 0.0;
            stats.lastRoutingTimeMs = round3(lastRoutingTimeNs / 1_000_000.0);
            stats.avgRoutingTimeMs = totalRequests > 0
                    ? round3((totalRoutingTimeNs / 1_000_000.0) / totalRequests)
                    : 0.0;

            stats.recentLogs = new ArrayList<>(recentLogs);
        }

        m.lbStats = stats;
        return m;
    }

    /** Cập nhật danh sách các máy Server từ giao diện và đồng bộ danh sách peers tới các NodeServer đang chạy. */
    private Message setNodes(List<NodeConfig> incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return Message.fail("Danh sách máy Server không được để trống");
        }
        List<NodeInfo> validated = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        int idx = 1;
        for (NodeConfig nc : incoming) {
            if (nc == null || nc.id == null || nc.id.isBlank() || nc.host == null || nc.host.isBlank()) {
                return Message.fail("ID và địa chỉ IP/Host của máy Server không được để trống");
            }
            if (nc.port < 1 || nc.port > 65535) {
                return Message.fail("Cổng không hợp lệ cho " + nc.id + ": " + nc.port);
            }
            String id = nc.id.trim();
            if (!seenIds.add(id)) {
                return Message.fail("Trùng ID Server: " + id);
            }
            int nodeIdx = nc.index > 0 ? nc.index : idx;
            String db = (nc.dbName == null || nc.dbName.isBlank())
                    ? "exam_lite_db_" + nodeIdx : nc.dbName.trim();
            validated.add(new NodeInfo(nodeIdx, id, nc.host.trim(), nc.port, db));
            idx++;
        }

        List<Backend> nextBackends = new ArrayList<>(validated.size());
        synchronized (statsLock) {
            long sumReq = 0;
            for (NodeInfo ni : validated) {
                Backend existing = null;
                for (Backend old : backends) {
                    if (old.node.id().equals(ni.id())
                            && old.node.host().equals(ni.host())
                            && old.node.port() == ni.port()) {
                        existing = old;
                        break;
                    }
                }
                if (existing != null) {
                    Backend updated = new Backend(ni);
                    updated.alive = existing.alive;
                    updated.requests = existing.requests;
                    updated.failovers = existing.failovers;
                    updated.totalResponseNs = existing.totalResponseNs;
                    updated.minResponseNs = existing.minResponseNs;
                    updated.maxResponseNs = existing.maxResponseNs;
                    updated.lastResponseNs = existing.lastResponseNs;
                    updated.lastRequestAt = existing.lastRequestAt;
                    updated.heartbeatLatencyMs = existing.heartbeatLatencyMs;
                    updated.lastHeartbeatAt = existing.lastHeartbeatAt;
                    updated.lastFailoverTo = existing.lastFailoverTo;
                    nextBackends.add(updated);
                } else {
                    nextBackends.add(new Backend(ni));
                }
                sumReq += nextBackends.get(nextBackends.size() - 1).requests;
            }
            backends.clear();
            backends.addAll(nextBackends);
            rrCursor = 0;
            totalRequests = sumReq;
        }

        heartbeatOnce();

        List<NodeConfig> peerPayload = new ArrayList<>(validated.size());
        for (NodeInfo ni : validated) {
            peerPayload.add(NodeConfig.fromNodeInfo(ni));
        }
        int synced = 0;
        int aliveCount = 0;
        for (Backend b : nextBackends) {
            if (!b.alive) {
                continue;
            }
            aliveCount++;
            try {
                Message sync = Message.request("UPDATE_PEERS");
                sync.internalKey = Config.authSecret();
                sync.nodes = peerPayload;
                Message resp = Net.request(b.node.host(), b.node.port(), sync);
                if (Boolean.TRUE.equals(resp.ok)) {
                    synced++;
                }
            } catch (IOException ignored) {
            }
        }

        Log.info("LB", "Đã cập nhật danh sách " + validated.size() + " máy Server (" + aliveCount
                + " đang chạy, đồng bộ peers tới " + synced + " máy)");
        Message res = status();
        res.info = "Đã áp dụng " + validated.size() + " máy Server (" + aliveCount
                + " đang chạy, đồng bộ peers tới " + synced + " server)";
        return res;
    }

    /** Kiểm tra kết nối TCP từ Load Balancer tới 1 máy Server cụ thể. */
    private Message checkNode(List<NodeConfig> nodes) {
        if (nodes == null || nodes.isEmpty() || nodes.get(0) == null) {
            return Message.fail("Thiếu thông tin máy Server cần kiểm tra");
        }
        NodeConfig nc = nodes.get(0);
        if (nc.host == null || nc.host.isBlank() || nc.port < 1 || nc.port > 65535) {
            return Message.fail("Địa chỉ IP/Host hoặc cổng không hợp lệ");
        }
        try {
            double ms = Net.pingLatencyMs(nc.host.trim(), nc.port);
            Message ok = Message.ok();
            ok.server = nc.id;
            ok.lbTimeMs = ms;
            ok.info = String.format(Locale.US, "Kết nối OK (%.2f ms)", ms);
            return ok;
        } catch (IOException e) {
            return Message.fail(e.getMessage() != null ? e.getMessage() : "Không kết nối được");
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
