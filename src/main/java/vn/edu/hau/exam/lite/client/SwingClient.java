package vn.edu.hau.exam.lite.client;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeInfo;
import vn.edu.hau.exam.lite.common.NodeStatus;
import vn.edu.hau.exam.lite.common.User;

/**
 * Giao diện desktop chính (gắn với SwingClient.form):
 *  - Màn hình Đăng nhập (LOGIN)
 *  - Phân quyền tự động sau đăng nhập:
 *      + Giáo viên (TEACHER): Quản lý câu hỏi CRUD + Xem điểm toàn bộ sinh viên
 *      + Sinh viên (STUDENT): Trang làm bài thi (đếm ngược, nộp bài, chấm điểm) + Xem lịch sử điểm
 */
public class SwingClient extends JFrame {
    private static final String HOST = Config.get("lb.host");
    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_TEACHER = "TEACHER";
    private static final String CARD_STUDENT = "STUDENT";

    private JPanel rootPanel;
    private JPanel topPanel;
    private JPanel mainCards;
    private JPanel bottomPanel;
    private JComboBox<String> target;
    private JButton btnCluster;
    private JLabel userBadge;
    private JButton btnLogout;
    private JLabel status;

    private final List<Integer> ports = new ArrayList<>();
    private final LoginPanel loginPanel;
    private final TeacherPanel teacherPanel;
    private final StudentPanel studentPanel;

    private User currentUser;
    private String token;

