package vn.edu.hau.exam.lite.client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.LoadBalancerStats;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeStatus;
import vn.edu.hau.exam.lite.common.RouteEvent;

/**
 * Bảng giám sát trực quan toàn bộ thuộc tính Load Balancer, thời gian cân bằng tải,
 * phần trăm phân chia ra từng server và nhật ký điều phối gần đây.
 */
public class LoadBalancerPanel extends JPanel {
    private static final Color PAGE_BG = new Color(244, 246, 250);
    private static final Color BORDER_COLOR = new Color(215, 220, 228);
    private static final Color TEXT_MUTED = new Color(90, 100, 115);
    private static final Color COLOR_GREEN = new Color(22, 130, 65);
    private static final Color COLOR_RED = new Color(195, 30, 30);
    private static final Color COLOR_ORANGE = new Color(200, 105, 10);
    private static final Color COLOR_BLUE = new Color(18, 95, 175);

    private static final Color[] SERVER_COLORS = {
            new Color(37, 99, 235),   // SERVER_1: xanh dương
            new Color(22, 163, 74),   // SERVER_2: xanh lá
            new Color(234, 88, 12),   // SERVER_3: cam
            new Color(124, 58, 237),  // SERVER_4: tím
            new Color(13, 148, 136),  // dự phòng
            new Color(219, 39, 119)   // dự phòng
    };

