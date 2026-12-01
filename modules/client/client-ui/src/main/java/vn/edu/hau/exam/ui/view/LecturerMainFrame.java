package vn.edu.hau.exam.ui.view;

import vn.edu.hau.exam.ui.common.UITheme;
import vn.edu.hau.exam.ui.viewmodel.LecturerMainViewModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TableModelEvent;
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
 * Giao diện Quản trị dành cho Giảng viên (View thuần túy theo mẫu MVVM).
 * Tab 1: Quản lý Môn thi.
 * Tab 2: Ngân hàng Câu hỏi.
 * Tab 3: Tạo Ca thi & Giám sát trực tiếp.
 * Tab 4: Bảng điểm & Thống kê kết quả thi.
 * Tab 5: Phê duyệt thi lại.
 */
public class LecturerMainFrame extends JFrame {

    private static final String ALL_SUBJECTS_LABEL = "TẤT CẢ";

    private final LecturerMainViewModel viewModel;
    private final Runnable onLoggedOut;

    // --- Tab 1: Quản lý môn thi ---
    private JTable subjectTable;
    private DefaultTableModel subjectTableModel;

    // --- Tab 2: Ngân hàng câu hỏi ---
    private JTable questionTable;
    private DefaultTableModel questionTableModel;
    private JTextField qSearchField;
    private JComboBox<String> qSubjectCombo;
    private JComboBox<LecturerMainViewModel.DifficultyFilter> qDifficultyCombo;

    // --- Tab 3: Tạo ca thi & Giám sát ---
    private JTextField examTitleField;
    private JComboBox<String> examSubjectCombo;
    private JSpinner examDurationSpinner;
    private JComboBox<LecturerMainViewModel.ExamTypeOption> examTypeCombo;
    private JTable examQuestionPickTable;
    private DefaultTableModel examQuestionPickTableModel;
    private JLabel selectedQuestionCountLabel;

    private JTextField monitorExamIdField;
    private JLabel totalAssignedLabel;
    private JLabel notStartedLabel;
    private JLabel inProgressLabel;
    private JLabel submittedLabel;
    private JLabel readinessStatusLabel;

    // --- Tab 4: Bảng điểm & Thống kê ---
    private JTextField scoreExamIdField;
    private JTable scoreTable;
    private DefaultTableModel scoreTableModel;
    private JLabel avgScoreLabel;
    private JLabel highestScoreLabel;
    private JLabel lowestScoreLabel;
    private JLabel distributionLabel;
    private JProgressBar exportProgressBar;
    private JButton exportCsvButton;

    // --- Tab 5: Phê duyệt thi lại ---
    private JTable retakeTable;
    private DefaultTableModel retakeTableModel;
    private JComboBox<LecturerMainViewModel.RetakeFilter> retakeStatusFilterCombo;
    private JButton approveRetakeBtn;
    private JButton rejectRetakeBtn;
    private JButton refreshRetakeBtn;

    private final List<JComponent> serverControls = new ArrayList<>();
    private JDialog activeSubDialog;
    private boolean updatingSubjectCombos = false;
    private boolean updatingExamPickTable = false;

    public LecturerMainFrame(LecturerMainViewModel viewModel, Runnable onLoggedOut) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel must not be null");
        this.onLoggedOut = onLoggedOut;

