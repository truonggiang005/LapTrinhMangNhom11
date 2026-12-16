package vn.edu.hau.exam.lite.client;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.CubicCurve2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import vn.edu.hau.exam.lite.common.Config;
import vn.edu.hau.exam.lite.common.Json;
import vn.edu.hau.exam.lite.common.LoadBalancerStats;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Net;
import vn.edu.hau.exam.lite.common.NodeConfig;
import vn.edu.hau.exam.lite.common.NodeInfo;
import vn.edu.hau.exam.lite.common.NodeStatus;

/**
 * Giao diện trực quan để cấu hình, kiểm tra và theo dõi kết nối nhiều máy trong mạng LAN
 * mà không cần chỉnh sửa IP/Host/Port trong mã nguồn hay file cấu hình.
 */
public class MultiMachinePanel extends JPanel {
    private static final Color PAGE_BG = new Color(244, 246, 250);
    private static final Color BORDER_COLOR = new Color(215, 220, 228);
    private static final Color TEXT_MUTED = new Color(90, 100, 115);
    private static final Color COLOR_GREEN = new Color(22, 130, 65);
    private static final Color COLOR_RED = new Color(195, 30, 30);
    private static final Color COLOR_ORANGE = new Color(200, 105, 10);
    private static final Color COLOR_BLUE = new Color(18, 95, 175);

    private static final String PREF_LB_HOST = "mm.lb.host";
    private static final String PREF_LB_PORT = "mm.lb.port";
    private static final String PREF_NODES_JSON = "mm.nodes.json";

    private final Preferences prefs = Preferences.userNodeForPackage(MultiMachinePanel.class);
    private final Supplier<String> lbHostSupplier;
    private final Supplier<Integer> lbPortSupplier;
    private final Supplier<String> activeTargetSupplier;
    private final BiConsumer<String, Integer> onLbEndpointChanged;
    private final Consumer<Message> onClusterUpdated;

    private final String localHostName = Net.localHostName();
    private final List<String> localLanIps = Net.detectLanIps();

    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    private final AtomicBoolean pinging = new AtomicBoolean(false);
    private boolean tabVisible = false;
    private boolean dirtyConfig = false;
    private boolean lbConnected = false;
    private LoadBalancerStats latestStats;
    private List<NodeStatus> liveNodes = new ArrayList<>();

    private final List<NodeConfig> editedNodes = new ArrayList<>();
    private final Map<String, String> pingResults = new HashMap<>();

    private final Timer autoTimer;

    // Header & LB connection controls
    private final JComboBox<String> cmbLocalIps = new JComboBox<>(localLanIps.toArray(new String[0]));
    private final JButton btnCopyIp = new JButton("Sao chép IP");
    private final JCheckBox chkAuto = new JCheckBox("Tự động (2s)", true);
    private final JButton btnRefresh = new JButton("Làm mới");

    private final JTextField txtLbHost = new JTextField(14);
    private final JTextField txtLbPort = new JTextField(5);
    private final JButton btnConnectLb = new JButton("Kết nối LB");
    private final JButton btnUseLocalhost = new JButton("Localhost");
    private final JButton btnUseLanIp = new JButton("IP máy này");
    private final JLabel lblLbStatus = new JLabel("Chưa kiểm tra");

    // Visual topology
    private final TopologyCanvas topologyCanvas = new TopologyCanvas();

