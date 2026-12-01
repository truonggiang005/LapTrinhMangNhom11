package vn.edu.hau.exam.ui.view;

import vn.edu.hau.exam.common.dto.StartExamResponse;
import vn.edu.hau.exam.ui.common.UITheme;
import vn.edu.hau.exam.ui.viewmodel.StudentMainViewModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.beans.PropertyChangeEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Giao diện chính dành cho Thí sinh / Sinh viên (View thuần túy theo mẫu MVVM).
 * Chỉ dựng UI Swing, lắng nghe thay đổi trạng thái từ {@link StudentMainViewModel}
 * và chuyển thao tác người dùng sang ViewModel.
 */
public class StudentMainFrame extends JFrame {

    private final StudentMainViewModel viewModel;
    private final Consumer<StartExamResponse> onOpenExam;
    private final Runnable onLoggedOut;

    private JTable examsTable;
    private DefaultTableModel tableModel;
    private JComboBox<StudentMainViewModel.StatusFilter> statusFilterCombo;
    private JTextField searchField;
    private JButton searchButton;
    private JButton startExamButton;
    private JButton requestRetakeButton;
    private JButton refreshButton;
    private JLabel userInfoLabel;

    public StudentMainFrame(
            StudentMainViewModel viewModel,
            Consumer<StartExamResponse> onOpenExam,
            Runnable onLoggedOut) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel must not be null");
        this.onOpenExam = onOpenExam;
        this.onLoggedOut = onLoggedOut;

