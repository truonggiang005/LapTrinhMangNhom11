package vn.edu.hau.exam.lite.common;

/** Cấu hình kết nối của 1 máy Server dùng để truyền/nhận qua JSON giữa UI, Load Balancer và các Node. */
public class NodeConfig {
    public int index;
    public String id;
    public String host;
    public int port;
    public String dbName;

    public NodeConfig() { }

    public NodeConfig(int index, String id, String host, int port, String dbName) {
        this.index = index;
        this.id = id;
        this.host = host;
        this.port = port;
        this.dbName = dbName;
    }

    public static NodeConfig fromNodeInfo(NodeInfo n) {
        return new NodeConfig(n.index(), n.id(), n.host(), n.port(), n.dbName());
    }

    public NodeInfo toNodeInfo() {
        return new NodeInfo(index, id, host, port, dbName);
    }
}
