package vn.edu.hau.exam.ui.view;

import vn.edu.hau.exam.ui.common.UITheme;
import vn.edu.hau.exam.ui.viewmodel.AdminMainViewModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Giao diện Quản trị viên hệ thống (View thuần túy theo mẫu MVVM).
 * Tab 1: Giám sát Cụm máy chủ & Thay đổi Thuật toán điều phối tải.
 * Tab 2: Quản lý Tài khoản người dùng (Thêm / Sửa / Đặt lại mật khẩu / Khóa / Nhập file CSV).
 * Tab 3: Nhật ký hoạt động & Kiểm toán hệ thống.
 */
public class AdminMainFrame extends JFrame {

    private final AdminMainViewModel viewModel;
    private final Runnable onLoggedOut;

    // --- Tab 1: Cụm máy chủ & Điều phối tải ---
    private JLabel currentAlgoLabel;
    private JLabel activeSessionsLabel;
    private JComboBox<AdminMainViewModel.AlgorithmOption> algoSelectorCombo;
    private JTable serverTable;
    private DefaultTableModel serverTableModel;

    // --- Tab 2: Quản lý người dùng ---
    private JTable userTable;
    private DefaultTableModel userTableModel;
    private JComboBox<AdminMainViewModel.RoleFilter> roleFilterCombo;
    private JTextField userSearchField;

    // --- Tab 3: Nhật ký hệ thống ---
    private JComboBox<AdminMainViewModel.LogTypeFilter> logTypeCombo;
    private JTextField logKeywordField;
    private JTable logTable;
    private DefaultTableModel logTableModel;

    private final List<JComponent> serverControls = new ArrayList<>();
    private JDialog activeUserDialog;

    public AdminMainFrame(AdminMainViewModel viewModel, Runnable onLoggedOut) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel must not be null");
        this.onLoggedOut = onLoggedOut;