        initUI();
        bindViewModel();
        viewModel.loadExams();
    }

    private void initUI() {
        setTitle(viewModel.getWindowTitle());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1040, 640);
        setLocationRelativeTo(null);
        getContentPane().setBackground(UITheme.BG_COLOR);

        JPanel mainPanel = new JPanel(new BorderLayout(0, 16));
        mainPanel.setBackground(UITheme.BG_COLOR);
        mainPanel.setBorder(new EmptyBorder(16, 20, 16, 20));

        // 1. Top Header Bar
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(Color.WHITE);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true),
                new EmptyBorder(12, 16, 12, 16)
        ));

        userInfoLabel = new JLabel(viewModel.getUserInfoText());
        userInfoLabel.setFont(UITheme.FONT_HEADER);
        userInfoLabel.setForeground(UITheme.TEXT_PRIMARY);

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerRight.setBackground(Color.WHITE);

        JButton logoutButton = UITheme.createSecondaryButton("Đăng xuất");
        logoutButton.addActionListener(e -> viewModel.logout());
        headerRight.add(logoutButton);

        headerPanel.add(userInfoLabel, BorderLayout.WEST);
        headerPanel.add(headerRight, BorderLayout.EAST);
        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // 2. Center Content (Exams Table & Controls)
        JPanel contentCard = UITheme.createCardPanel();
        contentCard.setLayout(new BorderLayout(0, 12));

        // Filter / Search Bar
        JPanel toolBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        toolBar.setBackground(Color.WHITE);

        JLabel filterLabel = new JLabel("Trạng thái ca thi:");
        filterLabel.setFont(UITheme.FONT_BOLD);
        statusFilterCombo = new JComboBox<>(StudentMainViewModel.StatusFilter.values());
        statusFilterCombo.addActionListener(e -> triggerLoadExams());

        JLabel searchLabel = new JLabel("Tìm kiếm:");
        searchLabel.setFont(UITheme.FONT_BOLD);
        searchField = new JTextField(16);
        searchField.addActionListener(e -> triggerLoadExams());

        searchButton = UITheme.createSecondaryButton("Tìm kiếm");
        searchButton.addActionListener(e -> triggerLoadExams());

        refreshButton = UITheme.createSecondaryButton("Làm mới");
        refreshButton.addActionListener(e -> triggerLoadExams());

        toolBar.add(filterLabel);
        toolBar.add(statusFilterCombo);
        toolBar.add(searchLabel);
        toolBar.add(searchField);
        toolBar.add(searchButton);
        toolBar.add(refreshButton);

        contentCard.add(toolBar, BorderLayout.NORTH);

        // Exams JTable
        String[] columns = {"Mã ca thi", "Tên ca thi", "Môn thi", "Thời lượng", "Giờ mở", "Giờ đóng", "Số câu", "Trạng thái", "Điểm số"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        examsTable = new JTable(tableModel);
        examsTable.setFont(UITheme.FONT_BODY);
        examsTable.setRowHeight(32);
        examsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        examsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                viewModel.selectExamRow(examsTable.getSelectedRow());
            }
        });

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 0; i < examsTable.getColumnCount(); i++) {
            if (i != 1 && i != 2) {
                examsTable.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
            }
        }

        examsTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        examsTable.getColumnModel().getColumn(1).setPreferredWidth(220);
        examsTable.getColumnModel().getColumn(2).setPreferredWidth(160);
        examsTable.getColumnModel().getColumn(3).setPreferredWidth(85);
        examsTable.getColumnModel().getColumn(4).setPreferredWidth(125);
        examsTable.getColumnModel().getColumn(5).setPreferredWidth(125);
        examsTable.getColumnModel().getColumn(6).setPreferredWidth(65);
        examsTable.getColumnModel().getColumn(7).setPreferredWidth(110);
        examsTable.getColumnModel().getColumn(8).setPreferredWidth(75);

        JScrollPane scrollPane = new JScrollPane(examsTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));
        contentCard.add(scrollPane, BorderLayout.CENTER);

        // Bottom Action Bar
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottomBar.setBackground(Color.WHITE);

        startExamButton = UITheme.createPrimaryButton(viewModel.getStartButtonText());
        startExamButton.setPreferredSize(new Dimension(170, 38));
        startExamButton.setEnabled(viewModel.isStartButtonEnabled());
        startExamButton.addActionListener(e -> viewModel.requestStartExam());

        requestRetakeButton = UITheme.createSecondaryButton(viewModel.getRetakeButtonText());
        requestRetakeButton.setPreferredSize(new Dimension(140, 38));
        requestRetakeButton.setEnabled(viewModel.isRetakeButtonEnabled());
        requestRetakeButton.addActionListener(e -> viewModel.requestRetakeDialog());

        bottomBar.add(requestRetakeButton);
        bottomBar.add(startExamButton);
        contentCard.add(bottomBar, BorderLayout.SOUTH);

        mainPanel.add(contentCard, BorderLayout.CENTER);
        setContentPane(mainPanel);

        applyConnectedControls(viewModel.isConnected());
        refreshButton.setEnabled(viewModel.isRefreshEnabled());
    }

    private void bindViewModel() {
        viewModel.addPropertyChangeListener(evt -> SwingUtilities.invokeLater(() -> onViewModelChanged(evt)));
    }

    private void triggerLoadExams() {
        StudentMainViewModel.StatusFilter filter =
                (StudentMainViewModel.StatusFilter) statusFilterCombo.getSelectedItem();
        viewModel.loadExams(filter, searchField.getText());
    }

    public void loadExams() {
        triggerLoadExams();
    }

    private void onViewModelChanged(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case StudentMainViewModel.PROP_WINDOW_TITLE ->
                    setTitle(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case StudentMainViewModel.PROP_CONNECTED ->
                    applyConnectedControls(Boolean.TRUE.equals(evt.getNewValue()));
            case StudentMainViewModel.PROP_REFRESH_ENABLED ->
                    refreshButton.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case StudentMainViewModel.PROP_EXAMS -> {
                @SuppressWarnings("unchecked")
                List<StudentMainViewModel.ExamRow> rows = (List<StudentMainViewModel.ExamRow>) evt.getNewValue();
                populateTable(rows);
            }
            case StudentMainViewModel.PROP_START_BUTTON_ENABLED ->
                    startExamButton.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case StudentMainViewModel.PROP_START_BUTTON_TEXT ->
                    startExamButton.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case StudentMainViewModel.PROP_RETAKE_BUTTON_ENABLED ->
                    requestRetakeButton.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case StudentMainViewModel.PROP_RETAKE_BUTTON_TEXT ->
                    requestRetakeButton.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case StudentMainViewModel.PROP_INFO_MESSAGE -> {
                if (evt.getNewValue() instanceof StudentMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                }
            }
            case StudentMainViewModel.PROP_WARNING_MESSAGE -> {
                if (evt.getNewValue() instanceof StudentMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case StudentMainViewModel.PROP_ERROR_MESSAGE -> {
                if (evt.getNewValue() instanceof StudentMainViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case StudentMainViewModel.PROP_START_EXAM_CONFIRM -> {
                if (evt.getNewValue() instanceof StudentMainViewModel.StartExamConfirmation confirm) {
                    showStartExamConfirmation(confirm);
                }
            }
            case StudentMainViewModel.PROP_EXAM_STARTED -> {
                if (evt.getNewValue() instanceof StartExamResponse startResp && onOpenExam != null) {
                    onOpenExam.accept(startResp);
                }
            }
            case StudentMainViewModel.PROP_RETAKE_PROMPT -> {
                if (evt.getNewValue() instanceof StudentMainViewModel.RetakePrompt prompt) {
                    showRetakeDialog(prompt);
                }
            }
            case StudentMainViewModel.PROP_LOGGED_OUT -> {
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

    private void applyConnectedControls(boolean connected) {
        statusFilterCombo.setEnabled(connected);
        searchField.setEnabled(connected);
        searchButton.setEnabled(connected);
    }

    private void populateTable(List<StudentMainViewModel.ExamRow> rows) {
        tableModel.setRowCount(0);
        if (rows == null) {
            return;
        }
        for (StudentMainViewModel.ExamRow row : rows) {
            tableModel.addRow(new Object[]{
                    row.id(),
                    row.title(),
                    row.subject(),
                    row.durationText(),
                    row.openTimeText(),
                    row.closeTimeText(),
                    row.totalQuestions(),
                    row.statusText(),
                    row.scoreText()
            });
        }
    }

    private void showStartExamConfirmation(StudentMainViewModel.StartExamConfirmation confirm) {
        int choice = JOptionPane.showConfirmDialog(this,
                String.format("Bạn có chắc chắn muốn bắt đầu làm bài thi:\n'%s'\nMôn thi: %s\nThời lượng: %d phút\n\nThời gian sẽ bắt đầu tính ngay sau khi bấm Có!",
                        confirm.title(), confirm.subject(), confirm.durationMinutes()),
                "Xác nhận vào thi", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

        if (choice == JOptionPane.YES_OPTION) {
            viewModel.confirmStartExam();
        }
    }

    private void showRetakeDialog(StudentMainViewModel.RetakePrompt prompt) {
        JTextArea reasonArea = new JTextArea(4, 25);
        reasonArea.setLineWrap(true);
        reasonArea.setWrapStyleWord(true);
        reasonArea.setFont(UITheme.FONT_BODY);
        reasonArea.setText(prompt.defaultReason());

        JPanel panel = new JPanel(new BorderLayout(5, 8));
        panel.add(new JLabel("<html><b>Ca thi:</b> " + prompt.examTitle()
                + "<br><b>Môn thi:</b> " + prompt.subject()
                + "<br><br>Nhập lý do xin thi lại:</html>"), BorderLayout.NORTH);
        panel.add(new JScrollPane(reasonArea), BorderLayout.CENTER);

        int opt = JOptionPane.showConfirmDialog(this, panel, "Gửi Yêu Cầu Xin Thi Lại",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opt == JOptionPane.OK_OPTION) {
            viewModel.submitRetakeRequest(reasonArea.getText());
        }
    }

    @Override
    public void dispose() {
        viewModel.dispose();
        super.dispose();
    }
}