    // Node configuration table
    private final DefaultTableModel nodeModel = new DefaultTableModel(
            new String[]{
                    "STT", "ID Server", "IP / Host máy", "Cổng", "Tên CSDL",
                    "Trạng thái trên LB", "Kiểm tra Ping", "Chuyển hướng / Vai trò"
            }, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable nodeTable = new JTable(nodeModel);
    private final JLabel lblConfigHint = new JLabel(" ");

    private final JButton btnAddNode = new JButton("+ Thêm máy");
    private final JButton btnEditNode = new JButton("Sửa IP / Cổng");
    private final JButton btnRemoveNode = new JButton("Xóa máy");
    private final JButton btnPingAll = new JButton("Kiểm tra Ping tất cả");
    private final JButton btnApplyLb = new JButton("Áp dụng lên Load Balancer");
    private final JButton btnReloadFromLb = new JButton("Tải từ LB");
    private final JButton btnSavePreset = new JButton("Lưu cấu hình");
    private final JButton btnResetDefault = new JButton("Mặc định");

    public MultiMachinePanel(
            Supplier<String> lbHostSupplier,
            Supplier<Integer> lbPortSupplier,
            Supplier<String> activeTargetSupplier,
            BiConsumer<String, Integer> onLbEndpointChanged,
            Consumer<Message> onClusterUpdated) {
        this.lbHostSupplier = lbHostSupplier;
        this.lbPortSupplier = lbPortSupplier;
        this.activeTargetSupplier = activeTargetSupplier;
        this.onLbEndpointChanged = onLbEndpointChanged;
        this.onClusterUpdated = onClusterUpdated;

        setLayout(new BorderLayout(0, 8));
        setBackground(PAGE_BG);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        txtLbHost.setText(lbHostSupplier.get());
        txtLbPort.setText(String.valueOf(lbPortSupplier.get()));
        loadInitialNodesFromConfig();

        add(buildHeader(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);

        autoTimer = new Timer(2000, e -> refreshFromLb(false));
        wireActions();
        refreshTableRows();
        updateConfigHint();
    }

    /** Khôi phục địa chỉ LB đã lưu lần trước (nếu có) khi khởi động client. */
    public void restoreSavedLbEndpointIfPresent() {
        String savedHost = prefs.get(PREF_LB_HOST, "").trim();
        int savedPort = prefs.getInt(PREF_LB_PORT, -1);
        if (!savedHost.isEmpty() && savedPort > 0 && savedPort <= 65535) {
            txtLbHost.setText(savedHost);
            txtLbPort.setText(String.valueOf(savedPort));
            onLbEndpointChanged.accept(savedHost, savedPort);
        }
    }

    public void syncLbEndpointFields(String host, int port) {
        txtLbHost.setText(host);
        txtLbPort.setText(String.valueOf(port));
    }

    public void setActive(boolean active) {
        this.tabVisible = active;
        syncTimer();
        if (active) {
            refreshFromLb(false);
        }
    }

    public void cleanup() {
        tabVisible = false;
        autoTimer.stop();
    }

    public void applyClusterSnapshot(Message r, boolean connected) {
        this.lbConnected = connected && r != null && Boolean.TRUE.equals(r.ok);
        if (lbConnected) {
            this.latestStats = r.lbStats;
            this.liveNodes = r.cluster != null ? r.cluster : new ArrayList<>();
            lblLbStatus.setText(String.format("● Đã kết nối LB (%s:%d | %d/%d máy chạy)",
                    lbHostSupplier.get(), lbPortSupplier.get(),
                    latestStats != null ? latestStats.aliveServers : 0,
                    latestStats != null ? latestStats.totalServers : liveNodes.size()));
            lblLbStatus.setForeground(COLOR_GREEN);

            if (!dirtyConfig && !liveNodes.isEmpty()) {
                editedNodes.clear();
                for (int i = 0; i < liveNodes.size(); i++) {
                    NodeStatus ns = liveNodes.get(i);
                    editedNodes.add(new NodeConfig(
                            ns.index > 0 ? ns.index : (i + 1),
                            ns.id,
                            ns.host != null ? ns.host : lbHostSupplier.get(),
                            ns.port,
                            ns.dbName != null ? ns.dbName : ("exam_lite_db_" + (i + 1))));
                }
            }
        } else {
            this.latestStats = null;
            this.liveNodes = new ArrayList<>();
            lblLbStatus.setText(String.format("● Chưa kết nối được LB (%s:%d)",
                    lbHostSupplier.get(), lbPortSupplier.get()));
            lblLbStatus.setForeground(COLOR_RED);
        }
        refreshTableRows();
        updateConfigHint();
        topologyCanvas.repaint();
    }

    private JPanel buildHeader() {
        JPanel wrap = new JPanel(new GridLayout(2, 1, 0, 4));
        wrap.setBackground(Color.WHITE);
        wrap.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));

        // Row 1: Local machine LAN info + refresh controls
        JPanel row1 = new JPanel(new BorderLayout(8, 0));
        row1.setOpaque(false);

        JPanel localLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        localLeft.setOpaque(false);
        JLabel lblMachine = new JLabel("Máy hiện tại: " + localHostName + "  |  IP LAN:");
        lblMachine.setFont(lblMachine.getFont().deriveFont(Font.BOLD));
        lblMachine.setForeground(COLOR_BLUE);
        localLeft.add(lblMachine);
        localLeft.add(cmbLocalIps);
        localLeft.add(btnCopyIp);
        row1.add(localLeft, BorderLayout.WEST);

        JPanel rightCtrl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightCtrl.setOpaque(false);
        chkAuto.setOpaque(false);
        rightCtrl.add(chkAuto);
        rightCtrl.add(btnRefresh);
        row1.add(rightCtrl, BorderLayout.EAST);

        // Row 2: Connect to Load Balancer host:port
        JPanel row2 = new JPanel(new BorderLayout(8, 0));
        row2.setOpaque(false);

        JPanel lbLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        lbLeft.setOpaque(false);
        lbLeft.add(new JLabel("Máy chủ Load Balancer (IP/Host):"));
        lbLeft.add(txtLbHost);
        lbLeft.add(new JLabel("Cổng:"));
        lbLeft.add(txtLbPort);
        btnConnectLb.setFont(btnConnectLb.getFont().deriveFont(Font.BOLD));
        lbLeft.add(btnConnectLb);
        lbLeft.add(btnUseLocalhost);
        lbLeft.add(btnUseLanIp);
        row2.add(lbLeft, BorderLayout.WEST);

        lblLbStatus.setFont(lblLbStatus.getFont().deriveFont(Font.BOLD));
        row2.add(lblLbStatus, BorderLayout.EAST);

        wrap.add(row1);
        wrap.add(row2);
        return wrap;
    }