    public SwingClient() {
        super("Hệ thống thi trắc nghiệm đa Server - Nhóm 11");
        $$$setupUI$$$();
        setContentPane(rootPanel);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        topPanel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(215, 220, 228)));
        bottomPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(215, 220, 228)));
        status.setBorder(BorderFactory.createEmptyBorder(5, 10, 6, 10));

        target.addItem("Load Balancer (cổng " + Config.getInt("lb.port") + ")");
        ports.add(Config.getInt("lb.port"));
        for (NodeInfo n : Config.nodes()) {
            target.addItem(n.id() + " (cổng " + n.port() + ")");
            ports.add(n.port());
        }
        target.addActionListener(e -> onTargetChanged());
        btnCluster.addActionListener(e -> showCluster());
        btnLogout.setVisible(false);
        btnLogout.addActionListener(e -> logout());

        loginPanel = new LoginPanel(this);
        teacherPanel = new TeacherPanel(this);
        studentPanel = new StudentPanel(this);
        mainCards.add(loginPanel, CARD_LOGIN);
        mainCards.add(teacherPanel, CARD_TEACHER);
        mainCards.add(studentPanel, CARD_STUDENT);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                studentPanel.cleanup();
            }
        });

        setPreferredSize(new Dimension(1040, 620));
        pack();
        setLocationRelativeTo(null);
        ((CardLayout) mainCards.getLayout()).show(mainCards, CARD_LOGIN);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SwingClient().setVisible(true));
    }

    // ------------------------------------------------------------------ điều hướng phiên đăng nhập
    public void onLoginSuccess(User user, String token) {
        this.currentUser = user;
        this.token = token;
        String roleText = user.isTeacher() ? "GIÁO VIÊN" : "SINH VIÊN";
        userBadge.setText(user.fullName + " [" + roleText + "]");
        userBadge.setForeground(user.isTeacher() ? new Color(18, 95, 175) : new Color(22, 130, 65));
        btnLogout.setVisible(true);

        CardLayout cards = (CardLayout) mainCards.getLayout();
        if (user.isTeacher()) {
            teacherPanel.loadInitial();
            cards.show(mainCards, CARD_TEACHER);
        } else {
            studentPanel.loadInitial();
            cards.show(mainCards, CARD_STUDENT);
        }
    }

    public void logout() {
        studentPanel.cleanup();
        this.currentUser = null;
        this.token = null;
        userBadge.setText("Chưa đăng nhập");
        userBadge.setForeground(Color.DARK_GRAY);
        btnLogout.setVisible(false);
        loginPanel.reset();
        ((CardLayout) mainCards.getLayout()).show(mainCards, CARD_LOGIN);
        status.setText("Đã đăng xuất");
    }

    private void onTargetChanged() {
        if (currentUser != null && currentUser.isTeacher()) {
            teacherPanel.reloadCurrent();
        }
    }

    public void showWarn(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Thông báo", JOptionPane.WARNING_MESSAGE);
    }

    // ------------------------------------------------------------------ gửi yêu cầu (chạy nền)
    public void send(Message req, Consumer<Message> onSuccess) {
        send(req, onSuccess, null);
    }

    public void send(Message req, Consumer<Message> onSuccess, Runnable onAlways) {
        int port = ports.get(Math.max(0, target.getSelectedIndex()));
        if (token != null) {
            req.token = token;
        }
        status.setText("Đang gửi " + req.cmd + " ...");
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                return Net.request(HOST, port, req);
            }

            @Override
            protected void done() {
                try {
                    Message r = get();
                    status.setText(req.cmd + ": " + (Boolean.TRUE.equals(r.ok) ? "thành công" : "thất bại")
                            + "  |  Server xử lý: " + r.server + (r.info != null ? "  |  " + r.info : ""));
                    if (Boolean.TRUE.equals(r.ok)) {
                        onSuccess.accept(r);
                    } else {
                        JOptionPane.showMessageDialog(SwingClient.this, r.error, "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    status.setText("Không kết nối được: " + c.getMessage());
                    JOptionPane.showMessageDialog(SwingClient.this,
                            "Không kết nối được tới server:\n" + c.getMessage(),
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                } finally {
                    if (onAlways != null) {
                        onAlways.run();
                    }
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------------ trạng thái cụm (luôn hỏi Load Balancer)
    private void showCluster() {
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                return Net.request(HOST, Config.getInt("lb.port"), Message.request("STATUS"));
            }

            @Override
            protected void done() {
                try {
                    StringBuilder sb = new StringBuilder();
                    for (NodeStatus n : get().cluster) {
                        sb.append(String.format("%-9s | cổng %d | %-9s | %d yêu cầu%n",
                                n.id, n.port, n.alive ? "ĐANG CHẠY" : "TẮT", n.requests));
                    }
                    JTextArea area = new JTextArea(sb.toString());
                    area.setEditable(false);
                    area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
                    JOptionPane.showMessageDialog(SwingClient.this, area, "Trạng thái cụm",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException | ExecutionException ex) {
                    JOptionPane.showMessageDialog(SwingClient.this, "Không kết nối được Load Balancer.",
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    // IntelliJ IDEA GUI Designer
    // >>> IMPORTANT!! <<<
    // DO NOT EDIT OR ADD ANY CODE HERE!
    private void $$$setupUI$$$() {
        rootPanel = new JPanel();
        rootPanel.setLayout(new BorderLayout(0, 0));
        topPanel = new JPanel();
        topPanel.setLayout(new BorderLayout(0, 0));
        rootPanel.add(topPanel, BorderLayout.NORTH);
        final JPanel panel1 = new JPanel();
        panel1.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        topPanel.add(panel1, BorderLayout.WEST);
        final JLabel label1 = new JLabel();
        label1.setText("Kết nối tới:");
        panel1.add(label1);
        target = new JComboBox<>();
        panel1.add(target);
        btnCluster = new JButton();
        btnCluster.setText("Trạng thái cụm");
        panel1.add(btnCluster);
        final JPanel panel2 = new JPanel();
        panel2.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        topPanel.add(panel2, BorderLayout.EAST);
        userBadge = new JLabel();
        userBadge.setFont(new Font(userBadge.getFont().getName(), Font.BOLD, userBadge.getFont().getSize()));
        userBadge.setText("Chưa đăng nhập");
        panel2.add(userBadge);
        btnLogout = new JButton();
        btnLogout.setText("Đăng xuất");
        panel2.add(btnLogout);
        mainCards = new JPanel();
        mainCards.setLayout(new CardLayout(0, 0));
        rootPanel.add(mainCards, BorderLayout.CENTER);
        bottomPanel = new JPanel();
        bottomPanel.setLayout(new BorderLayout(0, 0));
        rootPanel.add(bottomPanel, BorderLayout.SOUTH);
        status = new JLabel();
        status.setText("Sẵn sàng - Vui lòng đăng nhập");
        bottomPanel.add(status, BorderLayout.CENTER);
    }

    public JComponent $$$getRootComponent$$$() {
        return rootPanel;
    }
}
