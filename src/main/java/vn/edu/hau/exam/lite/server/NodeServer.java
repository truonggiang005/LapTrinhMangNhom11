package vn.edu.hau.exam.lite.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.AttemptDetail;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.ExamAnswer;
import vn.edu.hau.exam.lite.common.Json;
import vn.edu.hau.exam.lite.common.Log;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeConfig;
import vn.edu.hau.exam.lite.common.NodeInfo;
import vn.edu.hau.exam.lite.common.Question;
import vn.edu.hau.exam.lite.common.TokenUtil;
import vn.edu.hau.exam.lite.common.User;

/**
 * Server nghiệp vụ: nhận yêu cầu qua TCP Socket, kiểm tra đăng nhập & phân
 * quyền (Giáo viên / Sinh viên),
 * xử lý CRUD câu hỏi, tổ chức làm bài & chấm điểm, và nhân bản dữ liệu sang 3
 * server còn lại.
 */
public class NodeServer {
    private final NodeInfo self;
    private volatile List<NodeInfo> peers = new ArrayList<>();
    private final Db db;
    private final QuestionDao questionDao;
    private final UserDao userDao;
    private final AttemptDao attemptDao;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public NodeServer(int index) {
        this.self = Config.node(index);
        for (NodeInfo n : Config.nodes()) {
            if (n.index() != index) {
                peers.add(n);
            }
        }
        this.db = new Db(self);
        this.questionDao = new QuestionDao(db);
        this.userDao = new UserDao(db);
        this.attemptDao = new AttemptDao(db);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.out.println("Cách dùng: NodeServer <số thứ tự server 1..4>");
            return;
        }
        new NodeServer(Integer.parseInt(args[0])).start();
    }

    public void start() throws Exception {
        db.initSchema();
        Log.info(self.id(), "CSDL sẵn sàng: " + self.dbName());
        catchUp();
        try (ServerSocket ss = new ServerSocket(self.port())) {
            Log.info(self.id(), "Đang lắng nghe cổng " + self.port());
            while (true) {
                Socket s = ss.accept();
                pool.submit(() -> serve(s));
            }
        }
    }

    /**
     * Lúc mới bật: lấy dữ liệu câu hỏi & bài thi từ 1 server đang chạy để đồng bộ
     * lại.
     */
    private void catchUp() {
        for (NodeInfo p : peers) {
            try {
                Message req = Message.request("SYNC_ALL");
                req.internalKey = Config.authSecret();
                Message r = Net.request(p.host(), p.port(), req);
                if (Boolean.TRUE.equals(r.ok)) {
                    if (r.questions != null) {
                        questionDao.replaceAll(r.questions);
                    }
                    if (r.attempts != null) {
                        attemptDao.replaceAll(r.attempts);
                    }
                    Log.info(self.id(), "Đã bắt kịp dữ liệu từ " + p.id()
                            + " (" + (r.questions == null ? 0 : r.questions.size()) + " câu hỏi, "
                            + (r.attempts == null ? 0 : r.attempts.size()) + " bài làm)");
                    return;
                }
            } catch (Exception e) {
                // server này chưa chạy -> thử server kế tiếp
            }
        }
        Log.info(self.id(), "Không có server nào đang chạy để bắt kịp, dùng dữ liệu hiện có.");
    }

    // ------------------------------------------------------------------ xử lý kết
    // nối
    private void serve(Socket s) {
        String remoteIp = s.getInetAddress() != null ? s.getInetAddress().getHostAddress() : "unknown";
        try (s;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter out = new BufferedWriter(
                        new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                Message resp;
                try {
                    Message req = Json.parse(line);
                    boolean showLog = !"PING".equals(req.cmd);
                    if (showLog) {
                        Log.info(self.id(), ">>> NHẬN REQUEST " + req.cmd
                                + (req.replicated ? " [NHÂN BẢN]" : " từ " + describeCaller(req, remoteIp))
                                + " (cổng " + self.port() + ")");
                    }
                    resp = handle(req);
                    if (showLog) {
                        Log.info(self.id(), "<<< XỬ LÝ XONG " + req.cmd
                                + (req.replicated ? " [NHÂN BẢN]" : "")
                                + " -> " + (Boolean.TRUE.equals(resp.ok) ? "OK" : "LỖI: " + resp.error));
                    }
                } catch (Exception e) {
                    resp = Message.fail("Lỗi xử lý: " + e.getMessage());
                }
                resp.server = self.id();
                out.write(Json.toLine(resp));
                out.write('\n');
                out.flush();
            }
        } catch (IOException ignored) {
            // client ngắt kết nối
        }
    }

    private String describeCaller(Message req, String remoteIp) {
        if (!isBlank(req.username)) {
            return "user=" + req.username + " (" + remoteIp + ")";
        }
        TokenUtil.Claims claims = TokenUtil.verify(req.token, Config.authSecret());
        if (claims != null) {
            return "user=" + claims.username() + " (" + remoteIp + ")";
        }
        return remoteIp;
    }

    private Message handle(Message req) throws Exception {
        String cmd = req.cmd == null ? "" : req.cmd;
        if ("PING".equals(cmd)) {
            return Message.ok();
        }
        if ("LOGIN".equals(cmd)) {
            return login(req);
        }
        if ("SYNC_ALL".equals(cmd)) {
            if (!Config.authSecret().equals(req.internalKey)) {
                return Message.fail("Không có quyền đồng bộ nội bộ");
            }
            Message r = Message.ok();
            r.questions = questionDao.findAll();
            r.attempts = attemptDao.findAll();
            return r;
        }
        if ("UPDATE_PEERS".equals(cmd)) {
            if (!Config.authSecret().equals(req.internalKey)) {
                return Message.fail("Không có quyền cập nhật danh sách máy ngang hàng");
            }
            updatePeers(req.nodes);
            return Message.ok();
        }
        if (req.replicated) {
            if (!Config.authSecret().equals(req.internalKey)) {
                return Message.fail("Khóa nhân bản nội bộ không hợp lệ");
            }
            return handleReplicated(cmd, req);
        }

        // Các lệnh nghiệp vụ đều yêu cầu token đăng nhập hợp lệ
        User caller = authenticateToken(req.token);
        if (caller == null) {
            return Message.fail("Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.");
        }

        return switch (cmd) {
            case "LIST", "ADD", "UPDATE", "DELETE", "ALL_ATTEMPTS" -> {
                if (!caller.isTeacher()) {
                    yield Message.fail("Không có quyền thực hiện chức năng này (chỉ dành cho Giáo viên)");
                }
                yield handleTeacher(cmd, req);
            }
            case "START_EXAM", "SUBMIT_EXAM", "MY_ATTEMPTS" -> {
                if (!caller.isStudent()) {
                    yield Message.fail("Không có quyền thực hiện chức năng này (chỉ dành cho Sinh viên)");
                }
                yield handleStudent(cmd, req, caller);
            }
            default -> Message.fail("Lệnh không hợp lệ: " + cmd);
        };
    }

    private Message handleReplicated(String cmd, Message req) throws Exception {
        return switch (cmd) {
            case "ADD" -> add(req);
            case "UPDATE" -> update(req);
            case "DELETE" -> delete(req);
            case "SAVE_ATTEMPT" -> {
                if (req.attempt == null || isBlank(req.attempt.id)) {
                    yield Message.fail("Thiếu dữ liệu bài làm để nhân bản");
                }
                attemptDao.upsert(req.attempt);
                yield Message.ok();
            }
            default -> Message.fail("Lệnh nhân bản không hợp lệ: " + cmd);
        };
    }

    private Message handleTeacher(String cmd, Message req) throws Exception {
        return switch (cmd) {
            case "LIST" -> {
                Message r = Message.ok();
                r.questions = questionDao.findAll();
                yield r;
            }
            case "ADD" -> add(req);
            case "UPDATE" -> update(req);
            case "DELETE" -> delete(req);
            case "ALL_ATTEMPTS" -> {
                Message r = Message.ok();
                r.attempts = attemptDao.findAll();
                yield r;
            }
            default -> Message.fail("Lệnh không hợp lệ: " + cmd);
        };
    }

    private Message handleStudent(String cmd, Message req, User student) throws Exception {
        return switch (cmd) {
            case "START_EXAM" -> startExam(req);
            case "SUBMIT_EXAM" -> submitExam(req, student);
            case "MY_ATTEMPTS" -> {
                Message r = Message.ok();
                r.attempts = attemptDao.findByUsername(student.username);
                yield r;
            }
            default -> Message.fail("Lệnh không hợp lệ: " + cmd);
        };
    }

    // ------------------------------------------------------------------ xác thực
    private Message login(Message req) throws SQLException {
        if (isBlank(req.username) || isBlank(req.password)) {
            return Message.fail("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu");
        }
        User u = userDao.authenticate(req.username, req.password);
        if (u == null) {
            return Message.fail("Sai tên đăng nhập hoặc mật khẩu");
        }
        Message r = Message.ok();
        r.user = u;
        r.token = TokenUtil.issue(u, Config.authSecret());
        return r;
    }

    private User authenticateToken(String token) throws SQLException {
        TokenUtil.Claims claims = TokenUtil.verify(token, Config.authSecret());
        if (claims == null) {
            return null;
        }
        User u = userDao.findByUsername(claims.username());
        if (u == null || !claims.role().equals(u.role)) {
            return null;
        }
        return u;
    }

    private static final int FIXED_EXAM_QUESTION_COUNT = 40;

    // ------------------------------------------------------------------ làm bài &
    // chấm điểm (Sinh viên)
    private Message startExam(Message req) throws SQLException {
        List<Question> all = questionDao.findAll();
        if (all.isEmpty()) {
            return Message.fail("Ngân hàng câu hỏi đang trống. Vui lòng chờ giáo viên thêm câu hỏi.");
        }
        Collections.shuffle(all);
        int limit = Math.min(FIXED_EXAM_QUESTION_COUNT, all.size());
        List<Question> exam = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            Question src = all.get(i);
            Question q = new Question();
            q.id = src.id;
            q.content = src.content;
            q.optionA = src.optionA;
            q.optionB = src.optionB;
            q.optionC = src.optionC;
            q.optionD = src.optionD;
            q.createdAt = src.createdAt;
            // Không gửi đáp án đúng về client khi đang làm bài
            exam.add(q);
        }
        Message r = Message.ok();
        r.questions = exam;
        return r;
    }

    private Message submitExam(Message req, User student) throws SQLException {
        if (req.answers == null || req.answers.isEmpty()) {
            return Message.fail("Bài làm không có câu hỏi nào");
        }
        Map<String, Question> bank = new HashMap<>();
        for (Question q : questionDao.findAll()) {
            bank.put(q.id, q);
        }

        // Loại bỏ trùng lặp questionId nếu client gửi trùng
        Map<String, String> uniqueAnswers = new LinkedHashMap<>();
        for (ExamAnswer ans : req.answers) {
            if (ans != null && !isBlank(ans.questionId)) {
                String c = ans.chosen == null ? "" : ans.chosen.trim().toUpperCase();
                if (!c.matches("[ABCD]")) {
                    c = "";
                }
                uniqueAnswers.put(ans.questionId, c);
            }
        }

        List<AttemptDetail> details = new ArrayList<>();
        int correctCnt = 0;
        for (Map.Entry<String, String> e : uniqueAnswers.entrySet()) {
            Question q = bank.get(e.getKey());
            if (q == null) {
                continue;
            }
            boolean right = q.correct.equals(e.getValue());
            if (right) {
                correctCnt++;
            }
            details.add(new AttemptDetail(q.id, q.content, e.getValue(), q.correct, right));
        }

        if (details.isEmpty()) {
            return Message.fail("Không tìm thấy câu hỏi hợp lệ trong ngân hàng để chấm bài");
        }

        Attempt attempt = new Attempt();
        attempt.id = UUID.randomUUID().toString();
        attempt.username = student.username;
        attempt.fullName = student.fullName;
        attempt.correctCount = correctCnt;
        attempt.totalCount = details.size();
        attempt.score = Math.round((correctCnt * 1000.0) / details.size()) / 100.0;
        attempt.durationSec = Math.max(0, req.durationSec == null ? 0 : req.durationSec);
        attempt.submittedAt = System.currentTimeMillis();
        attempt.details = details;

        attemptDao.upsert(attempt);
        Message rep = Message.request("SAVE_ATTEMPT");
        rep.attempt = attempt;

        Message r = Message.ok();
        r.attempt = attempt;
        r.info = replicate(rep);
        return r;
    }

    // ------------------------------------------------------------------ CRUD câu
    // hỏi (Giáo viên)
    private Message add(Message req) throws Exception {
        Question q = req.question;
        String err = validate(q);
        if (err != null) {
            return Message.fail(err);
        }
        if (!req.replicated) {
            q.id = UUID.randomUUID().toString();
            q.createdAt = System.currentTimeMillis();
        }
        questionDao.upsert(q);
        Message r = Message.ok();
        r.question = q;
        if (!req.replicated) {
            Message rep = Message.request("ADD");
            rep.question = q;
            r.info = replicate(rep);
        }
        return r;
    }

    private Message update(Message req) throws Exception {
        Question q = req.question;
        String err = validate(q);
        if (err != null) {
            return Message.fail(err);
        }
        if (isBlank(q.id)) {
            return Message.fail("Thiếu id câu hỏi");
        }
        if (!req.replicated) {
            Question old = questionDao.findById(q.id);
            if (old == null) {
                return Message.fail("Không tìm thấy câu hỏi cần sửa");
            }
            q.createdAt = old.createdAt;
        }
        questionDao.upsert(q);
        Message r = Message.ok();
        r.question = q;
        if (!req.replicated) {
            Message rep = Message.request("UPDATE");
            rep.question = q;
            r.info = replicate(rep);
        }
        return r;
    }

    private Message delete(Message req) throws Exception {
        if (isBlank(req.id)) {
            return Message.fail("Thiếu id câu hỏi");
        }
        int n = questionDao.delete(req.id);
        if (!req.replicated && n == 0) {
            return Message.fail("Không tìm thấy câu hỏi cần xóa");
        }
        Message r = Message.ok();
        if (!req.replicated) {
            Message rep = Message.request("DELETE");
            rep.id = req.id;
            r.info = replicate(rep);
        }
        return r;
    }

    private static String validate(Question q) {
        if (q == null) {
            return "Thiếu dữ liệu câu hỏi";
        }
        if (isBlank(q.content) || isBlank(q.optionA) || isBlank(q.optionB) || isBlank(q.optionC)
                || isBlank(q.optionD)) {
            return "Nội dung câu hỏi và 4 đáp án không được để trống";
        }
        if (q.correct == null || !q.correct.matches("[ABCD]")) {
            return "Đáp án đúng phải là A, B, C hoặc D";
        }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private void updatePeers(List<NodeConfig> nodes) {
        if (nodes == null) {
            return;
        }
        List<NodeInfo> nextPeers = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (NodeConfig nc : nodes) {
            if (nc == null || nc.id == null || nc.id.isBlank() || nc.host == null || nc.host.isBlank() || nc.port <= 0) {
                continue;
            }
            if (!self.id().equals(nc.id.trim())) {
                NodeInfo ni = new NodeInfo(nc.index, nc.id.trim(), nc.host.trim(), nc.port,
                        nc.dbName == null ? "" : nc.dbName.trim());
                nextPeers.add(ni);
                labels.add(ni.id() + "(" + ni.host() + ":" + ni.port() + ")");
            }
        }
        this.peers = Collections.unmodifiableList(nextPeers);
        Log.info(self.id(), "Đã cập nhật danh sách máy nhân bản (peers): "
                + (labels.isEmpty() ? "(không có)" : String.join(", ", labels)));
    }

    // ------------------------------------------------------------------ nhân bản
    // sang server khác
    private String replicate(Message m) {
        m.replicated = true;
        m.internalKey = Config.authSecret();
        List<NodeInfo> peerSnapshot = this.peers;
        int success = 0;
        List<String> failed = new ArrayList<>();
        for (NodeInfo p : peerSnapshot) {
            try {
                Message r = Net.request(p.host(), p.port(), m);
                if (Boolean.TRUE.equals(r.ok)) {
                    success++;
                } else {
                    failed.add(p.id());
                }
            } catch (IOException e) {
                failed.add(p.id());
            }
        }
        String info = "Đã nhân bản tới " + success + "/" + peerSnapshot.size() + " server khác";
        if (!failed.isEmpty()) {
            info += " (không phản hồi: " + String.join(", ", failed) + ")";
        }
        Log.info(self.id(), info);
        return info;
    }
}
