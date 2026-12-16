package vn.edu.hau.exam.lite.common;

/** Bản ghi 1 lần Load Balancer điều phối yêu cầu tới backend server. */
public class RouteEvent {
    public long seq;
    public long timestamp;
    public String cmd;
    public String targetServer;
    public String targetAddress;
    public double routingTimeMs;   // thời gian chọn node / định tuyến nội bộ (ms)
    public double totalTimeMs;     // tổng thời gian cân bằng tải & nhận phản hồi (ms)
    public boolean failoverUsed;
    public boolean ok;
    public String note;

    public RouteEvent() { }
}
