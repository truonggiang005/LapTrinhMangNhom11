package vn.edu.hau.exam.lite.common;

/** Trạng thái 1 server do Load Balancer báo cáo. */
public class NodeStatus {
    public String id;
    public int port;
    public boolean alive;
    public long requests;   // số yêu cầu LB đã chuyển cho server này

    public NodeStatus() { }

    public NodeStatus(String id, int port, boolean alive, long requests) {
        this.id = id;
        this.port = port;
        this.alive = alive;
        this.requests = requests;
    }
}