        initUI();
        bindViewModel();
        viewModel.refreshAll();
    }

    private void initUI() {
        setTitle(viewModel.getWindowTitle());
        setSize(1220, 770);
        setMinimumSize(new Dimension(1050, 680));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel mainPanel = new JPanel(new BorderLayout(0, 16));
        mainPanel.setBackground(UITheme.BG_COLOR);
        mainPanel.setBorder(new EmptyBorder(16, 20, 16, 20));

        // 1. Header trên cùng
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(Color.WHITE);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true),
                new EmptyBorder(12, 16, 12, 16)
        ));

        JLabel userLabel = new JLabel(viewModel.getUserInfoText());
        userLabel.setFont(UITheme.FONT_HEADER);
        userLabel.setForeground(UITheme.TEXT_PRIMARY);

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerRight.setBackground(Color.WHITE);
        JButton logoutBtn = UITheme.createSecondaryButton("Đăng xuất");
        logoutBtn.addActionListener(e -> viewModel.logout());
        headerRight.add(logoutBtn);

        headerPanel.add(userLabel, BorderLayout.WEST);
        headerPanel.add(headerRight, BorderLayout.EAST);
        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // 2. Các Tab chức năng
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(UITheme.FONT_BOLD);
        tabbedPane.addTab("  Giám Sát Cụm Máy Chủ & Điều Phối Tải  ", createClusterTab());
        tabbedPane.addTab("  Quản Lý Tài Khoản Người Dùng  ", createUserManagementTab());
        tabbedPane.addTab("  Nhật Ký & Kiểm Toán Hoạt Động  ", createLogsTab());

        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        setContentPane(mainPanel);

        applyConnectedControls(viewModel.isConnected());
    }

    // =========================================================================
    // TAB 1: GIÁM SÁT CỤM MÁY CHỦ & ĐIỀU PHỐI TẢI
    // =========================================================================

    private JPanel createClusterTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 16));

        JPanel topBox = new JPanel(new BorderLayout(16, 0));
        topBox.setBackground(Color.WHITE);

        JPanel infoCards = new JPanel(new GridLayout(1, 2, 12, 0));
        infoCards.setBackground(Color.WHITE);

        currentAlgoLabel = new JLabel(viewModel.getCurrentAlgorithmText(), SwingConstants.CENTER);
        activeSessionsLabel = new JLabel(viewModel.getActiveSessionsText(), SwingConstants.CENTER);

        infoCards.add(createMiniCard("Thuật Toán Điều Phối Hiện Tại", currentAlgoLabel, UITheme.PRIMARY_COLOR));
        infoCards.add(createMiniCard("Phiên Kết Nối Đang Hoạt Động", activeSessionsLabel, UITheme.SUCCESS_COLOR));
        topBox.add(infoCards, BorderLayout.CENTER);

        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        controlPanel.setBackground(Color.WHITE);
        controlPanel.add(new JLabel("Đổi thuật toán:"));

        algoSelectorCombo = new JComboBox<>(AdminMainViewModel.AlgorithmOption.values());
        algoSelectorCombo.setSelectedItem(viewModel.getSelectedAlgorithm());
        controlPanel.add(algoSelectorCombo);

        JButton applyAlgoBtn = UITheme.createPrimaryButton("Áp Dụng");
        applyAlgoBtn.addActionListener(e -> viewModel.applyAlgorithm(
                (AdminMainViewModel.AlgorithmOption) algoSelectorCombo.getSelectedItem()
        ));
        controlPanel.add(applyAlgoBtn);

        JButton refreshBtn = UITheme.createSecondaryButton("Làm Mới Cụm");
        refreshBtn.addActionListener(e -> viewModel.refreshClusterStatus());
        controlPanel.add(refreshBtn);

        serverControls.add(algoSelectorCombo);
        serverControls.add(applyAlgoBtn);
        serverControls.add(refreshBtn);

        topBox.add(controlPanel, BorderLayout.EAST);
        panel.add(topBox, BorderLayout.NORTH);

        String[] columns = {"Mã máy chủ", "Địa chỉ mạng (Host:Port)", "Trạng thái", "Kết nối hiện thời", "Trọng số cơ sở", "Trọng số hiệu dụng", "Lệch giờ (ms)", "Độ trễ TB (ms)"};
        serverTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        serverTable = new JTable(serverTableModel);
        serverTable.setRowHeight(32);
        serverTable.setFont(UITheme.FONT_BODY);
        serverTable.getTableHeader().setFont(UITheme.FONT_BOLD);

        DefaultTableCellRenderer centerRender = new DefaultTableCellRenderer();
        centerRender.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 0; i < columns.length; i++) {
            if (i != 1) {
                serverTable.getColumnModel().getColumn(i).setCellRenderer(centerRender);
            }
        }

        serverTable.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean focus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(UITheme.FONT_BOLD);
                String st = val != null ? val.toString() : "";
                if (isActiveStatusText(st)) {
                    lbl.setForeground(UITheme.SUCCESS_COLOR);
                    lbl.setText("● Đang hoạt động");
                } else {
                    lbl.setForeground(UITheme.DANGER_COLOR);
                    lbl.setText("● Ngừng hoạt động");
                }
                return lbl;
            }
        });

        panel.add(new JScrollPane(serverTable), BorderLayout.CENTER);
        return panel;
    }

    static boolean isActiveStatusText(String statusText) {
        if (statusText == null) {
            return false;
        }
        String normalized = statusText.trim();
        return "Đang hoạt động".equalsIgnoreCase(normalized)
                || "● Đang hoạt động".equalsIgnoreCase(normalized)
                || "UP".equalsIgnoreCase(normalized);
    }

    // =========================================================================
    // TAB 2: QUẢN LÝ TÀI KHOẢN NGƯỜI DÙNG
    // =========================================================================

    private JPanel createUserManagementTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 12));

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);

        JPanel leftFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftFilters.setBackground(Color.WHITE);
        leftFilters.add(new JLabel("Vai trò:"));
        roleFilterCombo = new JComboBox<>(AdminMainViewModel.RoleFilter.values());
        roleFilterCombo.addActionListener(e -> triggerLoadUsers());
        leftFilters.add(roleFilterCombo);

        leftFilters.add(new JLabel("Tìm kiếm:"));
        userSearchField = new JTextField(15);
        userSearchField.addActionListener(e -> triggerLoadUsers());
        leftFilters.add(userSearchField);

        JButton searchBtn = UITheme.createPrimaryButton("Lọc");
        searchBtn.addActionListener(e -> triggerLoadUsers());
        leftFilters.add(searchBtn);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightActions.setBackground(Color.WHITE);

        JButton addBtn = UITheme.createSuccessButton("+ Thêm Người Dùng");
        addBtn.addActionListener(e -> viewModel.requestAddUser());
        rightActions.add(addBtn);

        JButton editBtn = UITheme.createPrimaryButton("Sửa");
        editBtn.addActionListener(e -> viewModel.requestEditUser());
        rightActions.add(editBtn);

        JButton resetPwdBtn = UITheme.createSecondaryButton("Đặt Lại MK");
        resetPwdBtn.addActionListener(e -> viewModel.requestResetPassword());
        rightActions.add(resetPwdBtn);

        JButton toggleLockBtn = UITheme.createDangerButton("Khóa / Mở Khóa");
        toggleLockBtn.addActionListener(e -> viewModel.requestToggleLockUser());
        rightActions.add(toggleLockBtn);

        JButton importCsvBtn = UITheme.createSecondaryButton("Nhập CSV");
        importCsvBtn.addActionListener(e -> chooseCsvFileToImport());
        rightActions.add(importCsvBtn);

        serverControls.add(roleFilterCombo);
        serverControls.add(userSearchField);
        serverControls.add(searchBtn);
        serverControls.add(addBtn);
        serverControls.add(editBtn);
        serverControls.add(resetPwdBtn);
        serverControls.add(toggleLockBtn);
        serverControls.add(importCsvBtn);

        topBar.add(leftFilters, BorderLayout.WEST);
        topBar.add(rightActions, BorderLayout.EAST);
        panel.add(topBar, BorderLayout.NORTH);

        String[] cols = {"Mã ID", "Tên đăng nhập", "Họ và tên", "Email", "Vai trò", "Lớp", "Trạng thái", "Phiên bản"};
        userTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        userTable = new JTable(userTableModel);
        userTable.setRowHeight(30);
        userTable.setFont(UITheme.FONT_BODY);
        userTable.getTableHeader().setFont(UITheme.FONT_BOLD);
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userTable.getSelectionModel().addListSelectionListener(e -> viewModel.selectUserRow(userTable.getSelectedRow()));

        DefaultTableCellRenderer centerRender = new DefaultTableCellRenderer();
        centerRender.setHorizontalAlignment(JLabel.CENTER);
        userTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        userTable.getColumnModel().getColumn(0).setCellRenderer(centerRender);
        userTable.getColumnModel().getColumn(1).setPreferredWidth(110);
        userTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        userTable.getColumnModel().getColumn(3).setPreferredWidth(180);
        userTable.getColumnModel().getColumn(4).setPreferredWidth(110);
        userTable.getColumnModel().getColumn(4).setCellRenderer(centerRender);
        userTable.getColumnModel().getColumn(5).setPreferredWidth(90);
        userTable.getColumnModel().getColumn(5).setCellRenderer(centerRender);
        userTable.getColumnModel().getColumn(6).setPreferredWidth(110);
        userTable.getColumnModel().getColumn(6).setCellRenderer(centerRender);
        userTable.getColumnModel().getColumn(7).setPreferredWidth(70);
        userTable.getColumnModel().getColumn(7).setCellRenderer(centerRender);

        panel.add(new JScrollPane(userTable), BorderLayout.CENTER);
        return panel;
    }

    // =========================================================================
    // TAB 3: NHẬT KÝ & KIỂM TOÁN HOẠT ĐỘNG
    // =========================================================================

    private JPanel createLogsTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 12));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterBar.setBackground(Color.WHITE);

        filterBar.add(new JLabel("Loại nhật ký:"));
        logTypeCombo = new JComboBox<>(AdminMainViewModel.LogTypeFilter.values());
        logTypeCombo.addActionListener(e -> triggerLoadLogs());
        filterBar.add(logTypeCombo);

        filterBar.add(new JLabel("Từ khóa:"));
        logKeywordField = new JTextField(16);
        logKeywordField.addActionListener(e -> triggerLoadLogs());
        filterBar.add(logKeywordField);

        JButton queryBtn = UITheme.createPrimaryButton("Truy Vấn");
        queryBtn.addActionListener(e -> triggerLoadLogs());
        filterBar.add(queryBtn);

        serverControls.add(logTypeCombo);
        serverControls.add(logKeywordField);
        serverControls.add(queryBtn);

        panel.add(filterBar, BorderLayout.NORTH);

        String[] cols = {"Thời gian", "Loại", "Mã yêu cầu", "Tài khoản", "Hành động / Sự kiện", "Máy chủ đích", "Trạng thái", "Chi tiết"};
        logTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        logTable = new JTable(logTableModel);
        logTable.setRowHeight(28);
        logTable.setFont(UITheme.FONT_BODY);
        logTable.getTableHeader().setFont(UITheme.FONT_BOLD);

        panel.add(new JScrollPane(logTable), BorderLayout.CENTER);
        return panel;
    }

    private void bindViewModel() {
        viewModel.addPropertyChangeListener(evt -> SwingUtilities.invokeLater(() -> onViewModelChanged(evt)));
    }

    private void onViewModelChanged(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case AdminMainViewModel.PROP_WINDOW_TITLE ->
                    setTitle(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case AdminMainViewModel.PROP_CONNECTED ->
                    applyConnectedControls(Boolean.TRUE.equals(evt.getNewValue()));
            case AdminMainViewModel.PROP_CURRENT_ALGORITHM_TEXT ->
                    currentAlgoLabel.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case AdminMainViewModel.PROP_SELECTED_ALGORITHM -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.AlgorithmOption opt) {
                    algoSelectorCombo.setSelectedItem(opt);
                }
            }
            case AdminMainViewModel.PROP_ACTIVE_SESSIONS_TEXT ->
                    activeSessionsLabel.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "0");
            case AdminMainViewModel.PROP_SERVER_ROWS -> {
                @SuppressWarnings("unchecked")
                List<AdminMainViewModel.ServerNodeRow> rows = (List<AdminMainViewModel.ServerNodeRow>) evt.getNewValue();
                populateServerTable(rows);
            }
            case AdminMainViewModel.PROP_USER_ROWS -> {
                @SuppressWarnings("unchecked")
                List<AdminMainViewModel.UserRow> rows = (List<AdminMainViewModel.UserRow>) evt.getNewValue();
                populateUserTable(rows);
            }
            case AdminMainViewModel.PROP_LOG_ROWS -> {
                @SuppressWarnings("unchecked")
                List<AdminMainViewModel.LogRow> rows = (List<AdminMainViewModel.LogRow>) evt.getNewValue();
                populateLogTable(rows);
            }
            case AdminMainViewModel.PROP_INFO_MESSAGE -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                }
            }
            case AdminMainViewModel.PROP_WARNING_MESSAGE -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case AdminMainViewModel.PROP_ERROR_MESSAGE -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case AdminMainViewModel.PROP_OPEN_ADD_USER_DIALOG -> showAddUserDialog();
            case AdminMainViewModel.PROP_OPEN_EDIT_USER_DIALOG -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.UserEditFormData formData) {
                    showEditUserDialog(formData);
                }
            }
            case AdminMainViewModel.PROP_USER_DIALOG_SUCCESS -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    Component parent = activeUserDialog != null ? activeUserDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                    if (activeUserDialog != null) {
                        activeUserDialog.dispose();
                        activeUserDialog = null;
                    }
                }
            }
            case AdminMainViewModel.PROP_USER_DIALOG_WARNING -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    Component parent = activeUserDialog != null ? activeUserDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case AdminMainViewModel.PROP_USER_DIALOG_ERROR -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.DialogMessage msg) {
                    Component parent = activeUserDialog != null ? activeUserDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case AdminMainViewModel.PROP_RESET_PASSWORD_PROMPT -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.ResetPasswordPrompt prompt) {
                    String newPass = JOptionPane.showInputDialog(this,
                            "Nhập mật khẩu mới cho tài khoản '" + prompt.username() + "':",
                            prompt.defaultPassword());
                    if (newPass != null) {
                        viewModel.confirmResetPassword(prompt.userId(), prompt.username(), newPass);
                    }
                }
            }
            case AdminMainViewModel.PROP_LOCK_USER_CONFIRM -> {
                if (evt.getNewValue() instanceof AdminMainViewModel.LockUserConfirmation confirm) {
                    int choice = JOptionPane.showConfirmDialog(this,
                            "Bạn có chắc chắn muốn " + confirm.actionText() + " tài khoản: " + confirm.username() + "?",
                            "Xác nhận thay đổi trạng thái", JOptionPane.YES_NO_OPTION);
                    if (choice == JOptionPane.YES_OPTION) {
                        viewModel.confirmToggleLockUser(confirm.userId(), confirm.targetLocked());
                    }
                }
            }
            case AdminMainViewModel.PROP_LOGGED_OUT -> {
                if (Boolean.TRUE.equals(evt.getNewValue())) {
                    dispose();
                    if (onLoggedOut != null) {
                        onLoggedOut.run();
                    }
                }
            }
            default -> {
            }
        }
    }

    private void triggerLoadUsers() {
        AdminMainViewModel.RoleFilter filter = (AdminMainViewModel.RoleFilter) roleFilterCombo.getSelectedItem();
        viewModel.loadUsers(filter, userSearchField.getText());
    }

    private void triggerLoadLogs() {
        AdminMainViewModel.LogTypeFilter filter = (AdminMainViewModel.LogTypeFilter) logTypeCombo.getSelectedItem();
        viewModel.loadLogs(filter, logKeywordField.getText());
    }

    private void applyConnectedControls(boolean connected) {
        for (JComponent comp : serverControls) {
            if (comp != null) {
                comp.setEnabled(connected);
            }
        }
    }

    private void populateServerTable(List<AdminMainViewModel.ServerNodeRow> rows) {
        serverTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (AdminMainViewModel.ServerNodeRow row : rows) {
            serverTableModel.addRow(new Object[]{
                    row.serverId(),
                    row.endpoint(),
                    row.statusText(),
                    row.activeConnections(),
                    row.baseWeight(),
                    row.effectiveWeight(),
                    row.clockSkewMs(),
                    row.avgResponseTimeMs()
            });
        }
    }

    private void populateUserTable(List<AdminMainViewModel.UserRow> rows) {
        userTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (AdminMainViewModel.UserRow row : rows) {
            userTableModel.addRow(new Object[]{
                    row.id(),
                    row.username(),
                    row.fullName(),
                    row.email(),
                    row.roleLabel(),
                    row.className(),
                    row.statusLabel(),
                    row.version()
            });
        }
    }

    private void populateLogTable(List<AdminMainViewModel.LogRow> rows) {
        logTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (AdminMainViewModel.LogRow row : rows) {
            logTableModel.addRow(new Object[]{
                    row.timeText(),
                    row.logType(),
                    row.id(),
                    row.userId(),
                    row.action(),
                    row.targetServer(),
                    row.status(),
                    row.details()
            });
        }
    }

    private void showAddUserDialog() {
        JDialog dialog = new JDialog(this, "Thêm Người Dùng Mới", true);
        dialog.setSize(440, 360);
        dialog.setLocationRelativeTo(this);
        trackUserDialog(dialog);

        JPanel form = new JPanel(new GridLayout(6, 2, 8, 10));
        form.setBorder(new EmptyBorder(16, 20, 16, 20));
        form.setBackground(Color.WHITE);

        JTextField uField = new JTextField();
        JPasswordField pField = new JPasswordField("123456");
        JTextField fField = new JTextField();
        JTextField eField = new JTextField();
        JComboBox<AdminMainViewModel.UserRoleOption> rCombo = new JComboBox<>(AdminMainViewModel.UserRoleOption.values());
        JTextField cField = new JTextField("CNTT-01");

        form.add(new JLabel("Tên đăng nhập:")); form.add(uField);
        form.add(new JLabel("Mật khẩu ban đầu:")); form.add(pField);
        form.add(new JLabel("Họ và tên:")); form.add(fField);
        form.add(new JLabel("Email:")); form.add(eField);
        form.add(new JLabel("Vai trò:")); form.add(rCombo);
        form.add(new JLabel("Lớp (nếu là SV):")); form.add(cField);

        JButton saveBtn = UITheme.createPrimaryButton("Lưu Người Dùng");
        saveBtn.addActionListener(e -> viewModel.createUser(
                uField.getText(),
                new String(pField.getPassword()),
                fField.getText(),
                eField.getText(),
                (AdminMainViewModel.UserRoleOption) rCombo.getSelectedItem(),
                cField.getText()
        ));

        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setBackground(Color.WHITE);
        wrap.add(form, BorderLayout.CENTER);
        JPanel btm = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btm.setBackground(Color.WHITE);
        btm.add(saveBtn);
        wrap.add(btm, BorderLayout.SOUTH);

        dialog.setContentPane(wrap);
        dialog.setVisible(true);
    }

    private void showEditUserDialog(AdminMainViewModel.UserEditFormData formData) {
        JDialog dialog = new JDialog(this, "Sửa Người Dùng - " + formData.username(), true);
        dialog.setSize(440, 320);
        dialog.setLocationRelativeTo(this);
        trackUserDialog(dialog);

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 10));
        form.setBorder(new EmptyBorder(16, 20, 16, 20));
        form.setBackground(Color.WHITE);

        JTextField fField = new JTextField(formData.fullName());
        JTextField eField = new JTextField(formData.email());
        JComboBox<AdminMainViewModel.UserRoleOption> rCombo = new JComboBox<>(AdminMainViewModel.UserRoleOption.values());
        rCombo.setSelectedItem(formData.roleOption());
        JTextField cField = new JTextField(formData.className());

        form.add(new JLabel("Họ và tên:")); form.add(fField);
        form.add(new JLabel("Email:")); form.add(eField);
        form.add(new JLabel("Vai trò:")); form.add(rCombo);
        form.add(new JLabel("Lớp:")); form.add(cField);

        JButton saveBtn = UITheme.createPrimaryButton("Cập Nhật");
        saveBtn.addActionListener(e -> viewModel.updateUser(
                formData.id(),
                fField.getText(),
                eField.getText(),
                (AdminMainViewModel.UserRoleOption) rCombo.getSelectedItem(),
                cField.getText()
        ));

        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setBackground(Color.WHITE);
        wrap.add(form, BorderLayout.CENTER);
        JPanel btm = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btm.setBackground(Color.WHITE);
        btm.add(saveBtn);
        wrap.add(btm, BorderLayout.SOUTH);

        dialog.setContentPane(wrap);
        dialog.setVisible(true);
    }

    private void trackUserDialog(JDialog dialog) {
        this.activeUserDialog = dialog;
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (activeUserDialog == dialog) {
                    activeUserDialog = null;
                }
            }
        });
    }

    private void chooseCsvFileToImport() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Chọn file danh sách tài khoản CSV");
        int res = fileChooser.showOpenDialog(this);
        if (res != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File csvFile = fileChooser.getSelectedFile();
        if (csvFile != null) {
            viewModel.importUsersFromCsv(csvFile.toPath());
        }
    }

    private JPanel createMiniCard(String title, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(new Color(250, 250, 250));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1),
                        new EmptyBorder(10, 12, 10, 12)
                )
        ));

        JLabel tLbl = new JLabel(title, SwingConstants.CENTER);
        tLbl.setFont(UITheme.FONT_SMALL);
        tLbl.setForeground(UITheme.TEXT_SECONDARY);

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        valueLabel.setForeground(accentColor);

        card.add(tLbl, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void dispose() {
        viewModel.dispose();
        super.dispose();
    }
}