        initUI();
        bindViewModel();
        viewModel.initialize();
    }

    private void initUI() {
        setTitle(viewModel.getWindowTitle());
        setSize(1220, 780);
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

        // 2. Các Tab nghiệp vụ
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(UITheme.FONT_BOLD);
        tabbedPane.addTab("  1. Quản Lý Môn Thi  ", createSubjectManagementTab());
        tabbedPane.addTab("  2. Ngân Hàng Câu Hỏi  ", createQuestionBankTab());
        tabbedPane.addTab("  3. Tạo Ca Thi & Giám Sát  ", createExamMonitorTab());
        tabbedPane.addTab("  4. Bảng Điểm & Thống Kê  ", createScoresStatsTab());
        tabbedPane.addTab("  5. Phê Duyệt Thi Lại  ", createRetakeApprovalTab());

        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        setContentPane(mainPanel);

        applyConnectedControls(viewModel.isConnected());
    }

    // =========================================================================
    // TAB 1: QUẢN LÝ MÔN THI
    // =========================================================================

    private JPanel createSubjectManagementTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 14));

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);

        JLabel tabTitle = new JLabel("Danh Mục Các Môn Thi Trong Hệ Thống");
        tabTitle.setFont(UITheme.FONT_HEADER);
        tabTitle.setForeground(UITheme.PRIMARY_COLOR);
        topBar.add(tabTitle, BorderLayout.WEST);

        JPanel actionGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionGroup.setBackground(Color.WHITE);

        JButton addSubjectBtn = UITheme.createSuccessButton("+ Thêm Môn Thi Mới");
        addSubjectBtn.addActionListener(e -> viewModel.requestAddSubject());
        actionGroup.add(addSubjectBtn);

        JButton deleteSubjectBtn = UITheme.createDangerButton("Xóa Môn Thi");
        deleteSubjectBtn.addActionListener(e -> viewModel.requestDeleteSubject());
        actionGroup.add(deleteSubjectBtn);

        JButton refreshBtn = UITheme.createSecondaryButton("Làm Mới");
        refreshBtn.addActionListener(e -> viewModel.loadSubjects());
        actionGroup.add(refreshBtn);

        topBar.add(actionGroup, BorderLayout.EAST);
        panel.add(topBar, BorderLayout.NORTH);

        String[] columns = {"Mã môn", "Tên môn thi", "Mô tả môn thi"};
        subjectTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        subjectTable = new JTable(subjectTableModel);
        subjectTable.setRowHeight(32);
        subjectTable.setFont(UITheme.FONT_BODY);
        subjectTable.getTableHeader().setFont(UITheme.FONT_BOLD);
        subjectTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        subjectTable.getSelectionModel().addListSelectionListener(e -> viewModel.selectSubjectRow(subjectTable.getSelectedRow()));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        subjectTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        subjectTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        subjectTable.getColumnModel().getColumn(1).setPreferredWidth(280);
        subjectTable.getColumnModel().getColumn(2).setPreferredWidth(550);

        panel.add(new JScrollPane(subjectTable), BorderLayout.CENTER);
        return panel;
    }

    // =========================================================================
    // TAB 2: NGÂN HÀNG CÂU HỎI
    // =========================================================================

    private JPanel createQuestionBankTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 12));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterBar.setBackground(Color.WHITE);

        filterBar.add(new JLabel("Môn thi:"));
        qSubjectCombo = new JComboBox<>();
        qSubjectCombo.addActionListener(e -> {
            if (!updatingSubjectCombos) {
                triggerLoadQuestions();
            }
        });
        filterBar.add(qSubjectCombo);

        filterBar.add(new JLabel("Độ khó:"));
        qDifficultyCombo = new JComboBox<>(LecturerMainViewModel.DifficultyFilter.values());
        qDifficultyCombo.addActionListener(e -> triggerLoadQuestions());
        filterBar.add(qDifficultyCombo);

        filterBar.add(new JLabel("Tìm kiếm:"));
        qSearchField = new JTextField(15);
        qSearchField.addActionListener(e -> triggerLoadQuestions());
        filterBar.add(qSearchField);

        JButton filterBtn = UITheme.createPrimaryButton("Lọc");
        filterBtn.addActionListener(e -> triggerLoadQuestions());
        filterBar.add(filterBtn);

        JPanel actionGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionGroup.setBackground(Color.WHITE);

        JButton addBtn = UITheme.createSuccessButton("+ Thêm Câu Hỏi Mới");
        addBtn.addActionListener(e -> viewModel.requestAddQuestion());
        actionGroup.add(addBtn);

        JButton editBtn = UITheme.createPrimaryButton("Sửa Câu Hỏi");
        editBtn.addActionListener(e -> viewModel.requestEditQuestion());
        actionGroup.add(editBtn);

        JButton deleteBtn = UITheme.createDangerButton("Xóa");
        deleteBtn.addActionListener(e -> viewModel.requestDeleteQuestion());
        actionGroup.add(deleteBtn);

        serverControls.add(qSubjectCombo);
        serverControls.add(qDifficultyCombo);
        serverControls.add(qSearchField);
        serverControls.add(filterBtn);
        serverControls.add(addBtn);
        serverControls.add(editBtn);
        serverControls.add(deleteBtn);

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);
        topBar.add(filterBar, BorderLayout.WEST);
        topBar.add(actionGroup, BorderLayout.EAST);
        panel.add(topBar, BorderLayout.NORTH);

        String[] columns = {"Mã câu", "Môn thi", "Chương", "Độ khó", "Nội dung câu hỏi", "Phiên bản"};
        questionTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        questionTable = new JTable(questionTableModel);
        questionTable.setRowHeight(32);
        questionTable.setFont(UITheme.FONT_BODY);
        questionTable.getTableHeader().setFont(UITheme.FONT_BOLD);
        questionTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        questionTable.getSelectionModel().addListSelectionListener(e -> viewModel.selectQuestionRow(questionTable.getSelectedRow()));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        questionTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        questionTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        questionTable.getColumnModel().getColumn(1).setPreferredWidth(160);
        questionTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        questionTable.getColumnModel().getColumn(2).setCellRenderer(centerRenderer);
        questionTable.getColumnModel().getColumn(3).setPreferredWidth(95);
        questionTable.getColumnModel().getColumn(3).setCellRenderer(centerRenderer);
        questionTable.getColumnModel().getColumn(4).setPreferredWidth(450);
        questionTable.getColumnModel().getColumn(5).setPreferredWidth(80);
        questionTable.getColumnModel().getColumn(5).setCellRenderer(centerRenderer);

        panel.add(new JScrollPane(questionTable), BorderLayout.CENTER);
        return panel;
    }

    // =========================================================================
    // TAB 3: TẠO CA THI & GIÁM SÁT TRỰC TIẾP
    // =========================================================================

    private JPanel createExamMonitorTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.setBackground(UITheme.BG_COLOR);

        JPanel createCard = UITheme.createCardPanel();
        createCard.setLayout(new BorderLayout(0, 10));

        JLabel createTitle = new JLabel("Tạo Ca Thi Mới - Chọn Môn Thi & Danh Sách Câu Hỏi Trực Quan");
        createTitle.setFont(UITheme.FONT_HEADER);
        createTitle.setForeground(UITheme.PRIMARY_COLOR);
        createCard.add(createTitle, BorderLayout.NORTH);

        JPanel centerCreatePanel = new JPanel(new BorderLayout(0, 8));
        centerCreatePanel.setBackground(Color.WHITE);

        JPanel formGrid = new JPanel(new GridLayout(2, 4, 12, 8));
        formGrid.setBackground(Color.WHITE);

        examTitleField = new JTextField("Thi kết thúc học phần");
        examSubjectCombo = new JComboBox<>();
        examSubjectCombo.addActionListener(e -> {
            if (!updatingSubjectCombos) {
                triggerLoadExamPickQuestions();
            }
        });

        examDurationSpinner = new JSpinner(new SpinnerNumberModel(45, 5, 180, 5));
        examTypeCombo = new JComboBox<>(LecturerMainViewModel.ExamTypeOption.values());

        formGrid.add(createFieldBox("Tên ca thi:", examTitleField));
        formGrid.add(createFieldBox("Môn thi:", examSubjectCombo));
        formGrid.add(createFieldBox("Thời lượng (phút):", examDurationSpinner));
        formGrid.add(createFieldBox("Hình thức ra đề:", examTypeCombo));
        centerCreatePanel.add(formGrid, BorderLayout.NORTH);

        JPanel pickPanel = new JPanel(new BorderLayout(0, 6));
        pickPanel.setBackground(Color.WHITE);

        JPanel pickHeader = new JPanel(new BorderLayout());
        pickHeader.setBackground(Color.WHITE);

        selectedQuestionCountLabel = new JLabel(viewModel.getSelectedQuestionCountText());
        selectedQuestionCountLabel.setFont(UITheme.FONT_BOLD);
        selectedQuestionCountLabel.setForeground(UITheme.TEXT_PRIMARY);
        pickHeader.add(selectedQuestionCountLabel, BorderLayout.WEST);

        JPanel pickTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pickTools.setBackground(Color.WHITE);

        JButton selectAllBtn = UITheme.createSecondaryButton("Chọn tất cả");
        selectAllBtn.addActionListener(e -> viewModel.setAllExamQuestionsSelected(true));
        pickTools.add(selectAllBtn);

        JButton deselectAllBtn = UITheme.createSecondaryButton("Bỏ chọn tất cả");
        deselectAllBtn.addActionListener(e -> viewModel.setAllExamQuestionsSelected(false));
        pickTools.add(deselectAllBtn);

        JSpinner randomCountSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 100, 1));
        pickTools.add(new JLabel("Số câu:"));
        pickTools.add(randomCountSpinner);

        JButton randomSelectBtn = UITheme.createSecondaryButton("Chọn ngẫu nhiên N câu");
        randomSelectBtn.addActionListener(e -> viewModel.selectRandomExamQuestions((Integer) randomCountSpinner.getValue()));
        pickTools.add(randomSelectBtn);

        pickHeader.add(pickTools, BorderLayout.EAST);
        pickPanel.add(pickHeader, BorderLayout.NORTH);

        String[] pickCols = {"Chọn", "Mã câu", "Chương", "Độ khó", "Nội dung câu hỏi"};
        examQuestionPickTableModel = new DefaultTableModel(pickCols, 0) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 0;
            }
        };

        examQuestionPickTableModel.addTableModelListener(e -> {
            if (!updatingExamPickTable && e.getType() == TableModelEvent.UPDATE && e.getColumn() == 0) {
                int row = e.getFirstRow();
                if (row >= 0 && row < examQuestionPickTableModel.getRowCount()) {
                    Boolean selected = (Boolean) examQuestionPickTableModel.getValueAt(row, 0);
                    viewModel.setExamPickRowSelected(row, Boolean.TRUE.equals(selected));
                }
            }
        });

        examQuestionPickTable = new JTable(examQuestionPickTableModel);
        examQuestionPickTable.setRowHeight(26);
        examQuestionPickTable.setFont(UITheme.FONT_BODY);
        examQuestionPickTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        examQuestionPickTable.getColumnModel().getColumn(1).setPreferredWidth(90);
        examQuestionPickTable.getColumnModel().getColumn(2).setPreferredWidth(60);
        examQuestionPickTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        examQuestionPickTable.getColumnModel().getColumn(4).setPreferredWidth(500);

        JScrollPane pickScroll = new JScrollPane(examQuestionPickTable);
        pickScroll.setPreferredSize(new Dimension(0, 150));
        pickPanel.add(pickScroll, BorderLayout.CENTER);

        centerCreatePanel.add(pickPanel, BorderLayout.CENTER);
        createCard.add(centerCreatePanel, BorderLayout.CENTER);

        JButton createExamBtn = UITheme.createPrimaryButton("+ Tạo & Phát Hành Ca Thi");
        createExamBtn.setPreferredSize(new Dimension(200, 38));
        createExamBtn.addActionListener(e -> viewModel.createExam(
                examTitleField.getText(),
                (String) examSubjectCombo.getSelectedItem(),
                (Integer) examDurationSpinner.getValue()
        ));

        JPanel createBottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        createBottom.setBackground(Color.WHITE);
        createBottom.add(createExamBtn);
        createCard.add(createBottom, BorderLayout.SOUTH);

        panel.add(createCard, BorderLayout.NORTH);

        JPanel monitorCard = UITheme.createCardPanel();
        monitorCard.setLayout(new BorderLayout(0, 16));

        JPanel monitorTopBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        monitorTopBar.setBackground(Color.WHITE);

        monitorTopBar.add(new JLabel("Mã ca thi cần giám sát:"));
        monitorExamIdField = new JTextField(viewModel.getMonitorExamId(), 12);
        monitorTopBar.add(monitorExamIdField);

        JButton checkReadinessBtn = UITheme.createSecondaryButton("Kiểm tra đồng bộ 4 máy chủ");
        checkReadinessBtn.addActionListener(e -> viewModel.checkReadiness(monitorExamIdField.getText()));
        monitorTopBar.add(checkReadinessBtn);

        readinessStatusLabel = new JLabel(viewModel.getReadinessStatus().text());
        readinessStatusLabel.setFont(UITheme.FONT_BOLD);
        readinessStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        monitorTopBar.add(readinessStatusLabel);

        JButton refreshMonBtn = UITheme.createPrimaryButton("Làm Mới Giám Sát");
        refreshMonBtn.addActionListener(e -> viewModel.refreshMonitor(monitorExamIdField.getText()));
        monitorTopBar.add(refreshMonBtn);

        serverControls.add(examSubjectCombo);
        serverControls.add(createExamBtn);
        serverControls.add(checkReadinessBtn);
        serverControls.add(refreshMonBtn);

        monitorCard.add(monitorTopBar, BorderLayout.NORTH);

        JPanel statsCards = new JPanel(new GridLayout(1, 4, 16, 0));
        statsCards.setBackground(Color.WHITE);

        LecturerMainViewModel.MonitorStatsState initialMon = viewModel.getMonitorStats();
        totalAssignedLabel = new JLabel(initialMon.totalAssigned(), SwingConstants.CENTER);
        notStartedLabel = new JLabel(initialMon.notStarted(), SwingConstants.CENTER);
        inProgressLabel = new JLabel(initialMon.inProgress(), SwingConstants.CENTER);
        submittedLabel = new JLabel(initialMon.submitted(), SwingConstants.CENTER);

        statsCards.add(createStatCard("Tổng Số Thí Sinh", totalAssignedLabel, UITheme.PRIMARY_COLOR));
        statsCards.add(createStatCard("Chưa Vào Thi", notStartedLabel, UITheme.TEXT_SECONDARY));
        statsCards.add(createStatCard("Đang Làm Bài", inProgressLabel, UITheme.WARNING_COLOR));
        statsCards.add(createStatCard("Đã Nộp Bài", submittedLabel, UITheme.SUCCESS_COLOR));

        monitorCard.add(statsCards, BorderLayout.CENTER);
        panel.add(monitorCard, BorderLayout.CENTER);

        return panel;
    }

    // =========================================================================
    // TAB 4: BẢNG ĐIỂM & THỐNG KÊ
    // =========================================================================

    private JPanel createScoresStatsTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 16));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        topBar.setBackground(Color.WHITE);

        topBar.add(new JLabel("Mã ca thi:"));
        scoreExamIdField = new JTextField(viewModel.getScoreExamId(), 12);
        topBar.add(scoreExamIdField);

        JButton loadScoreBtn = UITheme.createPrimaryButton("Xem Bảng Điểm");
        loadScoreBtn.addActionListener(e -> viewModel.loadScoresAndStats(scoreExamIdField.getText()));
        topBar.add(loadScoreBtn);

        exportCsvButton = UITheme.createSuccessButton("Xuất Excel (CSV)");
        exportCsvButton.addActionListener(e -> viewModel.requestExportScoresCsv(scoreExamIdField.getText()));
        topBar.add(exportCsvButton);

        exportProgressBar = new JProgressBar(0, 100);
        exportProgressBar.setPreferredSize(new Dimension(160, 24));
        exportProgressBar.setVisible(viewModel.isExportProgressVisible());
        topBar.add(exportProgressBar);

        serverControls.add(loadScoreBtn);

        panel.add(topBar, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel(new BorderLayout(0, 12));
        centerPanel.setBackground(Color.WHITE);

        JPanel statsRow = new JPanel(new GridLayout(1, 4, 12, 0));
        statsRow.setBackground(Color.WHITE);

        LecturerMainViewModel.ScoreStatsState initialStats = viewModel.getScoreStats();
        avgScoreLabel = new JLabel(initialStats.avgText(), SwingConstants.CENTER);
        highestScoreLabel = new JLabel(initialStats.highestText(), SwingConstants.CENTER);
        lowestScoreLabel = new JLabel(initialStats.lowestText(), SwingConstants.CENTER);
        distributionLabel = new JLabel(initialStats.distributionText(), SwingConstants.CENTER);

        statsRow.add(createStatCard("Điểm Trung Bình", avgScoreLabel, UITheme.PRIMARY_COLOR));
        statsRow.add(createStatCard("Điểm Cao Nhất", highestScoreLabel, UITheme.SUCCESS_COLOR));
        statsRow.add(createStatCard("Điểm Thấp Nhất", lowestScoreLabel, UITheme.DANGER_COLOR));
        statsRow.add(createStatCard("Phổ Điểm (Giỏi/Khá/TB)", distributionLabel, UITheme.WARNING_COLOR));

        centerPanel.add(statsRow, BorderLayout.NORTH);

        String[] cols = {"Mã thí sinh", "Họ và tên", "Lớp", "Điểm số", "Số câu đúng", "Thời gian nộp", "Trạng thái"};
        scoreTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        scoreTable = new JTable(scoreTableModel);
        scoreTable.setRowHeight(30);
        scoreTable.setFont(UITheme.FONT_BODY);
        scoreTable.getTableHeader().setFont(UITheme.FONT_BOLD);

        DefaultTableCellRenderer centerRender = new DefaultTableCellRenderer();
        centerRender.setHorizontalAlignment(JLabel.CENTER);
        scoreTable.getColumnModel().getColumn(0).setPreferredWidth(100);
        scoreTable.getColumnModel().getColumn(0).setCellRenderer(centerRender);
        scoreTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        scoreTable.getColumnModel().getColumn(2).setPreferredWidth(90);
        scoreTable.getColumnModel().getColumn(2).setCellRenderer(centerRender);
        scoreTable.getColumnModel().getColumn(3).setPreferredWidth(80);
        scoreTable.getColumnModel().getColumn(3).setCellRenderer(centerRender);
        scoreTable.getColumnModel().getColumn(4).setPreferredWidth(90);
        scoreTable.getColumnModel().getColumn(4).setCellRenderer(centerRender);
        scoreTable.getColumnModel().getColumn(5).setPreferredWidth(140);
        scoreTable.getColumnModel().getColumn(5).setCellRenderer(centerRender);
        scoreTable.getColumnModel().getColumn(6).setPreferredWidth(110);
        scoreTable.getColumnModel().getColumn(6).setCellRenderer(centerRender);

        centerPanel.add(new JScrollPane(scoreTable), BorderLayout.CENTER);
        panel.add(centerPanel, BorderLayout.CENTER);

        return panel;
    }

    // =========================================================================
    // TAB 5: PHÊ DUYỆT THI LẠI
    // =========================================================================

    private JPanel createRetakeApprovalTab() {
        JPanel panel = UITheme.createCardPanel();
        panel.setLayout(new BorderLayout(0, 12));

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);

        JLabel tabTitle = new JLabel("Danh Sách Yêu Cầu Xin Thi Lại Từ Thí Sinh");
        tabTitle.setFont(UITheme.FONT_HEADER);
        tabTitle.setForeground(UITheme.PRIMARY_COLOR);
        topBar.add(tabTitle, BorderLayout.WEST);

        JPanel filterGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        filterGroup.setBackground(Color.WHITE);

        JLabel filterLbl = new JLabel("Trạng thái:");
        filterLbl.setFont(UITheme.FONT_BOLD);
        retakeStatusFilterCombo = new JComboBox<>(LecturerMainViewModel.RetakeFilter.values());
        retakeStatusFilterCombo.addActionListener(e -> viewModel.loadRetakeRequests(
                (LecturerMainViewModel.RetakeFilter) retakeStatusFilterCombo.getSelectedItem()
        ));

        refreshRetakeBtn = UITheme.createSecondaryButton("Làm Mới Danh Sách");
        refreshRetakeBtn.addActionListener(e -> viewModel.loadRetakeRequests());

        filterGroup.add(filterLbl);
        filterGroup.add(retakeStatusFilterCombo);
        filterGroup.add(refreshRetakeBtn);
        serverControls.add(retakeStatusFilterCombo);
        topBar.add(filterGroup, BorderLayout.EAST);
        panel.add(topBar, BorderLayout.NORTH);

        String[] columns = {"Mã Yêu Cầu", "Mã SV", "Họ Và Tên", "Mã Ca Thi", "Tên Ca Thi", "Môn Thi", "Lý Do Xin Thi Lại", "Thời Gian Gửi", "Trạng Thái"};
        retakeTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        retakeTable = new JTable(retakeTableModel);
        retakeTable.setFont(UITheme.FONT_BODY);
        retakeTable.setRowHeight(32);
        retakeTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        retakeTable.getSelectionModel().addListSelectionListener(e -> viewModel.selectRetakeRow(retakeTable.getSelectedRow()));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        retakeTable.getColumnModel().getColumn(0).setPreferredWidth(80);
        retakeTable.getColumnModel().getColumn(1).setPreferredWidth(90);
        retakeTable.getColumnModel().getColumn(2).setPreferredWidth(160);
        retakeTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        retakeTable.getColumnModel().getColumn(4).setPreferredWidth(180);
        retakeTable.getColumnModel().getColumn(5).setPreferredWidth(130);
        retakeTable.getColumnModel().getColumn(6).setPreferredWidth(230);
        retakeTable.getColumnModel().getColumn(7).setPreferredWidth(130);
        retakeTable.getColumnModel().getColumn(8).setPreferredWidth(110);

        for (int i : new int[]{0, 1, 3, 7, 8}) {
            retakeTable.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
        }

        JScrollPane scrollPane = new JScrollPane(retakeTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));
        panel.add(scrollPane, BorderLayout.CENTER);

        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setBackground(Color.WHITE);

        JLabel hintLbl = new JLabel("<html><i>* Lưu ý: Khi Giảng viên phê duyệt, bài làm cũ của thí sinh sẽ được xóa hoàn toàn và ca thi sẽ mở lại để thí sinh vào thi lại ngay.</i></html>");
        hintLbl.setFont(UITheme.FONT_SMALL);
        hintLbl.setForeground(UITheme.TEXT_SECONDARY);
        bottomBar.add(hintLbl, BorderLayout.WEST);

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnGroup.setBackground(Color.WHITE);

        rejectRetakeBtn = UITheme.createSecondaryButton("✗ Từ Chối Yêu Cầu");
        rejectRetakeBtn.setEnabled(false);
        rejectRetakeBtn.addActionListener(e -> viewModel.requestRejectRetake());

        approveRetakeBtn = UITheme.createSuccessButton("✓ Duyệt Cho Thi Lại");
        approveRetakeBtn.setEnabled(false);
        approveRetakeBtn.addActionListener(e -> viewModel.requestApproveRetake());

        btnGroup.add(rejectRetakeBtn);
        btnGroup.add(approveRetakeBtn);
        bottomBar.add(btnGroup, BorderLayout.EAST);

        panel.add(bottomBar, BorderLayout.SOUTH);
        return panel;
    }

    // =========================================================================
    // ViewModel Binding & Event Dispatch
    // =========================================================================

    private void bindViewModel() {
        viewModel.addPropertyChangeListener(evt -> SwingUtilities.invokeLater(() -> onViewModelChanged(evt)));
    }

    @SuppressWarnings("unchecked")
    private void onViewModelChanged(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case LecturerMainViewModel.PROP_WINDOW_TITLE ->
                    setTitle(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LecturerMainViewModel.PROP_CONNECTED ->
                    applyConnectedControls(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_SUBJECT_ROWS ->
                    populateSubjectTable((List<LecturerMainViewModel.SubjectRow>) evt.getNewValue());
            case LecturerMainViewModel.PROP_SUBJECT_NAMES ->
                    updateSubjectCombos((List<String>) evt.getNewValue());
            case LecturerMainViewModel.PROP_QUESTION_ROWS ->
                    populateQuestionTable((List<LecturerMainViewModel.QuestionRow>) evt.getNewValue());
            case LecturerMainViewModel.PROP_EXAM_PICK_ROWS ->
                    populateExamPickTable((List<LecturerMainViewModel.ExamPickQuestionRow>) evt.getNewValue());
            case LecturerMainViewModel.PROP_SELECTED_QUESTION_COUNT_TEXT ->
                    selectedQuestionCountLabel.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LecturerMainViewModel.PROP_MONITOR_EXAM_ID ->
                    monitorExamIdField.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LecturerMainViewModel.PROP_SCORE_EXAM_ID ->
                    scoreExamIdField.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LecturerMainViewModel.PROP_READINESS_STATUS -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.ReadinessState state) {
                    applyReadinessState(state);
                }
            }
            case LecturerMainViewModel.PROP_MONITOR_STATS -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.MonitorStatsState stats) {
                    totalAssignedLabel.setText(stats.totalAssigned());
                    notStartedLabel.setText(stats.notStarted());
                    inProgressLabel.setText(stats.inProgress());
                    submittedLabel.setText(stats.submitted());
                }
            }
            case LecturerMainViewModel.PROP_SCORE_ROWS ->
                    populateScoreTable((List<LecturerMainViewModel.ScoreRow>) evt.getNewValue());
            case LecturerMainViewModel.PROP_SCORE_STATS -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.ScoreStatsState stats) {
                    avgScoreLabel.setText(stats.avgText());
                    highestScoreLabel.setText(stats.highestText());
                    lowestScoreLabel.setText(stats.lowestText());
                    distributionLabel.setText(stats.distributionText());
                }
            }
            case LecturerMainViewModel.PROP_EXPORT_PROGRESS_VISIBLE ->
                    exportProgressBar.setVisible(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_EXPORT_PROGRESS_VALUE -> {
                if (evt.getNewValue() instanceof Integer val) {
                    exportProgressBar.setValue(val);
                }
            }
            case LecturerMainViewModel.PROP_EXPORT_BUTTON_ENABLED ->
                    exportCsvButton.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_RETAKE_ROWS ->
                    populateRetakeTable((List<LecturerMainViewModel.RetakeRow>) evt.getNewValue());
            case LecturerMainViewModel.PROP_RETAKE_REFRESH_ENABLED ->
                    refreshRetakeBtn.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_APPROVE_RETAKE_ENABLED ->
                    approveRetakeBtn.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_REJECT_RETAKE_ENABLED ->
                    rejectRetakeBtn.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case LecturerMainViewModel.PROP_INFO_MESSAGE -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                }
            }
            case LecturerMainViewModel.PROP_WARNING_MESSAGE -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case LecturerMainViewModel.PROP_ERROR_MESSAGE -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case LecturerMainViewModel.PROP_OPEN_ADD_SUBJECT_DIALOG -> showAddSubjectDialog();
            case LecturerMainViewModel.PROP_DELETE_SUBJECT_CONFIRM -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DeleteSubjectConfirmation confirm) {
                    int choice = JOptionPane.showConfirmDialog(this,
                            "Bạn có chắc chắn muốn xóa môn thi: " + confirm.name() + " (" + confirm.code() + ")?",
                            "Xác nhận xóa", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (choice == JOptionPane.YES_OPTION) {
                        viewModel.confirmDeleteSubject(confirm.code());
                    }
                }
            }
            case LecturerMainViewModel.PROP_OPEN_ADD_QUESTION_DIALOG -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.QuestionAddFormData formData) {
                    showAddQuestionDialog(formData);
                }
            }
            case LecturerMainViewModel.PROP_OPEN_EDIT_QUESTION_DIALOG -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.QuestionEditFormData formData) {
                    showEditQuestionDialog(formData);
                }
            }
            case LecturerMainViewModel.PROP_DELETE_QUESTION_CONFIRM -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DeleteQuestionConfirmation confirm) {
                    int choice = JOptionPane.showConfirmDialog(this,
                            "Bạn có chắc chắn muốn xóa câu hỏi mã: " + confirm.questionId() + "?",
                            "Xác nhận xóa", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (choice == JOptionPane.YES_OPTION) {
                        viewModel.confirmDeleteQuestion(confirm.questionId());
                    }
                }
            }
            case LecturerMainViewModel.PROP_SUB_DIALOG_SUCCESS -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    Component parent = activeSubDialog != null ? activeSubDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                    closeActiveSubDialog();
                }
            }
            case LecturerMainViewModel.PROP_SUB_DIALOG_WARNING -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    Component parent = activeSubDialog != null ? activeSubDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case LecturerMainViewModel.PROP_SUB_DIALOG_ERROR -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    Component parent = activeSubDialog != null ? activeSubDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case LecturerMainViewModel.PROP_SUB_DIALOG_ERROR_AND_CLOSE -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.DialogMessage msg) {
                    Component parent = activeSubDialog != null ? activeSubDialog : this;
                    JOptionPane.showMessageDialog(parent, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                    closeActiveSubDialog();
                }
            }
            case LecturerMainViewModel.PROP_OPEN_EXPORT_CSV_CHOOSER -> {
                if (evt.getNewValue() instanceof String defaultFileName) {
                    chooseCsvSaveFile(defaultFileName);
                }
            }
            case LecturerMainViewModel.PROP_RETAKE_DECISION_CONFIRM -> {
                if (evt.getNewValue() instanceof LecturerMainViewModel.RetakeDecisionConfirmation confirm) {
                    int msgType = confirm.approve() ? JOptionPane.QUESTION_MESSAGE : JOptionPane.WARNING_MESSAGE;
                    int choice = JOptionPane.showConfirmDialog(this, confirm.message(), confirm.title(),
                            JOptionPane.YES_NO_OPTION, msgType);
                    if (choice == JOptionPane.YES_OPTION) {
                        viewModel.confirmRetakeDecision(confirm.requestId(), confirm.approve());
                    }
                }
            }
            case LecturerMainViewModel.PROP_LOGGED_OUT -> {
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

    private void triggerLoadQuestions() {
        String subj = (String) qSubjectCombo.getSelectedItem();
        LecturerMainViewModel.DifficultyFilter diff =
                (LecturerMainViewModel.DifficultyFilter) qDifficultyCombo.getSelectedItem();
        viewModel.loadQuestions(subj, diff, qSearchField.getText());
    }

    private void triggerLoadExamPickQuestions() {
        String selectedSubj = (String) examSubjectCombo.getSelectedItem();
        viewModel.loadSubjectQuestionsForExamPick(selectedSubj);
    }

    private void applyConnectedControls(boolean connected) {
        for (JComponent comp : serverControls) {
            if (comp != null) {
                comp.setEnabled(connected);
            }
        }
        exportCsvButton.setEnabled(viewModel.isExportButtonEnabled());
        refreshRetakeBtn.setEnabled(viewModel.isRetakeRefreshEnabled());
        approveRetakeBtn.setEnabled(viewModel.isApproveRetakeEnabled());
        rejectRetakeBtn.setEnabled(viewModel.isRejectRetakeEnabled());
    }

    private void updateSubjectCombos(List<String> names) {
        if (names == null) {
            return;
        }
        updatingSubjectCombos = true;
        try {
            if (qSubjectCombo != null) {
                String selected = (String) qSubjectCombo.getSelectedItem();
                qSubjectCombo.removeAllItems();
                qSubjectCombo.addItem(ALL_SUBJECTS_LABEL);
                for (String n : names) {
                    qSubjectCombo.addItem(n);
                }
                if (selected != null) {
                    qSubjectCombo.setSelectedItem(selected);
                }
            }
            if (examSubjectCombo != null) {
                String selected = (String) examSubjectCombo.getSelectedItem();
                examSubjectCombo.removeAllItems();
                for (String n : names) {
                    examSubjectCombo.addItem(n);
                }
                if (selected != null) {
                    examSubjectCombo.setSelectedItem(selected);
                }
            }
        } finally {
            updatingSubjectCombos = false;
        }
    }

    private void populateSubjectTable(List<LecturerMainViewModel.SubjectRow> rows) {
        subjectTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (LecturerMainViewModel.SubjectRow row : rows) {
            subjectTableModel.addRow(new Object[]{row.code(), row.name(), row.description()});
        }
    }

    private void populateQuestionTable(List<LecturerMainViewModel.QuestionRow> rows) {
        questionTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (LecturerMainViewModel.QuestionRow row : rows) {
            questionTableModel.addRow(new Object[]{
                    row.id(), row.subject(), row.chapterText(), row.difficultyLabel(), row.content(), row.version()
            });
        }
    }

    private void populateExamPickTable(List<LecturerMainViewModel.ExamPickQuestionRow> rows) {
        updatingExamPickTable = true;
        try {
            examQuestionPickTableModel.setRowCount(0);
            if (rows == null) {
                return;
            }
            for (LecturerMainViewModel.ExamPickQuestionRow row : rows) {
                examQuestionPickTableModel.addRow(new Object[]{
                        row.selected(), row.id(), row.chapterText(), row.difficultyLabel(), row.content()
                });
            }
        } finally {
            updatingExamPickTable = false;
        }
    }

    private void populateScoreTable(List<LecturerMainViewModel.ScoreRow> rows) {
        scoreTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (LecturerMainViewModel.ScoreRow row : rows) {
            scoreTableModel.addRow(new Object[]{
                    row.studentCode(), row.fullName(), row.className(), row.scoreText(),
                    row.correctText(), row.submittedAtText(), row.statusLabel()
            });
        }
    }

    private void populateRetakeTable(List<LecturerMainViewModel.RetakeRow> rows) {
        retakeTableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (LecturerMainViewModel.RetakeRow row : rows) {
            retakeTableModel.addRow(new Object[]{
                    row.shortId(), row.studentCode(), row.studentName(), row.examId(),
                    row.examTitle(), row.subject(), row.reason(), row.createdAtText(), row.statusLabel()
            });
        }
    }

    private void applyReadinessState(LecturerMainViewModel.ReadinessState state) {
        readinessStatusLabel.setText(state.text());
        switch (state.level()) {
            case READY -> readinessStatusLabel.setForeground(UITheme.SUCCESS_COLOR);
            case NOT_READY, ERROR -> readinessStatusLabel.setForeground(UITheme.DANGER_COLOR);
            case NEUTRAL -> readinessStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        }
    }

    private void showAddSubjectDialog() {
        JDialog dialog = new JDialog(this, "Thêm Môn Thi Mới", true);
        dialog.setSize(480, 280);
        dialog.setLocationRelativeTo(this);
        trackSubDialog(dialog);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(16, 20, 16, 20));
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Mã môn thi (viết tắt):"), gbc);
        gbc.gridx = 1;
        JTextField codeField = new JTextField(15);
        form.add(codeField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("Tên môn thi đầy đủ:"), gbc);
        gbc.gridx = 1;
        JTextField nameField = new JTextField(20);
        form.add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        form.add(new JLabel("Mô tả môn học:"), gbc);
        gbc.gridx = 1;
        JTextField descField = new JTextField(20);
        form.add(descField, gbc);

        gbc.gridx = 1; gbc.gridy = 3;
        JButton saveBtn = UITheme.createPrimaryButton("Lưu Môn Thi");
        saveBtn.addActionListener(e -> viewModel.addSubject(
                codeField.getText(), nameField.getText(), descField.getText()
        ));
        form.add(saveBtn, gbc);

        dialog.setContentPane(form);
        dialog.setVisible(true);
    }

    private void showAddQuestionDialog(LecturerMainViewModel.QuestionAddFormData formData) {
        JDialog dialog = new JDialog(this, "Thêm Câu Hỏi Mới", true);
        dialog.setSize(640, 580);
        dialog.setLocationRelativeTo(this);
        trackSubDialog(dialog);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(16, 20, 16, 20));
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Môn thi:"), gbc);
        gbc.gridx = 1;
        JComboBox<String> subjCombo = new JComboBox<>(formData.subjectNames().toArray(new String[0]));
        if (formData.defaultSubject() != null) {
            subjCombo.setSelectedItem(formData.defaultSubject());
        }
        form.add(subjCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("Chương:"), gbc);
        gbc.gridx = 1;
        JSpinner chapterSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 20, 1));
        form.add(chapterSpinner, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        form.add(new JLabel("Độ khó:"), gbc);
        gbc.gridx = 1;
        JComboBox<LecturerMainViewModel.DifficultyOption> diffCombo =
                new JComboBox<>(LecturerMainViewModel.DifficultyOption.values());
        diffCombo.setSelectedItem(LecturerMainViewModel.DifficultyOption.MEDIUM);
        form.add(diffCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        form.add(new JLabel("Nội dung câu hỏi:"), gbc);
        gbc.gridx = 1;
        JTextArea contentArea = new JTextArea(4, 25);
        contentArea.setLineWrap(true);
        form.add(new JScrollPane(contentArea), gbc);

        JTextField optA = new JTextField();
        JTextField optB = new JTextField();
        JTextField optC = new JTextField();
        JTextField optD = new JTextField();

        ButtonGroup bg = new ButtonGroup();
        JRadioButton rA = new JRadioButton("Đáp án A (Đúng)"); rA.setSelected(true); bg.add(rA);
        JRadioButton rB = new JRadioButton("Đáp án B (Đúng)"); bg.add(rB);
        JRadioButton rC = new JRadioButton("Đáp án C (Đúng)"); bg.add(rC);
        JRadioButton rD = new JRadioButton("Đáp án D (Đúng)"); bg.add(rD);

        gbc.gridx = 0; gbc.gridy = 4; form.add(rA, gbc);
        gbc.gridx = 1; form.add(optA, gbc);
        gbc.gridx = 0; gbc.gridy = 5; form.add(rB, gbc);
        gbc.gridx = 1; form.add(optB, gbc);
        gbc.gridx = 0; gbc.gridy = 6; form.add(rC, gbc);
        gbc.gridx = 1; form.add(optC, gbc);
        gbc.gridx = 0; gbc.gridy = 7; form.add(rD, gbc);
        gbc.gridx = 1; form.add(optD, gbc);

        gbc.gridx = 1; gbc.gridy = 8;
        JButton saveBtn = UITheme.createPrimaryButton("Lưu Câu Hỏi");
        saveBtn.addActionListener(e -> {
            int correctIdx = rB.isSelected() ? 1 : (rC.isSelected() ? 2 : (rD.isSelected() ? 3 : 0));
            viewModel.createQuestion(
                    (String) subjCombo.getSelectedItem(),
                    (Integer) chapterSpinner.getValue(),
                    (LecturerMainViewModel.DifficultyOption) diffCombo.getSelectedItem(),
                    contentArea.getText(),
                    optA.getText(),
                    optB.getText(),
                    optC.getText(),
                    optD.getText(),
                    correctIdx
            );
        });
        form.add(saveBtn, gbc);

        dialog.setContentPane(form);
        dialog.setVisible(true);
    }

    private void showEditQuestionDialog(LecturerMainViewModel.QuestionEditFormData formData) {
        JDialog dialog = new JDialog(this, "Sửa Câu Hỏi - Mã: " + formData.id(), true);
        dialog.setSize(620, 480);
        dialog.setLocationRelativeTo(this);
        trackSubDialog(dialog);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(16, 20, 16, 20));
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Môn thi:"), gbc);
        gbc.gridx = 1;
        JComboBox<String> subjCombo = new JComboBox<>(formData.subjectNames().toArray(new String[0]));
        subjCombo.setSelectedItem(formData.subject());
        form.add(subjCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("Chương:"), gbc);
        gbc.gridx = 1;
        JSpinner chapterSpinner = new JSpinner(new SpinnerNumberModel(formData.chapter(), 1, 20, 1));
        form.add(chapterSpinner, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        form.add(new JLabel("Độ khó:"), gbc);
        gbc.gridx = 1;
        JComboBox<LecturerMainViewModel.DifficultyOption> diffCombo =
                new JComboBox<>(LecturerMainViewModel.DifficultyOption.values());
        diffCombo.setSelectedItem(formData.difficulty());
        form.add(diffCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        form.add(new JLabel("Nội dung:"), gbc);
        gbc.gridx = 1;
        JTextArea contentArea = new JTextArea(formData.content(), 4, 25);
        contentArea.setLineWrap(true);
        form.add(new JScrollPane(contentArea), gbc);

        gbc.gridx = 1; gbc.gridy = 4;
        JButton saveBtn = UITheme.createPrimaryButton("Cập Nhật Câu Hỏi");
        saveBtn.addActionListener(e -> viewModel.updateQuestion(
                formData.id(),
                (String) subjCombo.getSelectedItem(),
                (Integer) chapterSpinner.getValue(),
                (LecturerMainViewModel.DifficultyOption) diffCombo.getSelectedItem(),
                contentArea.getText()
        ));
        form.add(saveBtn, gbc);

        dialog.setContentPane(form);
        dialog.setVisible(true);
    }

    private void chooseCsvSaveFile(String defaultFileName) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Lưu Bảng Điểm Thi (Excel CSV)");
        fileChooser.setSelectedFile(new File(defaultFileName));

        int userSelection = fileChooser.showSaveDialog(this);
        if (userSelection != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File targetFile = fileChooser.getSelectedFile();
        if (targetFile != null) {
            viewModel.exportScoresCsv(scoreExamIdField.getText(), targetFile.toPath());
        }
    }

    private void trackSubDialog(JDialog dialog) {
        this.activeSubDialog = dialog;
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (activeSubDialog == dialog) {
                    activeSubDialog = null;
                }
            }
        });
    }

    private void closeActiveSubDialog() {
        if (activeSubDialog != null) {
            activeSubDialog.dispose();
            activeSubDialog = null;
        }
    }

    private JPanel createFieldBox(String labelText, JComponent comp) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBackground(Color.WHITE);
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(UITheme.FONT_BOLD);
        p.add(lbl, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    private JPanel createStatCard(String title, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(new Color(250, 250, 250));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1),
                        new EmptyBorder(12, 16, 12, 16)
                )
        ));

        JLabel tLbl = new JLabel(title, SwingConstants.CENTER);
        tLbl.setFont(UITheme.FONT_SMALL);
        tLbl.setForeground(UITheme.TEXT_SECONDARY);

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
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
