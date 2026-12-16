package vn.edu.hau.exam.lite.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.ExamAnswer;
import vn.edu.hau.exam.lite.common.LoadBalancerStats;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeStatus;
import vn.edu.hau.exam.lite.common.Question;
import vn.edu.hau.exam.lite.common.User;

/** Client dòng lệnh hỗ trợ đăng nhập & phân quyền Giáo viên / Sinh viên. */
public class ConsoleClient {
    private static String host = Config.get("lb.host");
    private static int port = Config.getInt("lb.port");
    private static String token;
    private static User user;

    public static void main(String[] args) {
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        Scanner sc = new Scanner(System.in, "UTF-8");
        System.out.println("Kết nối tới " + host + ":" + port);
        if (!loginLoop(sc)) {
            return;
        }
        if (user.isTeacher()) {
            teacherLoop(sc);
        } else {
            studentLoop(sc);
        }
    }

    private static boolean loginLoop(Scanner sc) {
        System.out.println("Tài khoản mẫu (mật khẩu 123456): gv1 (Giáo viên), sv1 / sv2 (Sinh viên)");
        while (true) {
            System.out.print("Tên đăng nhập (để trống để thoát): ");
            if (!sc.hasNextLine()) return false;
            String u = sc.nextLine().trim();
            if (u.isEmpty()) return false;
            System.out.print("Mật khẩu: ");
            if (!sc.hasNextLine()) return false;
            String p = sc.nextLine();
            try {
                Message req = Message.request("LOGIN");
                req.username = u;
                req.password = p;
                Message r = Net.request(host, port, req);
                if (Boolean.TRUE.equals(r.ok)) {
                    user = r.user;
                    token = r.token;
                    System.out.println("Đăng nhập thành công: " + user.fullName + " [" + user.role + "] (server: " + r.server + ")");
                    return true;
                }
                System.out.println("LỖI: " + r.error);
            } catch (Exception e) {
                System.out.println("Không kết nối được: " + e.getMessage());
            }
        }
    }

    private static void teacherLoop(Scanner sc) {
        while (true) {
            System.out.println("\n[GIÁO VIÊN] 1.Danh sách câu hỏi  2.Thêm  3.Sửa  4.Xóa  5.Điểm sinh viên  6.Trạng thái cụm  0.Thoát");
            System.out.print("Chọn: ");
            if (!sc.hasNextLine()) return;
            String c = sc.nextLine().trim();
            try {
                switch (c) {
                    case "1" -> listQuestions();
                    case "2" -> sendWithToken(Message.request("ADD"), form(sc));
                    case "3" -> {
                        System.out.print("Nhập id câu hỏi cần sửa: ");
                        String id = sc.nextLine().trim();
                        Question q = form(sc);
                        q.id = id;
                        sendWithToken(Message.request("UPDATE"), q);
                    }
                    case "4" -> {
                        System.out.print("Nhập id câu hỏi cần xóa: ");
                        Message m = authed("DELETE");
                        m.id = sc.nextLine().trim();
                        print(Net.request(host, port, m));
                    }
                    case "5" -> printAttempts(Net.request(host, port, authed("ALL_ATTEMPTS")));
                    case "6" -> status();
                    case "0" -> { return; }
                    default -> System.out.println("Lựa chọn không hợp lệ");
                }
            } catch (Exception e) {
                System.out.println("Không kết nối được: " + e.getMessage());
            }
        }
    }

    private static void studentLoop(Scanner sc) {
        while (true) {
            System.out.println("\n[SINH VIÊN] 1.Làm bài thi  2.Lịch sử làm bài  3.Trạng thái cụm  0.Thoát");
            System.out.print("Chọn: ");
            if (!sc.hasNextLine()) return;
            String c = sc.nextLine().trim();
            try {
                switch (c) {
                    case "1" -> takeExam(sc);
                    case "2" -> printAttempts(Net.request(host, port, authed("MY_ATTEMPTS")));
                    case "3" -> status();
                    case "0" -> { return; }
                    default -> System.out.println("Lựa chọn không hợp lệ");
                }
            } catch (Exception e) {
                System.out.println("Không kết nối được: " + e.getMessage());
            }
        }
    }