    private static final DateTimeFormatter FULL_TIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter SHORT_TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter LOG_TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault());

    private final boolean allowPopout;
    private final Supplier<String> lbHostSupplier;
    private final Supplier<Integer> lbPortSupplier;
    private Consumer<Message> onStatusListener;
    private final AtomicBoolean loading = new AtomicBoolean(false);
    private final AtomicBoolean testing = new AtomicBoolean(false);
    private boolean tabVisible = false;

    private final Timer autoTimer;

    // Header controls
    private final JLabel lblConnStatus = new JLabel("Đang chờ kết nối tới Load Balancer...");
    private final JButton btnRefresh = new JButton("Làm mới");
    private final JCheckBox chkAuto = new JCheckBox("Tự động (1.5s)", true);
    private final JComboBox<Integer> cmbTestCount = new JComboBox<>(new Integer[]{4, 8, 12, 20, 40});
    private final JButton btnTest = new JButton("Kiểm tra phân tải");
    private final JButton btnReset = new JButton("Đặt lại thống kê");
    private final JButton btnPopout = new JButton("Cửa sổ riêng");

    // Card 1: Thuộc tính Load Balancer
    private final JLabel valIdentity = valueLabel("-");
    private final JLabel valAlgorithm = valueLabel("-");
    private final JLabel valClusterHealth = valueLabel("-");
    private final JLabel valNextPointer = valueLabel("-");
    private final JLabel valExpectedShare = valueLabel("-");
    private final JLabel valHeartbeatCfg = valueLabel("-");
    private final JLabel valTimeouts = valueLabel("-");
    private final JLabel valConnections = valueLabel("-");
    private final JLabel valTraffic = valueLabel("-");

    // Card 2: Thời gian cân bằng tải
    private final JLabel valStartedAt = valueLabel("-");
    private final JLabel valUptime = valueLabel("-");
    private final JLabel valLastBalance = valueLabel("-");
    private final JLabel valAvgBalance = valueLabel("-");
    private final JLabel valMinMaxBalance = valueLabel("-");
    private final JLabel valRoutingTime = valueLabel("-");
    private final JLabel valLastHeartbeat = valueLabel("-");
    private final JLabel valLastRequestAt = valueLabel("-");
    private final JLabel valUiUpdatedAt = valueLabel("-");

    // Distribution visualization + tables
    private final DistributionBarPanel distributionBar = new DistributionBarPanel();
    private final JPanel legendPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 2));

    private final DefaultTableModel serverModel = new DefaultTableModel(
            new String[]{
                    "Server", "Địa chỉ", "CSDL", "Trạng thái", "Số req",
                    "% Phân chia", "% Kỳ vọng", "Chuyển trạng thái sang",
                    "Vai trò đảm nhiệm", "Cuối lúc"
            }, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable serverTable = new JTable(serverModel);
    private List<NodeStatus> currentNodes = new ArrayList<>();

    private final DefaultTableModel logModel = new DefaultTableModel(
            new String[]{
                    "#", "Thời điểm", "Lệnh", "Server xử lý", "Địa chỉ đích",
                    "Chọn Node (ms)", "Thời gian LB (ms)", "Kết quả / Ghi chú"
            }, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable logTable = new JTable(logModel);

    public LoadBalancerPanel(boolean allowPopout) {
        this(allowPopout, () -> Config.get("lb.host"), () -> Config.getInt("lb.port"));
    }

    public LoadBalancerPanel(boolean allowPopout, Supplier<String> lbHostSupplier, Supplier<Integer> lbPortSupplier) {
        this.allowPopout = allowPopout;
        this.lbHostSupplier = lbHostSupplier;
        this.lbPortSupplier = lbPortSupplier;
        setLayout(new BorderLayout(0, 8));
        setBackground(PAGE_BG);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        add(buildToolbar(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);

        autoTimer = new Timer(1500, e -> refresh(false));
        wireActions();
    }

    public void setOnStatusListener(Consumer<Message> listener) {
        this.onStatusListener = listener;
    }

    public void setActive(boolean active) {
        this.tabVisible = active;
        syncTimer();
        if (active) {
            refresh(false);
        }
    }

    public void cleanup() {
        tabVisible = false;
        autoTimer.stop();
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout(8, 4));
        bar.setOpaque(true);
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));

        lblConnStatus.setFont(lblConnStatus.getFont().deriveFont(Font.BOLD, 13f));
        bar.add(lblConnStatus, BorderLayout.WEST);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        controls.setOpaque(false);
        chkAuto.setOpaque(false);
        cmbTestCount.setSelectedItem(8);
        cmbTestCount.setToolTipText("Số yêu cầu PING gửi thử qua Load Balancer để kiểm tra Round Robin");
        btnTest.setToolTipText("Gửi N yêu cầu thử qua Load Balancer để kiểm tra phân tải & thời gian cân bằng tải");

        controls.add(chkAuto);
        controls.add(btnRefresh);
        controls.add(new JLabel("Số req thử:"));
        controls.add(cmbTestCount);
        controls.add(btnTest);
        controls.add(btnReset);
        if (allowPopout) {
            controls.add(btnPopout);
        }
        bar.add(controls, BorderLayout.EAST);
        return bar;
    }

    private JComponent buildBody() {
        JPanel topSection = new JPanel(new BorderLayout(0, 8));
        topSection.setOpaque(false);

        JPanel cards = new JPanel(new GridLayout(1, 2, 10, 0));
        cards.setOpaque(false);
        cards.add(buildPropertiesCard());
        cards.add(buildTimingCard());
        topSection.add(cards, BorderLayout.NORTH);

        topSection.add(buildDistributionSection(), BorderLayout.CENTER);

        JPanel logSection = buildLogSection();
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topSection, logSection);
        split.setResizeWeight(0.66);
        split.setBorder(null);
        split.setOpaque(false);
        split.setContinuousLayout(true);
        return split;
    }

    private JPanel buildPropertiesCard() {
        JPanel card = createTitledCard("Thuộc tính Load Balancer");
        addRow(card, 0, "Định danh / Địa chỉ:", valIdentity);
        addRow(card, 1, "Thuật toán điều phối:", valAlgorithm);
        addRow(card, 2, "Trạng thái cụm Server:", valClusterHealth);
        addRow(card, 3, "Con trỏ / Server kế tiếp:", valNextPointer);
        addRow(card, 4, "Tỷ lệ phân chia kỳ vọng:", valExpectedShare);
        addRow(card, 5, "Chu kỳ Heartbeat:", valHeartbeatCfg);
        addRow(card, 6, "Timeout kết nối / đọc:", valTimeouts);
        addRow(card, 7, "Kết nối TCP:", valConnections);
        addRow(card, 8, "Lưu lượng yêu cầu:", valTraffic);
        return card;
    }

    private JPanel buildTimingCard() {
        JPanel card = createTitledCard("Thời gian cân bằng tải");
        addRow(card, 0, "Thời điểm khởi động:", valStartedAt);
        addRow(card, 1, "Thời gian hoạt động (Uptime):", valUptime);
        addRow(card, 2, "Cân bằng tải gần nhất:", valLastBalance);
        addRow(card, 3, "Cân bằng tải trung bình:", valAvgBalance);
        addRow(card, 4, "Nhanh nhất / Chậm nhất:", valMinMaxBalance);
        addRow(card, 5, "Định tuyến chọn Node:", valRoutingTime);
        addRow(card, 6, "Heartbeat gần nhất:", valLastHeartbeat);
        addRow(card, 7, "Yêu cầu điều phối cuối:", valLastRequestAt);
        addRow(card, 8, "Cập nhật giao diện lúc:", valUiUpdatedAt);
        return card;
    }

    private JPanel createTitledCard(String title) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Color.WHITE);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER_COLOR), title);
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD, 12.5f));
        tb.setTitleColor(COLOR_BLUE);
        p.setBorder(BorderFactory.createCompoundBorder(tb, BorderFactory.createEmptyBorder(4, 10, 6, 10)));
        return p;
    }

    private void addRow(JPanel card, int row, String key, JLabel val) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = row;
        gc.insets = new Insets(2, 0, 2, 10);
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0;
        gc.weightx = 0;
        gc.fill = GridBagConstraints.NONE;
        JLabel lblKey = new JLabel(key);
        lblKey.setForeground(TEXT_MUTED);
        card.add(lblKey, gc);

        gc.gridx = 1;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(2, 0, 2, 0);
        card.add(val, gc);
    }

    private JPanel buildDistributionSection() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(Color.WHITE);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                "Tỷ lệ % phân chia tải, Chuyển hướng & Vai trò từng Server");
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD, 12.5f));
        tb.setTitleColor(COLOR_BLUE);
        panel.setBorder(BorderFactory.createCompoundBorder(tb, BorderFactory.createEmptyBorder(6, 10, 8, 10)));

        JPanel barWrap = new JPanel(new BorderLayout(0, 4));
        barWrap.setOpaque(false);
        distributionBar.setPreferredSize(new Dimension(100, 30));
        legendPanel.setOpaque(false);
        barWrap.add(distributionBar, BorderLayout.NORTH);
        barWrap.add(legendPanel, BorderLayout.CENTER);
        panel.add(barWrap, BorderLayout.NORTH);

        configureServerTable();
        JScrollPane sp = new JScrollPane(serverTable);
        sp.setPreferredSize(new Dimension(100, 134));
        sp.setMinimumSize(new Dimension(100, 110));
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildLogSection() {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBackground(Color.WHITE);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                "Nhật ký điều phối cân bằng tải gần đây (mới nhất ở trên)");
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD, 12.5f));
        tb.setTitleColor(COLOR_BLUE);
        panel.setBorder(BorderFactory.createCompoundBorder(tb, BorderFactory.createEmptyBorder(4, 10, 8, 10)));

        configureLogTable();
        JScrollPane sp = new JScrollPane(logTable);
        sp.setPreferredSize(new Dimension(100, 170));
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    private void configureServerTable() {
        serverTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        serverTable.setRowHeight(25);
        serverTable.getTableHeader().setReorderingAllowed(false);

        int[] widths = {88, 102, 102, 82, 54, 110, 72, 175, 285, 68};
        for (int i = 0; i < widths.length; i++) {
            serverTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c : new int[]{4, 6, 9}) {
            serverTable.getColumnModel().getColumn(c).setCellRenderer(centerRenderer);
        }

        serverTable.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(lbl.getFont().deriveFont(Font.BOLD));
                if (!isSelected) {
                    boolean alive = row < currentNodes.size() && currentNodes.get(row).alive;
                    lbl.setForeground(alive ? COLOR_GREEN : COLOR_RED);
                }
                return lbl;
            }
        });

        serverTable.getColumnModel().getColumn(5).setCellRenderer(new ShareBarCellRenderer());

        serverTable.getColumnModel().getColumn(7).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                String text = value == null ? "" : value.toString();
                lbl.setToolTipText(text.isEmpty() ? null : text);
                boolean isRedirect = text.startsWith("→");
                boolean isTakeover = text.startsWith("Nhận thay");
                lbl.setFont(lbl.getFont().deriveFont((isRedirect || isTakeover) ? Font.BOLD : Font.PLAIN));
                if (!isSelected) {
                    if (isRedirect) {
                        lbl.setForeground(COLOR_ORANGE);
                    } else if (isTakeover) {
                        lbl.setForeground(COLOR_BLUE);
                    } else if (text.startsWith("Không có")) {
                        lbl.setForeground(COLOR_RED);
                    } else {
                        lbl.setForeground(TEXT_MUTED);
                    }
                }
                return lbl;
            }
        });

        serverTable.getColumnModel().getColumn(8).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                String text = value == null ? "" : value.toString();
                lbl.setToolTipText(text.isEmpty() ? null : text);
                boolean alive = row < currentNodes.size() && currentNodes.get(row).alive;
                boolean importantRole = alive && (text.contains("duy nhất") || text.contains("Gánh tải thay"));
                lbl.setFont(lbl.getFont().deriveFont(importantRole ? Font.BOLD : Font.PLAIN));
                if (!isSelected) {
                    if (!alive) {
                        lbl.setForeground(COLOR_RED);
                    } else if (importantRole) {
                        lbl.setForeground(COLOR_BLUE);
                    } else {
                        lbl.setForeground(Color.DARK_GRAY);
                    }
                }
                return lbl;
            }
        });
    }

    private void configureLogTable() {
        logTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        logTable.setRowHeight(23);
        logTable.getTableHeader().setReorderingAllowed(false);

        int[] widths = {50, 100, 105, 100, 120, 110, 120, 220};
        for (int i = 0; i < widths.length; i++) {
            logTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c : new int[]{0, 1, 2, 3, 4, 5, 6}) {
            logTable.getColumnModel().getColumn(c).setCellRenderer(centerRenderer);
        }

        logTable.getColumnModel().getColumn(7).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                if (!isSelected) {
                    String s = value == null ? "" : value.toString();
                    if ("OK".equals(s)) {
                        lbl.setForeground(COLOR_GREEN);
                    } else if (s.startsWith("Failover")) {
                        lbl.setForeground(COLOR_ORANGE);
                    } else {
                        lbl.setForeground(COLOR_RED);
                    }
                }
                return lbl;
            }
        });
    }

    private void wireActions() {
        btnRefresh.addActionListener(e -> refresh(true));
        chkAuto.addActionListener(e -> syncTimer());
        btnTest.addActionListener(e -> runRoundRobinTest());
        btnReset.addActionListener(e -> resetStats());
        btnPopout.addActionListener(e -> openPopoutWindow());
    }

    private void syncTimer() {
        if (tabVisible && chkAuto.isSelected()) {
            if (!autoTimer.isRunning()) {
                autoTimer.start();
            }
        } else {
            autoTimer.stop();
        }
    }

    public void refresh(boolean showErrorDialog) {
        if (!loading.compareAndSet(false, true)) {
            return;
        }
        String host = lbHostSupplier.get();
        int port = lbPortSupplier.get();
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
                        applyStatus(r);
                        if (onStatusListener != null) {
                            onStatusListener.accept(r);
                        }
                    } else {
                        showOffline(r.error != null ? r.error : "Load Balancer trả về lỗi", showErrorDialog);
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    showOffline("Không kết nối được Load Balancer (" + host + ":"
                            + port + "): " + c.getMessage(), showErrorDialog);
                } finally {
                    loading.set(false);
                }
            }
        }.execute();
    }

    private void runRoundRobinTest() {
        if (!testing.compareAndSet(false, true)) {
            return;
        }
        int count = cmbTestCount.getSelectedItem() instanceof Integer n ? n : 8;
        btnTest.setEnabled(false);
        btnTest.setText("Đang gửi " + count + " req...");

        new SwingWorker<TestBatchResult, Void>() {
            @Override
            protected TestBatchResult doInBackground() throws Exception {
                String lbHost = lbHostSupplier.get();
                int lbPort = lbPortSupplier.get();
                int okCnt = 0;
                double totalMs = 0.0;
                long t0 = System.nanoTime();
                for (int i = 0; i < count; i++) {
                    Message resp = Net.request(lbHost, lbPort, Message.request("PING"));
                    if (Boolean.TRUE.equals(resp.ok)) {
                        okCnt++;
                    }
                    if (resp.lbTimeMs != null) {
                        totalMs += resp.lbTimeMs;
                    }
                }
                double elapsedMs = (System.nanoTime() - t0) / 1_000_000.0;
                Message latestStatus = Net.request(lbHost, lbPort, Message.request("STATUS"));
                return new TestBatchResult(count, okCnt, elapsedMs, totalMs, latestStatus);
            }

            @Override
            protected void done() {
                try {
                    TestBatchResult res = get();
                    if (Boolean.TRUE.equals(res.status.ok)) {
                        applyStatus(res.status);
                        if (onStatusListener != null) {
                            onStatusListener.accept(res.status);
                        }
                    }
                    JOptionPane.showMessageDialog(LoadBalancerPanel.this,
                            String.format(Locale.US,
                                    "Đã gửi thử %d yêu cầu qua Load Balancer:%n"
                                            + "- Thành công: %d / %d%n"
                                            + "- Tổng thời gian phía client: %.2f ms%n"
                                            + "- Tổng thời gian cân bằng tải LB: %.2f ms (TB %.2f ms/req)",
                                    res.total, res.okCount, res.total,
                                    res.clientElapsedMs, res.lbSumMs,
                                    res.total > 0 ? res.lbSumMs / res.total : 0.0),
                            "Kết quả kiểm tra phân tải", JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(LoadBalancerPanel.this,
                            "Không thể gửi yêu cầu kiểm tra tới Load Balancer:\n" + c.getMessage(),
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                } finally {
                    testing.set(false);
                    btnTest.setEnabled(true);
                    btnTest.setText("Kiểm tra phân tải");
                }
            }
        }.execute();
    }

    private void resetStats() {
        if (JOptionPane.showConfirmDialog(this,
                "Đặt lại bộ đếm số yêu cầu, tỷ lệ %, thời gian LB và nhật ký về 0?",
                "Xác nhận đặt lại thống kê", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        String host = lbHostSupplier.get();
        int port = lbPortSupplier.get();
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                return Net.request(host, port, Message.request("RESET_STATS"));
            }

            @Override
            protected void done() {
                try {
                    Message r = get();
                    if (Boolean.TRUE.equals(r.ok)) {
                        applyStatus(r);
                        if (onStatusListener != null) {
                            onStatusListener.accept(r);
                        }
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(LoadBalancerPanel.this,
                            "Không kết nối được Load Balancer:\n" + c.getMessage(),
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openPopoutWindow() {
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Giám sát Load Balancer (Cửa sổ riêng)", JDialog.ModalityType.MODELESS);
        LoadBalancerPanel popPanel = new LoadBalancerPanel(false, lbHostSupplier, lbPortSupplier);
        popPanel.setOnStatusListener(onStatusListener);
        dlg.setContentPane(popPanel);
        dlg.setSize(new Dimension(1120, 700));
        dlg.setLocationRelativeTo(this);
        dlg.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                popPanel.cleanup();
            }
        });
        dlg.setVisible(true);
        popPanel.setActive(true);
    }

    private void showOffline(String msg, boolean showDialog) {
        lblConnStatus.setText("● Ngoại tuyến - " + lbHostSupplier.get() + ":" + lbPortSupplier.get());
        lblConnStatus.setForeground(COLOR_RED);
        valClusterHealth.setText("Không kết nối được Load Balancer");
        valClusterHealth.setForeground(COLOR_RED);
        if (showDialog) {
            JOptionPane.showMessageDialog(this, msg, "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyStatus(Message r) {
        LoadBalancerStats st = r.lbStats;
        List<NodeStatus> nodes = r.cluster != null ? r.cluster : new ArrayList<>();
        this.currentNodes = nodes;

        if (st != null) {
            String activeAddr = lbHostSupplier.get() + ":" + lbPortSupplier.get();
            lblConnStatus.setText(String.format("● %s đang hoạt động (%s)", st.lbId, activeAddr));
            lblConnStatus.setForeground(COLOR_GREEN);

            valIdentity.setText(st.lbId + " (" + activeAddr + ")");
            valAlgorithm.setText(st.algorithm);
            valClusterHealth.setText(String.format("%d / %d server đang chạy (%d tắt)",
                    st.aliveServers, st.totalServers, st.deadServers));
            valClusterHealth.setForeground(
                    st.aliveServers == st.totalServers ? COLOR_GREEN
                            : (st.aliveServers > 0 ? COLOR_ORANGE : COLOR_RED));

            valNextPointer.setText(String.format("Vị trí #%d → %s", st.nextPointer, st.nextServerId));
            valExpectedShare.setText(String.format(Locale.US, "%.2f%% / server đang chạy", st.expectedSharePercent));
            valHeartbeatCfg.setText(st.heartbeatIntervalMs + " ms / chu kỳ");
            valTimeouts.setText(st.connectTimeoutMs + " ms / " + st.readTimeoutMs + " ms");
            valConnections.setText(String.format("%d đang mở (tổng %d kết nối)",
                    st.activeConnections, st.totalConnections));
            valTraffic.setText(String.format("%d thành công | %d đang xử lý | %d lỗi | %d failover | %d STATUS",
                    st.totalRequests, st.activeRequests, st.failedRequests, st.failoverCount, st.statusQueries));

            valStartedAt.setText(formatFullTime(st.startedAt));
            valUptime.setText(formatUptime(st.uptimeMs));
            valLastBalance.setText(formatMs(st.lastBalanceTimeMs));
            valAvgBalance.setText(formatMs(st.avgBalanceTimeMs));
            valMinMaxBalance.setText(String.format(Locale.US, "%.2f ms / %.2f ms",
                    st.minBalanceTimeMs, st.maxBalanceTimeMs));
            valRoutingTime.setText(String.format(Locale.US, "%.3f ms gần nhất | %.3f ms TB",
                    st.lastRoutingTimeMs, st.avgRoutingTimeMs));
            valLastHeartbeat.setText(st.lastHeartbeatAt > 0
                    ? String.format(Locale.US, "%s (mất %.2f ms, lần #%d)",
                    formatShortTime(st.lastHeartbeatAt), st.lastHeartbeatDurationMs, st.heartbeatCheckCount)
                    : "Chưa kiểm tra");
            valLastRequestAt.setText(st.lastRequestAt > 0 ? formatFullTime(st.lastRequestAt) : "Chưa có yêu cầu");
            valUiUpdatedAt.setText(formatShortTime(System.currentTimeMillis()));

            updateLogsTable(st.recentLogs);
        }

        updateServerTable(nodes);
        updateDistributionVisual(nodes, st != null ? st.totalRequests : sumRequests(nodes),
                st != null ? st.expectedSharePercent : 0.0);
    }

    private void updateServerTable(List<NodeStatus> nodes) {
        serverModel.setRowCount(0);
        for (NodeStatus n : nodes) {
            String nameLabel = n.nextInQueue ? "▶ " + n.id : n.id;
            String addr = (n.host != null ? n.host : lbHostSupplier.get()) + ":" + n.port;
            String db = n.dbName != null ? n.dbName : "-";
            String state = n.alive ? "ĐANG CHẠY" : "TẮT";
            String transfer = n.transferStatus != null ? n.transferStatus : (n.alive ? "Đang hoạt động" : "-");
            String role = n.role != null ? n.role : (n.alive ? "Xử lý yêu cầu" : "Ngừng phục vụ");

            serverModel.addRow(new Object[]{
                    nameLabel,
                    addr,
                    db,
                    state,
                    n.requests,
                    n.sharePercent,
                    String.format(Locale.US, "%.2f%%", n.expectedSharePercent),
                    transfer,
                    role,
                    n.lastRequestAt > 0 ? formatShortTime(n.lastRequestAt) : "-"
            });
        }
    }

    private void updateLogsTable(List<RouteEvent> logs) {
        logModel.setRowCount(0);
        if (logs == null) {
            return;
        }
        for (RouteEvent ev : logs) {
            logModel.addRow(new Object[]{
                    ev.seq,
                    formatLogTime(ev.timestamp),
                    ev.cmd,
                    ev.targetServer,
                    ev.targetAddress,
                    String.format(Locale.US, "%.3f", ev.routingTimeMs),
                    String.format(Locale.US, "%.2f", ev.totalTimeMs),
                    ev.note != null ? ev.note : (ev.ok ? "OK" : "Lỗi")
            });
        }
    }

    private void updateDistributionVisual(List<NodeStatus> nodes, long totalRequests, double expectedShare) {
        distributionBar.setData(nodes, totalRequests, expectedShare);
        legendPanel.removeAll();
        for (int i = 0; i < nodes.size(); i++) {
            NodeStatus n = nodes.get(i);
            Color c = colorForIndex(i);
            JLabel item = new JLabel(String.format(Locale.US, "■ %s: %.2f%% (%d req)",
                    n.id, n.sharePercent, n.requests));
            item.setForeground(n.alive ? c.darker() : TEXT_MUTED);
            item.setFont(item.getFont().deriveFont(n.nextInQueue ? Font.BOLD : Font.PLAIN, 12f));
            legendPanel.add(item);
        }
        legendPanel.revalidate();
        legendPanel.repaint();
    }

    private static long sumRequests(List<NodeStatus> nodes) {
        long s = 0;
        for (NodeStatus n : nodes) {
            s += n.requests;
        }
        return s;
    }

    private static Color colorForIndex(int idx) {
        return SERVER_COLORS[Math.floorMod(idx, SERVER_COLORS.length)];
    }

    private static JLabel valueLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(lbl.getFont().deriveFont(Font.BOLD));
        return lbl;
    }

    private static String formatMs(double ms) {
        return String.format(Locale.US, "%.2f ms", ms);
    }

    private static String formatFullTime(long epochMs) {
        return epochMs <= 0 ? "-" : FULL_TIME_FMT.format(Instant.ofEpochMilli(epochMs));
    }

    private static String formatShortTime(long epochMs) {
        return epochMs <= 0 ? "-" : SHORT_TIME_FMT.format(Instant.ofEpochMilli(epochMs));
    }

    private static String formatLogTime(long epochMs) {
        return epochMs <= 0 ? "-" : LOG_TIME_FMT.format(Instant.ofEpochMilli(epochMs));
    }

    private static String formatUptime(long uptimeMs) {
        long totalSec = Math.max(0, uptimeMs) / 1000;
        long days = totalSec / 86400;
        long hours = (totalSec % 86400) / 3600;
        long mins = (totalSec % 3600) / 60;
        long secs = totalSec % 60;
        if (days > 0) {
            return String.format("%dd %02d:%02d:%02d", days, hours, mins, secs);
        }
        return String.format("%02d:%02d:%02d", hours, mins, secs);
    }

    /** Thanh ngang chia tỷ lệ % phân tải trực quan giữa các server. */
    private static class DistributionBarPanel extends JPanel {
        private List<NodeStatus> nodes = new ArrayList<>();
        private long totalRequests = 0;
        private double expectedShare = 0.0;

        void setData(List<NodeStatus> nodes, long totalRequests, double expectedShare) {
            this.nodes = nodes == null ? new ArrayList<>() : nodes;
            this.totalRequests = totalRequests;
            this.expectedShare = expectedShare;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            g2.setColor(new Color(234, 238, 245));
            g2.fillRoundRect(0, 0, w, h, 8, 8);

            if (totalRequests <= 0 || nodes.isEmpty()) {
                g2.setColor(TEXT_MUTED);
                g2.setFont(getFont().deriveFont(Font.PLAIN, 12f));
                String msg = expectedShare > 0
                        ? String.format(Locale.US,
                        "Chưa có yêu cầu qua Load Balancer (Kỳ vọng Round Robin: %.2f%% / server đang chạy)",
                        expectedShare)
                        : "Chưa có yêu cầu qua Load Balancer";
                FontMetrics fm = g2.getFontMetrics();
                int tx = Math.max(8, (w - fm.stringWidth(msg)) / 2);
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(msg, tx, ty);
                g2.dispose();
                return;
            }

            int x = 0;
            Shape oldClip = g2.getClip();
            g2.setClip(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
            g2.setFont(getFont().deriveFont(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            int lastNonZero = -1;
            for (int i = 0; i < nodes.size(); i++) {
                if (nodes.get(i).requests > 0) {
                    lastNonZero = i;
                }
            }

            for (int i = 0; i < nodes.size(); i++) {
                NodeStatus n = nodes.get(i);
                if (n.requests <= 0) {
                    continue;
                }
                int segW = (i == lastNonZero)
                        ? (w - x)
                        : (int) Math.round((n.requests * 1.0 / totalRequests) * w);
                if (segW <= 0) {
                    continue;
                }
                Color c = colorForIndex(i);
                g2.setColor(n.alive ? c : c.darker().darker());
                g2.fillRect(x, 0, segW, h);

                String label = String.format(Locale.US, "%s: %.1f%%", n.id, n.sharePercent);
                int lw = fm.stringWidth(label);
                if (segW >= lw + 10) {
                    g2.setColor(Color.WHITE);
                    g2.drawString(label, x + (segW - lw) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
                } else {
                    String shortLbl = String.format(Locale.US, "%.0f%%", n.sharePercent);
                    int sw = fm.stringWidth(shortLbl);
                    if (segW >= sw + 6) {
                        g2.setColor(Color.WHITE);
                        g2.drawString(shortLbl, x + (segW - sw) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
                    }
                }
                x += segW;
            }

            g2.setClip(oldClip);
            g2.setColor(BORDER_COLOR);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
            g2.dispose();
        }
    }

    /** Vẽ thanh phần trăm ngay trong ô "% Phân chia" của JTable. */
    private static class ShareBarCellRenderer extends DefaultTableCellRenderer {
        private double percent = 0.0;
        private int rowIndex = 0;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int col) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
            this.rowIndex = row;
            this.percent = value instanceof Number num ? num.doubleValue() : 0.0;
            setText(String.format(Locale.US, "%.2f%%", percent));
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(getFont().deriveFont(Font.BOLD, 12f));
            setOpaque(false);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(Color.WHITE);
            g2.fillRect(0, 0, w, h);

            int padX = 6;
            int padY = 4;
            int barW = Math.max(10, w - padX * 2);
            int barH = Math.max(10, h - padY * 2);
            g2.setColor(new Color(235, 239, 246));
            g2.fillRoundRect(padX, padY, barW, barH, 6, 6);

            double clamped = Math.max(0.0, Math.min(100.0, percent));
            int fillW = (int) Math.round((clamped / 100.0) * barW);
            if (fillW > 0) {
                Color base = colorForIndex(rowIndex);
                g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 145));
                g2.fillRoundRect(padX, padY, fillW, barH, 6, 6);
            }

            g2.setColor(new Color(205, 212, 224));
            g2.drawRoundRect(padX, padY, barW, barH, 6, 6);
            g2.dispose();

            setForeground(Color.BLACK);
            super.paintComponent(g);
        }
    }

    private record TestBatchResult(int total, int okCount, double clientElapsedMs, double lbSumMs, Message status) { }
}