    private JComponent buildCenter() {
        JPanel topoCard = new JPanel(new BorderLayout());
        topoCard.setBackground(Color.WHITE);
        TitledBorder tbTopo = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                "Sơ đồ kết nối nhiều máy trực quan (Client ↔ Load Balancer ↔ Các máy Server)");
        tbTopo.setTitleFont(tbTopo.getTitleFont().deriveFont(Font.BOLD, 12.5f));
        tbTopo.setTitleColor(COLOR_BLUE);
        topoCard.setBorder(BorderFactory.createCompoundBorder(tbTopo, BorderFactory.createEmptyBorder(4, 8, 6, 8)));
        topologyCanvas.setPreferredSize(new Dimension(100, 235));
        topologyCanvas.setMinimumSize(new Dimension(100, 190));
        topoCard.add(topologyCanvas, BorderLayout.CENTER);

        JPanel tableCard = buildTableCard();

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topoCard, tableCard);
        split.setResizeWeight(0.47);
        split.setBorder(null);
        split.setOpaque(false);
        split.setContinuousLayout(true);
        return split;
    }

    private JPanel buildTableCard() {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(Color.WHITE);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                "Cấu hình danh sách các máy Server (sửa trực tiếp trên giao diện, không cần sửa code)");
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD, 12.5f));
        tb.setTitleColor(COLOR_BLUE);
        card.setBorder(BorderFactory.createCompoundBorder(tb, BorderFactory.createEmptyBorder(4, 10, 8, 10)));

        configureNodeTable();
        JScrollPane sp = new JScrollPane(nodeTable);
        sp.setPreferredSize(new Dimension(100, 150));
        card.add(sp, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(0, 4));
        footer.setOpaque(false);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btnBar.setOpaque(false);
        btnApplyLb.setFont(btnApplyLb.getFont().deriveFont(Font.BOLD));
        btnApplyLb.setForeground(COLOR_BLUE);
        btnBar.add(btnAddNode);
        btnBar.add(btnEditNode);
        btnBar.add(btnRemoveNode);
        btnBar.add(btnPingAll);
        btnBar.add(btnApplyLb);
        btnBar.add(btnReloadFromLb);
        btnBar.add(btnSavePreset);
        btnBar.add(btnResetDefault);
        footer.add(btnBar, BorderLayout.NORTH);

        JPanel hintRow = new JPanel(new BorderLayout(8, 0));
        hintRow.setOpaque(false);
        lblConfigHint.setFont(lblConfigHint.getFont().deriveFont(Font.BOLD, 11.5f));
        JLabel lblTip = new JLabel(
                "Gợi ý LAN: Trên mỗi máy Server chạy run_serverX.bat (mở cổng 9001..9004 trên Firewall), nhập IP LAN ở bảng trên rồi bấm 'Áp dụng lên Load Balancer'.");
        lblTip.setForeground(TEXT_MUTED);
        lblTip.setFont(lblTip.getFont().deriveFont(11.5f));
        hintRow.add(lblConfigHint, BorderLayout.WEST);
        hintRow.add(lblTip, BorderLayout.EAST);
        footer.add(hintRow, BorderLayout.SOUTH);

        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private void configureNodeTable() {
        nodeTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        nodeTable.setRowHeight(24);
        nodeTable.getTableHeader().setReorderingAllowed(false);

        int[] widths = {42, 88, 125, 62, 110, 115, 145, 290};
        for (int i = 0; i < widths.length; i++) {
            nodeTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c : new int[]{0, 3}) {
            nodeTable.getColumnModel().getColumn(c).setCellRenderer(centerRenderer);
        }

        nodeTable.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                String text = value == null ? "" : value.toString();
                lbl.setFont(lbl.getFont().deriveFont(Font.BOLD));
                if (!isSelected) {
                    if (text.contains("ĐANG CHẠY")) {
                        lbl.setForeground(COLOR_GREEN);
                    } else if (text.contains("TẮT")) {
                        lbl.setForeground(COLOR_RED);
                    } else {
                        lbl.setForeground(TEXT_MUTED);
                    }
                }
                return lbl;
            }
        });

        nodeTable.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                String text = value == null ? "" : value.toString();
                if (!isSelected) {
                    if (text.startsWith("OK")) {
                        lbl.setForeground(COLOR_GREEN);
                    } else if (text.startsWith("Lỗi")) {
                        lbl.setForeground(COLOR_RED);
                    } else {
                        lbl.setForeground(TEXT_MUTED);
                    }
                }
                return lbl;
            }
        });

        nodeTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editSelectedNode();
                }
            }
        });
    }

    private void wireActions() {
        btnCopyIp.addActionListener(e -> {
            Object sel = cmbLocalIps.getSelectedItem();
            if (sel != null) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sel.toString()), null);
                lblConfigHint.setText("Đã sao chép IP LAN: " + sel);
                lblConfigHint.setForeground(COLOR_BLUE);
            }
        });

        chkAuto.addActionListener(e -> syncTimer());
        btnRefresh.addActionListener(e -> refreshFromLb(true));
        btnConnectLb.addActionListener(e -> connectToEnteredLb());
        txtLbHost.addActionListener(e -> connectToEnteredLb());
        txtLbPort.addActionListener(e -> connectToEnteredLb());

        btnUseLocalhost.addActionListener(e -> {
            txtLbHost.setText("127.0.0.1");
            txtLbPort.setText(String.valueOf(Config.getInt("lb.port")));
            connectToEnteredLb();
        });
        btnUseLanIp.addActionListener(e -> {
            Object sel = cmbLocalIps.getSelectedItem();
            if (sel != null) {
                txtLbHost.setText(sel.toString());
                connectToEnteredLb();
            }
        });

        btnAddNode.addActionListener(e -> addNode());
        btnEditNode.addActionListener(e -> editSelectedNode());
        btnRemoveNode.addActionListener(e -> removeSelectedNode());
        btnPingAll.addActionListener(e -> pingAllNodes());
        btnApplyLb.addActionListener(e -> applyNodesToLb());
        btnReloadFromLb.addActionListener(e -> reloadNodesFromLb());
        btnSavePreset.addActionListener(e -> savePreset());
        btnResetDefault.addActionListener(e -> resetDefaultNodes());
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

    private void loadInitialNodesFromConfig() {
        editedNodes.clear();
        String savedJson = prefs.get(PREF_NODES_JSON, "").trim();
        if (!savedJson.isEmpty()) {
            try {
                List<NodeConfig> saved = Json.parseList(savedJson, NodeConfig.class);
                if (saved != null && !saved.isEmpty()) {
                    editedNodes.addAll(saved);
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        for (NodeInfo ni : Config.nodes()) {
            editedNodes.add(NodeConfig.fromNodeInfo(ni));
        }
    }

    private void connectToEnteredLb() {
        String host = txtLbHost.getText().trim();
        int port;
        try {
            port = Integer.parseInt(txtLbPort.getText().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("out of range");
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cổng Load Balancer phải là số từ 1 đến 65535.",
                    "Sai định dạng", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (host.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập IP hoặc Host của máy Load Balancer.",
                    "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
            return;
        }
        prefs.put(PREF_LB_HOST, host);
        prefs.putInt(PREF_LB_PORT, port);
        dirtyConfig = false;
        onLbEndpointChanged.accept(host, port);
        refreshFromLb(true);
    }

    public void refreshFromLb(boolean showErrorDialog) {
        if (!refreshing.compareAndSet(false, true)) {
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
                    applyClusterSnapshot(r, Boolean.TRUE.equals(r.ok));
                    if (Boolean.TRUE.equals(r.ok)) {
                        onClusterUpdated.accept(r);
                    } else if (showErrorDialog) {
                        JOptionPane.showMessageDialog(MultiMachinePanel.this,
                                r.error != null ? r.error : "Load Balancer trả về lỗi",
                                "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    applyClusterSnapshot(null, false);
                    if (showErrorDialog) {
                        Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(MultiMachinePanel.this,
                                "Không kết nối được tới Load Balancer (" + host + ":" + port + "):\n" + c.getMessage(),
                                "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                    }
                } finally {
                    refreshing.set(false);
                }
            }
        }.execute();
    }

    private void addNode() {
        int nextIdx = editedNodes.size() + 1;
        NodeConfig draft = new NodeConfig(nextIdx, "SERVER_" + nextIdx,
                cmbLocalIps.getSelectedItem() != null ? cmbLocalIps.getSelectedItem().toString() : "127.0.0.1",
                9000 + nextIdx, "exam_lite_db_" + nextIdx);
        NodeConfig created = showNodeDialog("Thêm máy Server mới", draft);
        if (created == null) {
            return;
        }
        for (NodeConfig existing : editedNodes) {
            if (existing.id.equalsIgnoreCase(created.id)) {
                JOptionPane.showMessageDialog(this, "ID Server '" + created.id + "' đã tồn tại.",
                        "Trùng ID", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        editedNodes.add(created);
        dirtyConfig = true;
        refreshTableRows();
        updateConfigHint();
    }

    private void editSelectedNode() {
        int row = nodeTable.getSelectedRow();
        if (row < 0 || row >= editedNodes.size()) {
            JOptionPane.showMessageDialog(this, "Hãy chọn 1 máy Server trong bảng trước.",
                    "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        NodeConfig old = editedNodes.get(row);
        NodeConfig updated = showNodeDialog("Sửa thông tin kết nối - " + old.id, old);
        if (updated == null) {
            return;
        }
        for (int i = 0; i < editedNodes.size(); i++) {
            if (i != row && editedNodes.get(i).id.equalsIgnoreCase(updated.id)) {
                JOptionPane.showMessageDialog(this, "ID Server '" + updated.id + "' bị trùng với dòng khác.",
                        "Trùng ID", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        editedNodes.set(row, updated);
        dirtyConfig = true;
        pingResults.remove(old.id);
        refreshTableRows();
        updateConfigHint();
    }

    private void removeSelectedNode() {
        int row = nodeTable.getSelectedRow();
        if (row < 0 || row >= editedNodes.size()) {
            JOptionPane.showMessageDialog(this, "Hãy chọn 1 máy Server trong bảng trước.",
                    "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (editedNodes.size() <= 1) {
            JOptionPane.showMessageDialog(this, "Cụm phải có ít nhất 1 máy Server.",
                    "Không thể xóa", JOptionPane.WARNING_MESSAGE);
            return;
        }
        NodeConfig target = editedNodes.get(row);
        if (JOptionPane.showConfirmDialog(this,
                "Xóa " + target.id + " (" + target.host + ":" + target.port + ") khỏi danh sách?",
                "Xác nhận xóa", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            editedNodes.remove(row);
            for (int i = 0; i < editedNodes.size(); i++) {
                editedNodes.get(i).index = i + 1;
            }
            dirtyConfig = true;
            refreshTableRows();
            updateConfigHint();
        }
    }

    private void pingAllNodes() {
        if (!pinging.compareAndSet(false, true)) {
            return;
        }
        List<NodeConfig> snapshot = new ArrayList<>(editedNodes);
        String lbHost = lbHostSupplier.get();
        int lbPort = lbPortSupplier.get();
        boolean useLbCheck = lbConnected;

        btnPingAll.setEnabled(false);
        btnPingAll.setText("Đang kiểm tra...");

        new SwingWorker<Map<String, String>, Void>() {
            @Override
            protected Map<String, String> doInBackground() {
                Map<String, String> res = new HashMap<>();
                for (NodeConfig nc : snapshot) {
                    String directMsg;
                    try {
                        double ms = Net.pingLatencyMs(nc.host, nc.port);
                        directMsg = String.format(Locale.US, "OK (%.2f ms)", ms);
                    } catch (Exception e) {
                        directMsg = "Lỗi: " + (e.getMessage() != null ? e.getMessage() : "Không phản hồi");
                    }

                    if (useLbCheck) {
                        try {
                            Message req = Message.request("CHECK_NODE");
                            req.nodes = List.of(nc);
                            Message r = Net.request(lbHost, lbPort, req);
                            if (Boolean.TRUE.equals(r.ok)) {
                                double lbMs = r.lbTimeMs != null ? r.lbTimeMs : 0.0;
                                res.put(nc.id, String.format(Locale.US, "OK (LB→Server: %.2f ms)", lbMs));
                            } else {
                                res.put(nc.id, "Lỗi từ LB: " + r.error);
                            }
                        } catch (Exception e) {
                            res.put(nc.id, directMsg);
                        }
                    } else {
                        res.put(nc.id, directMsg);
                    }
                }
                return res;
            }

            @Override
            protected void done() {
                try {
                    pingResults.clear();
                    pingResults.putAll(get());
                    refreshTableRows();
                } catch (Exception ignored) {
                } finally {
                    pinging.set(false);
                    btnPingAll.setEnabled(true);
                    btnPingAll.setText("Kiểm tra Ping tất cả");
                }
            }
        }.execute();
    }

    private void applyNodesToLb() {
        if (editedNodes.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Danh sách máy Server đang trống.",
                    "Cảnh báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String lbHost = lbHostSupplier.get();
        int lbPort = lbPortSupplier.get();
        List<NodeConfig> payload = new ArrayList<>();
        for (int i = 0; i < editedNodes.size(); i++) {
            NodeConfig src = editedNodes.get(i);
            payload.add(new NodeConfig(i + 1, src.id, src.host, src.port, src.dbName));
        }

        btnApplyLb.setEnabled(false);
        new SwingWorker<Message, Void>() {
            @Override
            protected Message doInBackground() throws Exception {
                Message req = Message.request("SET_NODES");
                req.nodes = payload;
                return Net.request(lbHost, lbPort, req);
            }

            @Override
            protected void done() {
                try {
                    Message r = get();
                    if (Boolean.TRUE.equals(r.ok)) {
                        dirtyConfig = false;
                        prefs.put(PREF_NODES_JSON, Json.toLine(payload));
                        applyClusterSnapshot(r, true);
                        onClusterUpdated.accept(r);
                        updateConfigHint();
                        JOptionPane.showMessageDialog(MultiMachinePanel.this,
                                r.info != null ? r.info : "Đã cập nhật danh sách máy lên Load Balancer!",
                                "Áp dụng thành công", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(MultiMachinePanel.this,
                                r.error != null ? r.error : "Không áp dụng được cấu hình",
                                "Lỗi", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(MultiMachinePanel.this,
                            "Không kết nối được Load Balancer (" + lbHost + ":" + lbPort + "):\n" + c.getMessage(),
                            "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                } finally {
                    btnApplyLb.setEnabled(true);
                }
            }
        }.execute();
    }

    private void reloadNodesFromLb() {
        dirtyConfig = false;
        pingResults.clear();
        updateConfigHint();
        refreshFromLb(true);
    }

    private void savePreset() {
        prefs.put(PREF_LB_HOST, txtLbHost.getText().trim());
        try {
            prefs.putInt(PREF_LB_PORT, Integer.parseInt(txtLbPort.getText().trim()));
        } catch (NumberFormatException ignored) {
        }
        prefs.put(PREF_NODES_JSON, Json.toLine(editedNodes));
        lblConfigHint.setText("Đã lưu cấu hình " + editedNodes.size() + " máy cho lần mở sau.");
        lblConfigHint.setForeground(COLOR_GREEN);
    }

    private void resetDefaultNodes() {
        editedNodes.clear();
        for (NodeInfo ni : Config.nodes()) {
            editedNodes.add(NodeConfig.fromNodeInfo(ni));
        }
        dirtyConfig = true;
        pingResults.clear();
        refreshTableRows();
        updateConfigHint();
    }

    private NodeConfig showNodeDialog(String title, NodeConfig src) {
        JTextField txtId = new JTextField(src.id);
        JTextField txtHost = new JTextField(src.host);
        JTextField txtPort = new JTextField(String.valueOf(src.port));
        JTextField txtDb = new JTextField(src.dbName);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        form.add(new JLabel("ID Server (vd: SERVER_1):"));
        form.add(txtId);
        form.add(new JLabel("IP / Host máy (vd: 192.168.1.15):"));
        form.add(txtHost);
        form.add(new JLabel("Cổng TCP (vd: 9001):"));
        form.add(txtPort);
        form.add(new JLabel("Tên CSDL MySQL:"));
        form.add(txtDb);

        if (JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        String id = txtId.getText().trim();
        String host = txtHost.getText().trim();
        String db = txtDb.getText().trim();
        int port;
        try {
            port = Integer.parseInt(txtPort.getText().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("range");
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cổng phải là số nguyên từ 1 đến 65535.",
                    "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        if (id.isEmpty() || host.isEmpty()) {
            JOptionPane.showMessageDialog(this, "ID Server và IP/Host không được để trống.",
                    "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        if (db.isEmpty()) {
            db = "exam_lite_db_" + Math.max(1, src.index);
        }
        return new NodeConfig(src.index, id, host, port, db);
    }

    private void refreshTableRows() {
        Map<String, NodeStatus> statusById = new HashMap<>();
        for (NodeStatus ns : liveNodes) {
            statusById.put(ns.id, ns);
        }

        nodeModel.setRowCount(0);
        for (int i = 0; i < editedNodes.size(); i++) {
            NodeConfig nc = editedNodes.get(i);
            NodeStatus live = statusById.get(nc.id);
            boolean sameEndpoint = live != null
                    && nc.host.equals(live.host != null ? live.host : nc.host)
                    && nc.port == live.port;

            String lbState;
            String roleNote;
            if (!lbConnected) {
                lbState = "LB ngoại tuyến";
                roleNote = "Chưa kết nối Load Balancer";
            } else if (sameEndpoint) {
                lbState = live.alive ? "ĐANG CHẠY" : "TẮT";
                roleNote = (live.transferStatus != null ? live.transferStatus : "")
                        + (live.role != null ? " | " + live.role : "");
            } else {
                lbState = "Chưa áp dụng";
                roleNote = "Khác cấu hình hiện tại trên Load Balancer";
            }

            String pingMsg = pingResults.getOrDefault(nc.id,
                    sameEndpoint && live.alive
                            ? String.format(Locale.US, "OK (HB %.2f ms)", live.heartbeatLatencyMs)
                            : "Chưa kiểm tra");

            nodeModel.addRow(new Object[]{
                    i + 1,
                    nc.id,
                    nc.host,
                    nc.port,
                    nc.dbName,
                    lbState,
                    pingMsg,
                    roleNote
            });
        }
        topologyCanvas.repaint();
    }

    private void updateConfigHint() {
        if (dirtyConfig) {
            lblConfigHint.setText("● Có thay đổi chưa áp dụng — bấm 'Áp dụng lên Load Balancer'");
            lblConfigHint.setForeground(COLOR_ORANGE);
        } else if (lbConnected) {
            lblConfigHint.setText("● Cấu hình đang đồng bộ với Load Balancer");
            lblConfigHint.setForeground(COLOR_GREEN);
        } else {
            lblConfigHint.setText("● Nhập IP Load Balancer ở trên rồi bấm 'Kết nối LB'");
            lblConfigHint.setForeground(TEXT_MUTED);
        }
    }

    /** Vẽ sơ đồ mạng trực quan: Client -> Load Balancer -> Các máy Server. */
    private class TopologyCanvas extends JPanel {
        TopologyCanvas() {
            setBackground(new Color(250, 252, 255));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int padX = Math.max(16, w / 28);
            int padY = 12;

            int clientW = Math.min(205, Math.max(150, w / 5));
            int lbW = Math.min(225, Math.max(170, w / 4));
            int srvW = Math.min(340, Math.max(220, w / 3));

            int clientX = padX;
            int lbX = Math.max(clientX + clientW + 48, (w - lbW - srvW - padX) / 2 + clientW / 2 - 20);
            int srvX = Math.max(lbX + lbW + 64, w - padX - srvW);
            if (srvX + srvW > w - 10) {
                srvX = w - 10 - srvW;
                lbX = Math.max(clientX + clientW + 30, (clientX + clientW + srvX - lbW) / 2);
            }

            int boxH = 104;
            int clientY = Math.max(padY, (h - boxH) / 2);
            int lbY = Math.max(padY, (h - boxH) / 2);

            List<NodeStatus> displayNodes = buildDisplayNodes();
            int n = Math.max(1, displayNodes.size());
            int availH = Math.max(120, h - padY * 2);
            int gap = 8;
            int srvH = Math.max(38, Math.min(54, (availH - (n - 1) * gap) / n));
            int totalSrvH = n * srvH + (n - 1) * gap;
            int srvStartY = Math.max(padY, (h - totalSrvH) / 2);

            String targetText = activeTargetSupplier.get();
            boolean directServerMode = targetText != null && !targetText.startsWith("Load Balancer");

            // Draw lines first so boxes sit cleanly on top
            int cOutX = clientX + clientW;
            int cOutY = clientY + boxH / 2;
            int lbInX = lbX;
            int lbInY = lbY + boxH / 2;
            int lbOutX = lbX + lbW;
            int lbOutY = lbY + boxH / 2;

            // Client -> LB (or direct server highlight)
            Color clientLineColor = directServerMode
                    ? new Color(140, 150, 165)
                    : (lbConnected ? COLOR_BLUE : COLOR_RED);
            drawArrowLine(g2, cOutX, cOutY, lbInX, lbInY, clientLineColor, !lbConnected && !directServerMode,
                    directServerMode ? "Bypass" : "TCP JSON");

            // LB -> Each Server
            for (int i = 0; i < displayNodes.size(); i++) {
                NodeStatus ns = displayNodes.get(i);
                int sy = srvStartY + i * (srvH + gap);
                int sInY = sy + srvH / 2;

                if (lbConnected && ns.alive) {
                    String edgeLbl = String.format(Locale.US, "%.0f%%", ns.sharePercent);
                    drawCurveArrow(g2, lbOutX, lbOutY, srvX, sInY, COLOR_GREEN, false, edgeLbl);
                } else {
                    String failLbl = (lbConnected && ns.redirectedTo != null) ? ("→ " + ns.redirectedTo) : "TẮT";
                    drawCurveArrow(g2, lbOutX, lbOutY, srvX, sInY,
                            lbConnected ? COLOR_RED : new Color(175, 180, 190), true, failLbl);
                }

                if (directServerMode && targetText.startsWith(ns.id)) {
                    drawCurveArrow(g2, cOutX, cOutY, srvX, sInY, COLOR_BLUE, false, "Trực tiếp");
                }
            }

            // Draw Client Box
            String clientIp = cmbLocalIps.getSelectedItem() != null ? cmbLocalIps.getSelectedItem().toString() : "127.0.0.1";
            drawCard(g2, clientX, clientY, clientW, boxH, COLOR_BLUE, new Color(239, 246, 255),
                    "MÁY CLIENT", localHostName, "IP LAN: " + clientIp,
                    directServerMode ? "Chế độ: Trực tiếp" : "Chế độ: Qua Load Balancer");

            // Draw LB Box
            String lbHost = lbHostSupplier.get();
            int lbPort = lbPortSupplier.get();
            Color lbBorder = lbConnected ? COLOR_GREEN : COLOR_RED;
            Color lbFill = lbConnected ? new Color(240, 253, 244) : new Color(254, 242, 242);
            String lbLine3 = lbConnected && latestStats != null
                    ? String.format("ONLINE • %d/%d server sống", latestStats.aliveServers, latestStats.totalServers)
                    : "NGOẠI TUYẾN";
            String lbLine4 = lbConnected && latestStats != null && latestStats.lanIps != null && !latestStats.lanIps.isEmpty()
                    ? "LAN LB: " + latestStats.lanIps.get(0) + " | RR"
                    : "Thuật toán: Round Robin";
            drawCard(g2, lbX, lbY, lbW, boxH, lbBorder, lbFill,
                    "LOAD BALANCER", lbHost + ":" + lbPort, lbLine3, lbLine4);

            // Draw Server Boxes
            for (int i = 0; i < displayNodes.size(); i++) {
                NodeStatus ns = displayNodes.get(i);
                int sy = srvStartY + i * (srvH + gap);
                drawServerCard(g2, srvX, sy, srvW, srvH, ns);
            }

            g2.dispose();
        }

        private List<NodeStatus> buildDisplayNodes() {
            if (lbConnected && !dirtyConfig && !liveNodes.isEmpty()) {
                return liveNodes;
            }
            Map<String, NodeStatus> liveMap = new HashMap<>();
            for (NodeStatus ns : liveNodes) {
                liveMap.put(ns.id, ns);
            }
            List<NodeStatus> list = new ArrayList<>();
            for (NodeConfig nc : editedNodes) {
                NodeStatus match = liveMap.get(nc.id);
                if (match != null && nc.host.equals(match.host) && nc.port == match.port) {
                    list.add(match);
                } else {
                    NodeStatus placeholder = new NodeStatus(nc.id, nc.port, false, 0);
                    placeholder.host = nc.host;
                    placeholder.dbName = nc.dbName;
                    placeholder.transferStatus = lbConnected ? "Chưa áp dụng" : "Chưa kết nối LB";
                    list.add(placeholder);
                }
            }
            return list;
        }

        private void drawCard(Graphics2D g2, int x, int y, int w, int h,
                              Color border, Color bg, String title, String l1, String l2, String l3) {
            g2.setColor(bg);
            g2.fillRoundRect(x, y, w, h, 12, 12);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1.8f));
            g2.drawRoundRect(x, y, w, h, 12, 12);

            g2.setFont(getFont().deriveFont(Font.BOLD, 12f));
            g2.drawString(clipText(g2.getFontMetrics(), title, w - 16), x + 10, y + 20);

            g2.setColor(new Color(30, 41, 59));
            g2.setFont(getFont().deriveFont(Font.BOLD, 11.5f));
            g2.drawString(clipText(g2.getFontMetrics(), l1, w - 16), x + 10, y + 41);

            g2.setFont(getFont().deriveFont(Font.PLAIN, 11f));
            g2.setColor(TEXT_MUTED);
            g2.drawString(clipText(g2.getFontMetrics(), l2, w - 16), x + 10, y + 61);
            g2.drawString(clipText(g2.getFontMetrics(), l3, w - 16), x + 10, y + 81);
        }

        private void drawServerCard(Graphics2D g2, int x, int y, int w, int h, NodeStatus ns) {
            boolean alive = lbConnected && ns.alive;
            Color border = alive ? COLOR_GREEN : (lbConnected ? COLOR_RED : new Color(160, 170, 185));
            Color bg = alive ? new Color(240, 253, 244) : (lbConnected ? new Color(254, 242, 242) : new Color(245, 247, 250));

            g2.setColor(bg);
            g2.fillRoundRect(x, y, w, h, 10, 10);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(ns.nextInQueue && alive ? 2.2f : 1.4f));
            g2.drawRoundRect(x, y, w, h, 10, 10);

            String title = (ns.nextInQueue && alive ? "▶ " : "") + ns.id
                    + " (" + (ns.host != null ? ns.host : "?") + ":" + ns.port + ")";
            String badge = alive ? "ĐANG CHẠY" : (lbConnected ? "TẮT" : "?");

            g2.setFont(getFont().deriveFont(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            int bw = fm.stringWidth(badge) + 12;
            g2.setColor(border);
            g2.fillRoundRect(x + w - bw - 8, y + 6, bw, 17, 8, 8);
            g2.setColor(Color.WHITE);
            g2.drawString(badge, x + w - bw - 2, y + 19);

            g2.setColor(new Color(25, 35, 50));
            g2.drawString(clipText(fm, title, w - bw - 22), x + 10, y + 19);

            String detail = alive
                    ? String.format(Locale.US, "DB: %s  |  %.1f%% (%d req)  |  HB %.1fms",
                    ns.dbName != null ? ns.dbName : "-", ns.sharePercent, ns.requests, ns.heartbeatLatencyMs)
                    : String.format("DB: %s  |  %s",
                    ns.dbName != null ? ns.dbName : "-",
                    ns.transferStatus != null ? ns.transferStatus : "Ngừng hoạt động");
            g2.setFont(getFont().deriveFont(Font.PLAIN, 10.8f));
            g2.setColor(alive ? TEXT_MUTED : border);
            g2.drawString(clipText(g2.getFontMetrics(), detail, w - 18), x + 10, y + h - 8);
        }

        private void drawArrowLine(Graphics2D g2, int x1, int y1, int x2, int y2,
                                   Color c, boolean dashed, String label) {
            Stroke old = g2.getStroke();
            g2.setColor(c);
            g2.setStroke(dashed
                    ? new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[]{6, 5}, 0)
                    : new BasicStroke(2.0f));
            g2.drawLine(x1, y1, x2 - 6, y2);
            drawArrowHead(g2, x2, y2, Math.atan2(y2 - y1, x2 - x1), c);
            if (label != null && !label.isEmpty()) {
                g2.setFont(getFont().deriveFont(Font.BOLD, 10.5f));
                int lx = (x1 + x2) / 2 - g2.getFontMetrics().stringWidth(label) / 2;
                g2.drawString(label, lx, (y1 + y2) / 2 - 6);
            }
            g2.setStroke(old);
        }

        private void drawCurveArrow(Graphics2D g2, int x1, int y1, int x2, int y2,
                                    Color c, boolean dashed, String label) {
            Stroke old = g2.getStroke();
            g2.setColor(c);
            g2.setStroke(dashed
                    ? new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, new float[]{5, 5}, 0)
                    : new BasicStroke(1.9f));
            int cx = (x1 + x2) / 2;
            CubicCurve2D curve = new CubicCurve2D.Float(x1, y1, cx, y1, cx, y2, x2 - 5, y2);
            g2.draw(curve);
            drawArrowHead(g2, x2, y2, 0, c);
            if (label != null && !label.isEmpty()) {
                g2.setFont(getFont().deriveFont(Font.BOLD, 10.5f));
                int lw = g2.getFontMetrics().stringWidth(label);
                int lx = x2 - lw - 12;
                int ly = y2 - 5;
                g2.setColor(new Color(255, 255, 255, 220));
                g2.fillRect(lx - 2, ly - 10, lw + 4, 12);
                g2.setColor(c);
                g2.drawString(label, lx, ly);
            }
            g2.setStroke(old);
        }

        private void drawArrowHead(Graphics2D g2, int x, int y, double angle, Color c) {
            g2.setColor(c);
            int size = 7;
            int x1 = (int) Math.round(x - size * Math.cos(angle - Math.PI / 6));
            int y1 = (int) Math.round(y - size * Math.sin(angle - Math.PI / 6));
            int x2 = (int) Math.round(x - size * Math.cos(angle + Math.PI / 6));
            int y2 = (int) Math.round(y - size * Math.sin(angle + Math.PI / 6));
            g2.fillPolygon(new int[]{x, x1, x2}, new int[]{y, y1, y2}, 3);
        }

        private String clipText(FontMetrics fm, String text, int maxW) {
            if (text == null) {
                return "";
            }
            if (fm.stringWidth(text) <= maxW) {
                return text;
            }
            String s = text;
            while (s.length() > 1 && fm.stringWidth(s + "...") > maxW) {
                s = s.substring(0, s.length() - 1);
            }
            return s + "...";
        }
    }
}