    private static void takeExam(Scanner sc) throws Exception {
        System.out.println("Bài thi cố định: 40 câu - 45 phút");
        Message start = authed("START_EXAM");
        start.questionCount = 40;
        Message r = Net.request(host, port, start);
        print(r);
        if (!Boolean.TRUE.equals(r.ok) || r.questions == null) {
            return;
        }
        long t0 = System.currentTimeMillis();
        List<ExamAnswer> answers = new ArrayList<>();
        for (int i = 0; i < r.questions.size(); i++) {
            Question q = r.questions.get(i);
            System.out.printf("%nCâu %d: %s%n  A.%s%n  B.%s%n  C.%s%n  D.%s%nTrả lời (A/B/C/D): ",
                    i + 1, q.content, q.optionA, q.optionB, q.optionC, q.optionD);
            String ans = sc.hasNextLine() ? sc.nextLine().trim().toUpperCase() : "";
            answers.add(new ExamAnswer(q.id, ans));
        }
        Message sub = authed("SUBMIT_EXAM");
        sub.answers = answers;
        sub.durationSec = (int) ((System.currentTimeMillis() - t0) / 1000);
        Message res = Net.request(host, port, sub);
        print(res);
        if (Boolean.TRUE.equals(res.ok) && res.attempt != null) {
            Attempt a = res.attempt;
            System.out.printf("Điểm của bạn: %.2f/10 (%d/%d câu đúng)%n",
                    a.score, a.correctCount, a.totalCount);
        }
    }

    private static Message authed(String cmd) {
        Message m = Message.request(cmd);
        m.token = token;
        return m;
    }

    private static Question form(Scanner sc) {
        Question q = new Question();
        System.out.print("Nội dung: ");   q.content = sc.nextLine();
        System.out.print("Đáp án A: ");    q.optionA = sc.nextLine();
        System.out.print("Đáp án B: ");    q.optionB = sc.nextLine();
        System.out.print("Đáp án C: ");    q.optionC = sc.nextLine();
        System.out.print("Đáp án D: ");    q.optionD = sc.nextLine();
        System.out.print("Đáp án đúng (A/B/C/D): ");
        q.correct = sc.nextLine().trim().toUpperCase();
        return q;
    }

    private static void sendWithToken(Message m, Question q) throws Exception {
        m.token = token;
        m.question = q;
        print(Net.request(host, port, m));
    }

    private static void listQuestions() throws Exception {
        Message r = Net.request(host, port, authed("LIST"));
        print(r);
        if (r.questions != null) {
            for (int i = 0; i < r.questions.size(); i++) {
                Question q = r.questions.get(i);
                System.out.printf("%d. [%s] %s%n   A.%s  B.%s  C.%s  D.%s  => %s%n",
                        i + 1, q.id, q.content, q.optionA, q.optionB, q.optionC, q.optionD, q.correct);
            }
        }
    }

    private static void printAttempts(Message r) {
        print(r);
        if (r.attempts == null) return;
        for (int i = 0; i < r.attempts.size(); i++) {
            Attempt a = r.attempts.get(i);
            System.out.printf("%d. %s (%s) | %.2f/10 | %d/%d đúng | %s | %s%n",
                    i + 1, a.fullName, a.username, a.score, a.correctCount, a.totalCount,
                    AttemptViewHelper.formatDuration(a.durationSec), AttemptViewHelper.formatTime(a.submittedAt));
        }
    }

    private static void status() throws Exception {
        Message r = Net.request(Config.get("lb.host"), Config.getInt("lb.port"), Message.request("STATUS"));
        LoadBalancerStats st = r.lbStats;
        if (st != null) {
            System.out.printf(Locale.US,
                    "=== LOAD BALANCER %s:%d | Thuật toán: %s ===%n"
                            + "Cụm: %d/%d chạy | Tiếp theo: %s | Heartbeat: %dms (gần nhất: %.2fms) | Uptime: %ds%n"
                            + "Thời gian LB: gần nhất %.2fms | TB %.2fms | Min %.2fms | Max %.2fms | Tổng: %d req (lỗi %d, failover %d)%n",
                    st.host, st.port, st.algorithm,
                    st.aliveServers, st.totalServers, st.nextServerId, st.heartbeatIntervalMs, st.lastHeartbeatDurationMs,
                    st.uptimeMs / 1000,
                    st.lastBalanceTimeMs, st.avgBalanceTimeMs, st.minBalanceTimeMs, st.maxBalanceTimeMs,
                    st.totalRequests, st.failedRequests, st.failoverCount);
        }
        for (NodeStatus n : r.cluster) {
            System.out.printf(Locale.US,
                    "%-9s | cổng %d | %-9s | %4d yêu cầu | %6.2f%% (kỳ vọng %5.2f%%) | %s | %s%n",
                    n.id, n.port, n.alive ? "ĐANG CHẠY" : "TẮT",
                    n.requests, n.sharePercent, n.expectedSharePercent,
                    n.transferStatus != null ? n.transferStatus : "-",
                    n.role != null ? n.role : "-");
        }
    }

    private static void print(Message r) {
        if (Boolean.TRUE.equals(r.ok)) {
            System.out.println("OK  (server xử lý: " + r.server + ")" + (r.info != null ? " - " + r.info : ""));
        } else {
            System.out.println("LỖI: " + r.error + " (server: " + r.server + ")");
        }
    }
}
