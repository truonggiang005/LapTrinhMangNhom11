package vn.edu.hau.exam.lite.common;

/** Trạng thái và thống kê phân tải của 1 server do Load Balancer báo cáo. */
public class NodeStatus {
    public int index;
    public String id;
    public String host;
    public int port;
    public String dbName;
    public boolean alive;
    public boolean nextInQueue;
    public long requests;              // số yêu cầu LB đã chuyển cho server này
    public double sharePercent;        // tỷ lệ % phân chia thực tế (0..100)
    public double expectedSharePercent;// tỷ lệ % kỳ vọng theo Round Robin
    public long failovers;             // số lần lỗi kết nối phải chuyển sang server khác
    public double avgResponseMs;       // thời gian phản hồi trung bình (ms)
    public double lastResponseMs;      // thời gian phản hồi gần nhất (ms)
    public double minResponseMs;       // thời gian phản hồi nhỏ nhất (ms)
    public double maxResponseMs;       // thời gian phản hồi lớn nhất (ms)
    public double heartbeatLatencyMs;  // độ trễ PING heartbeat gần nhất (ms)
    public long lastRequestAt;         // thời điểm nhận request gần nhất (epoch ms)
    public long lastHeartbeatAt;       // thời điểm kiểm tra heartbeat gần nhất (epoch ms)
    public String redirectedTo;        // ID server nhận thay khi server này tắt (vd: SERVER_3)
    public String transferStatus;      // hiển thị trạng thái chuyển tải sang server nào / nhận thay từ ai
    public String role;                // vai trò đảm nhiệm của server trong cụm

    public NodeStatus() { }

    public NodeStatus(String id, int port, boolean alive, long requests) {
        this.id = id;
        this.port = port;
        this.alive = alive;
        this.requests = requests;
    }
}
