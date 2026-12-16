package vn.edu.hau.exam.lite.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Gói tin dùng chung cho cả yêu cầu và phản hồi (1 gói = 1 dòng JSON kết thúc
 * bằng '\n').
 *
 * Yêu cầu : cmd (+ token / internalKey / question / id / replicated / ...)
 * Phản hồi: ok, error, server, info (+ user / token / question / questions /
 * attempt / attempts / cluster / lbStats / lbTimeMs / lbRoutingMs)
 *
 * Các lệnh (cmd):
 * - Hệ thống: PING, SYNC_ALL, UPDATE_PEERS, STATUS, RESET_STATS, SET_NODES, CHECK_NODE
 *   (STATUS, RESET_STATS, SET_NODES, CHECK_NODE chỉ Load Balancer hiểu)
 * - Đăng nhập: LOGIN
 * - Giáo viên: LIST, ADD, UPDATE, DELETE, ALL_ATTEMPTS
 * - Sinh viên: START_EXAM, SUBMIT_EXAM, MY_ATTEMPTS
 * - Nhân bản nội bộ: SAVE_ATTEMPT (replicated=true)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Message {
    // ----- phần yêu cầu -----
    public String cmd;
    public boolean replicated; // true = lệnh do server khác nhân bản sang, KHÔNG nhân bản tiếp
    public String internalKey; // khóa nội bộ khi server nhân bản sang server khác
    public String token; // token xác thực người dùng (gửi kèm sau khi LOGIN)
    public String username; // dùng cho LOGIN
    public String password; // dùng cho LOGIN
    public String id; // dùng cho DELETE
    public Question question; // dùng cho ADD / UPDATE
    public Integer questionCount; // dùng cho START_EXAM (số câu muốn làm)
    public List<ExamAnswer> answers; // dùng cho SUBMIT_EXAM
    public Integer durationSec; // dùng cho SUBMIT_EXAM (thời gian làm thực tế)
    public Attempt attempt; // dùng cho SAVE_ATTEMPT (nhân bản bài thi đã chấm)
    public List<NodeConfig> nodes; // dùng cho SET_NODES / UPDATE_PEERS / CHECK_NODE

    // ----- phần phản hồi -----
    public Boolean ok;
    public String error;
    public String server; // server nào đã xử lý
    public String info; // thông tin phụ (vd: kết quả nhân bản)
    public User user; // thông tin tài khoản sau LOGIN
    public List<Question> questions; // kết quả LIST / START_EXAM / SYNC_ALL
    public List<Attempt> attempts; // kết quả MY_ATTEMPTS / ALL_ATTEMPTS / SYNC_ALL
    public List<NodeStatus> cluster; // kết quả STATUS / RESET_STATS
    public LoadBalancerStats lbStats; // thuộc tính & thống kê thời gian của Load Balancer
    public Double lbTimeMs; // tổng thời gian cân bằng tải qua LB (ms)
    public Double lbRoutingMs; // thời gian LB chọn server / định tuyến (ms)
    public String lbServer; // định danh LB đã định tuyến gói tin

    public Message() {
    }

    public static Message request(String cmd) {
        Message m = new Message();
        m.cmd = cmd;
        return m;
    }

    public static Message ok() {
        Message m = new Message();
        m.ok = true;
        return m;
    }

    public static Message fail(String error) {
        Message m = new Message();
        m.ok = false;
        m.error = error;
        return m;
    }
}
