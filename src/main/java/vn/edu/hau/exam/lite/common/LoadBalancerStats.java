package vn.edu.hau.exam.lite.common;

import java.util.List;

/** Toàn bộ thuộc tính, thống kê thời gian cân bằng tải và nhật ký định tuyến của Load Balancer. */
public class LoadBalancerStats {
    // ----- Thuộc tính cấu hình & định danh -----
    public String lbId;
    public String host;
    public int port;
    public List<String> lanIps;
    public String algorithm;
    public int heartbeatIntervalMs;
    public int connectTimeoutMs;
    public int readTimeoutMs;

    // ----- Trạng thái cụm & con trỏ Round Robin -----
    public int totalServers;
    public int aliveServers;
    public int deadServers;
    public int nextPointer;
    public String nextServerId;
    public double expectedSharePercent;

    // ----- Lưu lượng & kết nối -----
    public int activeConnections;
    public long totalConnections;
    public int activeRequests;
    public long totalRequests;
    public long failedRequests;
    public long failoverCount;
    public long statusQueries;

    // ----- Thời gian cân bằng tải -----
    public long startedAt;
    public long uptimeMs;
    public long lastHeartbeatAt;
    public double lastHeartbeatDurationMs;
    public long heartbeatCheckCount;
    public long lastRequestAt;
    public double lastBalanceTimeMs;
    public double avgBalanceTimeMs;
    public double minBalanceTimeMs;
    public double maxBalanceTimeMs;
    public double lastRoutingTimeMs;
    public double avgRoutingTimeMs;

    // ----- Nhật ký điều phối gần đây -----
    public List<RouteEvent> recentLogs;

    public LoadBalancerStats() { }
}
