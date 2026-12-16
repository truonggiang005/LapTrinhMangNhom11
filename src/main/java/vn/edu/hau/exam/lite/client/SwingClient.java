package vn.edu.hau.exam.lite.client;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.LoadBalancerStats;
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
    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_TEACHER = "TEACHER";
    private static final String CARD_STUDENT = "STUDENT";

    private record Endpoint(String label, String host, int port) { }

    private JPanel rootPanel;
    private JPanel topPanel;
    private JPanel mainCards;
    private JPanel bottomPanel;
    private JComboBox<String> target;
    private JButton btnCluster;
    private JLabel userBadge;
    private JButton btnLogout;
    private JLabel status;

    private volatile String lbHost = Config.get("lb.host");
    private volatile int lbPort = Config.getInt("lb.port");
    private final List<Endpoint> endpoints = new ArrayList<>();
    private boolean updatingTargets = false;

    private final JTabbedPane mainTabs = new JTabbedPane();
    private final JButton btnMultiMachine = new JButton("Kết nối nhiều máy");
    private final LoadBalancerPanel lbMonitorPanel = new LoadBalancerPanel(true, () -> lbHost, () -> lbPort);
    private final MultiMachinePanel multiMachinePanel;
    private final JLabel lbQuickLabel = new JLabel("LB: đang kiểm tra...");
    private final AtomicBoolean quickRefreshing = new AtomicBoolean(false);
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

        lbQuickLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 6, 12));
        lbQuickLabel.setForeground(new Color(18, 95, 175));
        lbQuickLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lbQuickLabel.setToolTipText("Nhấn để mở màn hình Giám sát Load Balancer");
        lbQuickLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openLbMonitor();
            }
        });
        bottomPanel.add(lbQuickLabel, BorderLayout.EAST);

        multiMachinePanel = new MultiMachinePanel(
                () -> lbHost,
                () -> lbPort,
                this::getSelectedTargetText,
                this::setLbEndpoint,
                this::onClusterUpdated);
        lbMonitorPanel.setOnStatusListener(this::onClusterUpdated);

        if (btnCluster.getParent() != null) {
            btnCluster.getParent().add(btnMultiMachine);
        }
        btnMultiMachine.addActionListener(e -> openMultiMachine());

        initDefaultEndpoints();
        target.addActionListener(e -> onTargetChanged());
        btnCluster.addActionListener(e -> openLbMonitor());
        btnLogout.setVisible(false);
        btnLogout.addActionListener(e -> logout());

        loginPanel = new LoginPanel(this);
        teacherPanel = new TeacherPanel(this);
        studentPanel = new StudentPanel(this);
        mainCards.add(loginPanel, CARD_LOGIN);
        mainCards.add(teacherPanel, CARD_TEACHER);
        mainCards.add(studentPanel, CARD_STUDENT);

        rootPanel.remove(mainCards);
        mainTabs.addTab("Hệ thống thi", mainCards);
        mainTabs.addTab("Giám sát Load Balancer", lbMonitorPanel);
        mainTabs.addTab("Kết nối nhiều máy", multiMachinePanel);
        mainTabs.addChangeListener(e -> {
            int idx = mainTabs.getSelectedIndex();
            lbMonitorPanel.setActive(idx == 1);
            multiMachinePanel.setActive(idx == 2);
        });
        rootPanel.add(mainTabs, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                studentPanel.cleanup();
                lbMonitorPanel.cleanup();
                multiMachinePanel.cleanup();
            }
        });

        setPreferredSize(new Dimension(1140, 720));
        setMinimumSize(new Dimension(960, 600));
        pack();
        setLocationRelativeTo(null);
        ((CardLayout) mainCards.getLayout()).show(mainCards, CARD_LOGIN);
        multiMachinePanel.restoreSavedLbEndpointIfPresent();
        refreshQuickLbSummary();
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
        mainTabs.setSelectedIndex(0);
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
        if (updatingTargets) {
            return;
        }
        if (currentUser != null && currentUser.isTeacher()) {
            teacherPanel.reloadCurrent();
        }
        multiMachinePanel.repaint();
    }

    private String getSelectedTargetText() {
        Object sel = target.getSelectedItem();
        return sel == null ? "" : sel.toString();
    }

    private void initDefaultEndpoints() {
        List<Endpoint> list = new ArrayList<>();
        list.add(new Endpoint("Load Balancer (" + lbHost + ":" + lbPort + ")", lbHost, lbPort));
        for (NodeInfo n : Config.nodes()) {
            list.add(new Endpoint(n.id() + " (" + n.host() + ":" + n.port() + ")", n.host(), n.port()));
        }
        applyEndpoints(list);
    }

    private void applyEndpoints(List<Endpoint> nextList) {
        if (nextList.equals(endpoints)) {
            return;
        }
        int prevIdx = target.getSelectedIndex();
        String prevLabel = getSelectedTargetText();
        updatingTargets = true;
        try {
            endpoints.clear();
            endpoints.addAll(nextList);
            target.removeAllItems();
            int matchIdx = 0;
            for (int i = 0; i < endpoints.size(); i++) {
                Endpoint ep = endpoints.get(i);
                target.addItem(ep.label());
                if (prevIdx == 0 && i == 0) {
                    matchIdx = 0;
                } else if (!prevLabel.isEmpty() && ep.label().startsWith(prevLabel.split(" ")[0] + " ")) {
                    matchIdx = i;
                }
            }
            if (!endpoints.isEmpty()) {
                target.setSelectedIndex(matchIdx);
            }
        } finally {
            updatingTargets = false;
        }
    }

    private void setLbEndpoint(String host, int port) {
        this.lbHost = host;
        this.lbPort = port;
        multiMachinePanel.syncLbEndpointFields(host, port);
        List<Endpoint> next = new ArrayList<>(endpoints.size());
        next.add(new Endpoint("Load Balancer (" + host + ":" + port + ")", host, port));
        for (int i = 1; i < endpoints.size(); i++) {
            next.add(endpoints.get(i));
        }
        applyEndpoints(next);
        refreshQuickLbSummary();
        if (mainTabs.getSelectedIndex() == 1) {
            lbMonitorPanel.refresh(false);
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
        Endpoint ep = endpoints.isEmpty()
                ? new Endpoint("Load Balancer", lbHost, lbPort)
                : endpoints.get(Math.max(0, target.getSelectedIndex()));
        if (token != null) {
            req.token = token;
        }
        status.setText("Đang gửi " + req.cmd + " tới " + ep.host() + ":" + ep.port() + " ...");
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                return Net.request(ep.host(), ep.port(), req);
            }

            @Override
            protected void done() {
                try {
                    Message r = get();
                    String lbPart = r.lbTimeMs != null
                            ? String.format(Locale.US, "  |  Thời gian LB: %.2f ms", r.lbTimeMs)
                            : "  |  Kết nối trực tiếp";
                    status.setText(req.cmd + ": " + (Boolean.TRUE.equals(r.ok) ? "thành công" : "thất bại")
                            + "  |  Server xử lý: " + r.server + lbPart
                            + (r.info != null ? "  |  " + r.info : ""));
                    if (Boolean.TRUE.equals(r.ok)) {
                        onSuccess.accept(r);
                    } else {
                        JOptionPane.showMessageDialog(SwingClient.this, r.error, "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                    if (target.getSelectedIndex() == 0) {
                        refreshQuickLbSummary();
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

    // ------------------------------------------------------------------ trạng thái cụm & Load Balancer
    private void openLbMonitor() {
        mainTabs.setSelectedIndex(1);
        lbMonitorPanel.refresh(true);
    }

    private void openMultiMachine() {
        mainTabs.setSelectedIndex(2);
        multiMachinePanel.refreshFromLb(false);
    }

    private void refreshQuickLbSummary() {
        if (!quickRefreshing.compareAndSet(false, true)) {
            return;
        }
        String host = this.lbHost;
        int port = this.lbPort;
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                return Net.request(host, port, Message.request("STATUS"));
            }

            @Override
            protected void done() {
                try {
                    Message r = get();
                    if (Boolean.TRUE.equals(r.ok)) {
                        onClusterUpdated(r);
                    } else {
                        lbQuickLabel.setText("LB (" + host + ":" + port + "): Lỗi");
                        lbQuickLabel.setForeground(new Color(195, 30, 30));
                        multiMachinePanel.applyClusterSnapshot(null, false);
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    lbQuickLabel.setText("LB (" + host + ":" + port + "): Ngoại tuyến");
                    lbQuickLabel.setForeground(new Color(195, 30, 30));
                    multiMachinePanel.applyClusterSnapshot(null, false);
                } finally {
                    quickRefreshing.set(false);
                }
            }
        }.execute();
    }

    private void onClusterUpdated(Message r) {
        updateQuickLbLabel(r);
        if (r != null && r.cluster != null) {
            List<Endpoint> next = new ArrayList<>();
            next.add(new Endpoint("Load Balancer (" + lbHost + ":" + lbPort + ")", lbHost, lbPort));
            for (NodeStatus ns : r.cluster) {
                String h = ns.host != null ? ns.host : lbHost;
                next.add(new Endpoint(ns.id + " (" + h + ":" + ns.port + ")", h, ns.port));
            }
            applyEndpoints(next);
        }
        multiMachinePanel.applyClusterSnapshot(r, true);
    }

    private void updateQuickLbLabel(Message r) {
        if (r == null) {
            return;
        }
        LoadBalancerStats st = r.lbStats;
        StringBuilder sb = new StringBuilder("LB: ");
        if (st != null) {
            sb.append(st.aliveServers).append("/").append(st.totalServers).append(" chạy");
            sb.append(String.format(Locale.US, " | TB: %.2fms", st.avgBalanceTimeMs));
            lbQuickLabel.setForeground(st.aliveServers == st.totalServers
                    ? new Color(22, 130, 65)
                    : (st.aliveServers > 0 ? new Color(200, 105, 10) : new Color(195, 30, 30)));
        }
        if (r.cluster != null && !r.cluster.isEmpty()) {
            sb.append(" | ");
            for (int i = 0; i < r.cluster.size(); i++) {
                NodeStatus n = r.cluster.get(i);
                if (i > 0) {
                    sb.append(" ");
                }
                sb.append("S").append(n.index > 0 ? n.index : (i + 1))
                        .append(String.format(Locale.US, ":%.0f%%", n.sharePercent));
            }
        }
        lbQuickLabel.setText(sb.toString());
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
        btnCluster.setText("Giám sát Load Balancer");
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
