package vn.edu.hau.exam.lite.client;

import com.intellij.uiDesigner.core.GridConstraints;
import com.intellij.uiDesigner.core.GridLayoutManager;
import com.intellij.uiDesigner.core.Spacer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.ExamAnswer;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Question;

/** Giao diện Sinh viên (gắn với StudentPanel.form): làm bài thi có đếm ngược & xem lịch sử điểm. */
public class StudentPanel extends JPanel {
    private static final String CARD_SETUP = "SETUP";
    private static final String CARD_EXAM = "EXAM";
    private static final String CARD_RESULT = "RESULT";
    private static final int FIXED_QUESTION_COUNT = 40;
    private static final int FIXED_DURATION_MINUTES = 45;

    private final SwingClient app;
    private JPanel rootPanel;
    private JTabbedPane tabs;
    private JPanel examContainer;
    private JLabel lblFixedQuestions;
    private JLabel lblFixedDuration;
    private JButton btnStart;
    private JPanel examTopPanel;
    private JLabel lblProgress;
    private JLabel lblTimer;
    private JButton btnSubmit;
    private JPanel navGrid;
    private JLabel lblQIndex;
    private JTextArea txtContent;
    private JRadioButton optA;
    private JRadioButton optB;
    private JRadioButton optC;
    private JRadioButton optD;
    private JButton btnPrev;
    private JButton btnClear;
    private JButton btnNext;
    private JLabel lblResultSummary;
    private JTable resultTable;
    private JButton btnRetry;
    private JButton btnHist;
    private JTable histTable;
    private JButton btnViewHist;
    private JButton btnRefreshHist;

    private final ButtonGroup group = new ButtonGroup();

    private List<Question> examQuestions = new ArrayList<>();
    private final List<JButton> navButtons = new ArrayList<>();
    private final Map<String, String> selectedAnswers = new HashMap<>();
    private int currentIdx = 0;
    private int totalSeconds = 300;
    private int remainingSeconds = 300;
    private Timer countdownTimer;
    private boolean submitting = false;

    private final DefaultTableModel histModel = new DefaultTableModel(
            new String[]{"STT", "Điểm (10)", "Số câu đúng", "Thời gian làm", "Thời điểm nộp"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private List<Attempt> history = new ArrayList<>();

    public StudentPanel(SwingClient app) {
        this.app = app;
        $$$setupUI$$$();
        setLayout(new BorderLayout());
        add(rootPanel, BorderLayout.CENTER);

        lblFixedQuestions.setText(FIXED_QUESTION_COUNT + " câu (cố định)");
        lblFixedDuration.setText(FIXED_DURATION_MINUTES + " phút (cố định)");

        examTopPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(220, 225, 232)),
                BorderFactory.createEmptyBorder(0, 4, 8, 4)));
        navGrid.setLayout(new GridLayout(0, 2, 6, 6));
        txtContent.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        group.add(optA);
        group.add(optB);
        group.add(optC);
        group.add(optD);
        optA.addActionListener(e -> choose("A"));
        optB.addActionListener(e -> choose("B"));
        optC.addActionListener(e -> choose("C"));
        optD.addActionListener(e -> choose("D"));

        btnStart.addActionListener(e -> startExam());
        btnSubmit.addActionListener(e -> confirmAndSubmit());
        btnClear.addActionListener(e -> clearChoice());
        btnPrev.addActionListener(e -> showQuestion(currentIdx - 1));
        btnNext.addActionListener(e -> showQuestion(currentIdx + 1));

        resultTable.setRowHeight(24);
        btnRetry.addActionListener(e -> {
            btnStart.setEnabled(true);
            ((CardLayout) examContainer.getLayout()).show(examContainer, CARD_SETUP);
        });
        btnHist.addActionListener(e -> tabs.setSelectedIndex(1));

        histTable.setModel(histModel);
        histTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        histTable.setRowHeight(24);
        histTable.getColumnModel().getColumn(0).setMaxWidth(50);
        histTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewSelectedHistory();
                }
            }
        });
        btnViewHist.addActionListener(e -> viewSelectedHistory());
        btnRefreshHist.addActionListener(e -> reloadHistory());
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 1) {
                reloadHistory();
            }
        });
    }

    public void loadInitial() {
        stopTimer();
        submitting = false;
        tabs.setSelectedIndex(0);
        ((CardLayout) examContainer.getLayout()).show(examContainer, CARD_SETUP);
        btnStart.setEnabled(true);
    }

    public void cleanup() {
        stopTimer();
    }

    private void startExam() {
        btnStart.setEnabled(false);
        Message req = Message.request("START_EXAM");
        req.questionCount = FIXED_QUESTION_COUNT;

        app.send(req, r -> {
            examQuestions = r.questions == null ? new ArrayList<>() : r.questions;
            if (examQuestions.isEmpty()) {
                app.showWarn("Ngân hàng câu hỏi hiện đang trống.");
                return;
            }
            selectedAnswers.clear();
            buildNavigator();
            totalSeconds = FIXED_DURATION_MINUTES * 60;
            remainingSeconds = totalSeconds;
            submitting = false;
            btnSubmit.setEnabled(true);
            showQuestion(0);
            startTimer();
            ((CardLayout) examContainer.getLayout()).show(examContainer, CARD_EXAM);
        }, () -> btnStart.setEnabled(true));
    }

    private void buildNavigator() {
        navGrid.removeAll();
        navButtons.clear();
        for (int i = 0; i < examQuestions.size(); i++) {
            final int idx = i;
            JButton b = new JButton("Câu " + (i + 1));
            b.addActionListener(e -> showQuestion(idx));
            navButtons.add(b);
            navGrid.add(b);
        }
        navGrid.revalidate();
        navGrid.repaint();
    }

    private void showQuestion(int idx) {
        if (idx < 0 || idx >= examQuestions.size()) {
            return;
        }
        currentIdx = idx;
        Question q = examQuestions.get(idx);
        lblQIndex.setText("Câu " + (idx + 1) + " / " + examQuestions.size());
        txtContent.setText(q.content);
        txtContent.setCaretPosition(0);

        optA.setText("<html><b>A.</b> " + escapeHtml(q.optionA) + "</html>");
        optB.setText("<html><b>B.</b> " + escapeHtml(q.optionB) + "</html>");
        optC.setText("<html><b>C.</b> " + escapeHtml(q.optionC) + "</html>");
        optD.setText("<html><b>D.</b> " + escapeHtml(q.optionD) + "</html>");

        group.clearSelection();
        String chosen = selectedAnswers.get(q.id);
        if ("A".equals(chosen)) optA.setSelected(true);
        else if ("B".equals(chosen)) optB.setSelected(true);
        else if ("C".equals(chosen)) optC.setSelected(true);
        else if ("D".equals(chosen)) optD.setSelected(true);

        btnPrev.setEnabled(idx > 0);
        btnNext.setEnabled(idx < examQuestions.size() - 1);
        refreshProgressAndNav();
    }

    private void choose(String ans) {
        if (examQuestions.isEmpty()) {
            return;
        }
        selectedAnswers.put(examQuestions.get(currentIdx).id, ans);
        refreshProgressAndNav();
    }

    private void clearChoice() {
        if (examQuestions.isEmpty()) {
            return;
        }
        selectedAnswers.remove(examQuestions.get(currentIdx).id);
        group.clearSelection();
        refreshProgressAndNav();
    }

    private void refreshProgressAndNav() {
        int answered = 0;
        for (int i = 0; i < examQuestions.size(); i++) {
            boolean done = selectedAnswers.containsKey(examQuestions.get(i).id);
            if (done) {
                answered++;
            }
            JButton b = navButtons.get(i);
            if (i == currentIdx) {
                b.setBackground(new Color(209, 231, 255));
            } else if (done) {
                b.setBackground(new Color(209, 245, 218));
            } else {
                b.setBackground(null);
            }
        }
        lblProgress.setText("Đã trả lời: " + answered + " / " + examQuestions.size() + " câu");
    }

    private void startTimer() {
        stopTimer();
        updateTimerLabel();
        countdownTimer = new Timer(1000, e -> {
            remainingSeconds--;
            updateTimerLabel();
            if (remainingSeconds <= 0) {
                stopTimer();
                JOptionPane.showMessageDialog(this, "Hết giờ làm bài! Hệ thống tự động nộp bài.",
                        "Hết giờ", JOptionPane.INFORMATION_MESSAGE);
                submitExam();
            }
        });
        countdownTimer.start();
    }

    private void stopTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
    }

    private void updateTimerLabel() {
        lblTimer.setText("Thời gian còn lại: " + AttemptViewHelper.formatDuration(remainingSeconds));
        lblTimer.setForeground(remainingSeconds <= 30 ? new Color(195, 30, 30) : new Color(25, 90, 165));
    }

    private void confirmAndSubmit() {
        if (submitting) {
            return;
        }
        int unanswered = examQuestions.size() - selectedAnswers.size();
        String msg = unanswered > 0
                ? "Bạn còn " + unanswered + " câu chưa chọn đáp án. Bạn có chắc muốn nộp bài?"
                : "Bạn đã hoàn thành hết các câu. Xác nhận nộp bài?";
        if (JOptionPane.showConfirmDialog(this, msg, "Xác nhận nộp bài",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            submitExam();
        }
    }

    private void submitExam() {
        if (submitting || examQuestions.isEmpty()) {
            return;
        }
        submitting = true;
        stopTimer();
        btnSubmit.setEnabled(false);

        List<ExamAnswer> list = new ArrayList<>(examQuestions.size());
        for (Question q : examQuestions) {
            list.add(new ExamAnswer(q.id, selectedAnswers.getOrDefault(q.id, "")));
        }

        Message req = Message.request("SUBMIT_EXAM");
        req.answers = list;
        req.durationSec = Math.max(0, totalSeconds - Math.max(0, remainingSeconds));

        app.send(req, r -> {
            Attempt a = r.attempt;
            lblResultSummary.setText(String.format(
                    "KẾT QUẢ: %.2f / 10 điểm   |   Đúng %d / %d câu   |   Thời gian: %s   |   Server chấm: %s",
                    a.score, a.correctCount, a.totalCount,
                    AttemptViewHelper.formatDuration(a.durationSec), r.server));
            resultTable.setModel(AttemptViewHelper.buildDetailTableModel(a));
            resultTable.getColumnModel().getColumn(0).setMaxWidth(50);
            resultTable.getColumnModel().getColumn(2).setMaxWidth(95);
            resultTable.getColumnModel().getColumn(3).setMaxWidth(95);
            resultTable.getColumnModel().getColumn(4).setMaxWidth(80);
            ((CardLayout) examContainer.getLayout()).show(examContainer, CARD_RESULT);
        }, () -> {
            submitting = false;
            btnSubmit.setEnabled(true);
        });
    }

    public void reloadHistory() {
        app.send(Message.request("MY_ATTEMPTS"), r -> {
            history = r.attempts == null ? new ArrayList<>() : r.attempts;
            histModel.setRowCount(0);
            int i = 1;
            for (Attempt a : history) {
                histModel.addRow(new Object[]{
                        i++,
                        String.format("%.2f", a.score),
                        a.correctCount + "/" + a.totalCount,
                        AttemptViewHelper.formatDuration(a.durationSec),
                        AttemptViewHelper.formatTime(a.submittedAt)
                });
            }
        });
    }

    private void viewSelectedHistory() {
        int row = histTable.getSelectedRow();
        if (row < 0) {
            app.showWarn("Hãy chọn 1 lần làm bài trong bảng trước.");
            return;
        }
        AttemptViewHelper.showDetailDialog(this, history.get(row));
    }

    private static String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // IntelliJ IDEA GUI Designer
    // >>> IMPORTANT!! <<<
    // DO NOT EDIT OR ADD ANY CODE HERE!
    private void $$$setupUI$$$() {
        rootPanel = new JPanel();
        rootPanel.setLayout(new BorderLayout(0, 0));
        tabs = new JTabbedPane();
        rootPanel.add(tabs, BorderLayout.CENTER);
        examContainer = new JPanel();
        examContainer.setLayout(new CardLayout(0, 0));
        tabs.addTab("Làm bài thi", examContainer);

        final JPanel panel1 = new JPanel();
        panel1.setLayout(new GridLayoutManager(3, 3, new Insets(16, 16, 16, 16), -1, -1));
        panel1.setBackground(new Color(-722694));
        examContainer.add(panel1, "SETUP");
        final Spacer spacer1 = new Spacer();
        panel1.add(spacer1, new GridConstraints(0, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer2 = new Spacer();
        panel1.add(spacer2, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer3 = new Spacer();
        panel1.add(spacer3, new GridConstraints(1, 0, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        final Spacer spacer4 = new Spacer();
        panel1.add(spacer4, new GridConstraints(1, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        final JPanel panel2 = new JPanel();
        panel2.setLayout(new GridLayoutManager(5, 2, new Insets(24, 30, 24, 30), 10, 10));
        panel2.setBackground(new Color(-1));
        panel2.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(-2630168)), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        panel1.add(panel2, new GridConstraints(1, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        final JLabel label1 = new JLabel();
        label1.setFont(new Font(label1.getFont().getName(), Font.BOLD, 16));
        label1.setHorizontalAlignment(SwingConstants.CENTER);
        label1.setText("TRANG LÀM BÀI THI TRẮC NGHIỆM");
        panel2.add(label1, new GridConstraints(0, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JLabel label2 = new JLabel();
        label2.setForeground(new Color(-10195331));
        label2.setHorizontalAlignment(SwingConstants.CENTER);
        label2.setText("Hệ thống sẽ bốc ngẫu nhiên câu hỏi từ ngân hàng theo cấu hình cố định");
        panel2.add(label2, new GridConstraints(1, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JLabel label3 = new JLabel();
        label3.setText("Số lượng câu hỏi:");
        panel2.add(label3, new GridConstraints(2, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        lblFixedQuestions = new JLabel();
        lblFixedQuestions.setFont(new Font(lblFixedQuestions.getFont().getName(), Font.BOLD, lblFixedQuestions.getFont().getSize()));
        lblFixedQuestions.setText("40 câu (cố định)");
        panel2.add(lblFixedQuestions, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JLabel label4 = new JLabel();
        label4.setText("Thời gian làm bài:");
        panel2.add(label4, new GridConstraints(3, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        lblFixedDuration = new JLabel();
        lblFixedDuration.setFont(new Font(lblFixedDuration.getFont().getName(), Font.BOLD, lblFixedDuration.getFont().getSize()));
        lblFixedDuration.setText("45 phút (cố định)");
        panel2.add(lblFixedDuration, new GridConstraints(3, 1, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        btnStart = new JButton();
        btnStart.setFont(new Font(btnStart.getFont().getName(), Font.BOLD, btnStart.getFont().getSize()));
        btnStart.setText("Bắt đầu làm bài");
        panel2.add(btnStart, new GridConstraints(4, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));

        final JPanel panel3 = new JPanel();
        panel3.setLayout(new BorderLayout(10, 10));
        panel3.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        examContainer.add(panel3, "EXAM");
        examTopPanel = new JPanel();
        examTopPanel.setLayout(new BorderLayout(0, 0));
        panel3.add(examTopPanel, BorderLayout.NORTH);
        lblProgress = new JLabel();
        lblProgress.setFont(new Font(lblProgress.getFont().getName(), Font.BOLD, 13));
        lblProgress.setText("Đã trả lời: 0 / 0 câu");
        examTopPanel.add(lblProgress, BorderLayout.WEST);
        final JPanel panel4 = new JPanel();
        panel4.setLayout(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        examTopPanel.add(panel4, BorderLayout.EAST);
        lblTimer = new JLabel();
        lblTimer.setFont(new Font(lblTimer.getFont().getName(), Font.BOLD, 15));
        lblTimer.setText("Thời gian còn lại: 45:00");
        panel4.add(lblTimer);
        btnSubmit = new JButton();
        btnSubmit.setFont(new Font(btnSubmit.getFont().getName(), Font.BOLD, btnSubmit.getFont().getSize()));
        btnSubmit.setText("Nộp bài");
        panel4.add(btnSubmit);
        final JPanel panel5 = new JPanel();
        panel5.setLayout(new BorderLayout(0, 0));
        panel5.setPreferredSize(new Dimension(175, 0));
        panel5.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEtchedBorder(), "Danh sách câu hỏi", TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        panel3.add(panel5, BorderLayout.WEST);
        final JScrollPane scrollPane1 = new JScrollPane();
        panel5.add(scrollPane1, BorderLayout.CENTER);
        final JPanel panel6 = new JPanel();
        panel6.setLayout(new BorderLayout(0, 0));
        scrollPane1.setViewportView(panel6);
        navGrid = new JPanel();
        navGrid.setLayout(new BorderLayout(0, 0));
        panel6.add(navGrid, BorderLayout.NORTH);
        final JPanel panel7 = new JPanel();
        panel7.setLayout(new BorderLayout(0, 0));
        panel7.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(-2301720)), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        panel3.add(panel7, BorderLayout.CENTER);
        final JPanel panel8 = new JPanel();
        panel8.setLayout(new BorderLayout(0, 8));
        panel8.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        panel7.add(panel8, BorderLayout.CENTER);
        lblQIndex = new JLabel();
        lblQIndex.setFont(new Font(lblQIndex.getFont().getName(), Font.BOLD, 14));
        lblQIndex.setText("Câu 1");
        panel8.add(lblQIndex, BorderLayout.NORTH);
        final JScrollPane scrollPane2 = new JScrollPane();
        panel8.add(scrollPane2, BorderLayout.CENTER);
        txtContent = new JTextArea();
        txtContent.setBackground(new Color(-328451));
        txtContent.setEditable(false);
        txtContent.setFont(new Font(txtContent.getFont().getName(), txtContent.getFont().getStyle(), 14));
        txtContent.setLineWrap(true);
        txtContent.setRows(4);
        txtContent.setWrapStyleWord(true);
        scrollPane2.setViewportView(txtContent);
        final JPanel panel9 = new JPanel();
        panel9.setLayout(new GridLayoutManager(4, 1, new Insets(8, 4, 8, 4), -1, 8));
        panel8.add(panel9, BorderLayout.SOUTH);
        optA = new JRadioButton();
        optA.setText("A.");
        panel9.add(optA, new GridConstraints(0, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        optB = new JRadioButton();
        optB.setText("B.");
        panel9.add(optB, new GridConstraints(1, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        optC = new JRadioButton();
        optC.setText("C.");
        panel9.add(optC, new GridConstraints(2, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        optD = new JRadioButton();
        optD.setText("D.");
        panel9.add(optD, new GridConstraints(3, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JPanel panel10 = new JPanel();
        panel10.setLayout(new FlowLayout(FlowLayout.CENTER, 12, 6));
        panel7.add(panel10, BorderLayout.SOUTH);
        btnPrev = new JButton();
        btnPrev.setText("← Câu trước");
        panel10.add(btnPrev);
        btnClear = new JButton();
        btnClear.setText("Bỏ chọn câu này");
        panel10.add(btnClear);
        btnNext = new JButton();
        btnNext.setText("Câu tiếp →");
        panel10.add(btnNext);

        final JPanel panel11 = new JPanel();
        panel11.setLayout(new BorderLayout(10, 10));
        panel11.setBorder(BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        examContainer.add(panel11, "RESULT");
        lblResultSummary = new JLabel();
        lblResultSummary.setFont(new Font(lblResultSummary.getFont().getName(), Font.BOLD, 16));
        lblResultSummary.setHorizontalAlignment(SwingConstants.CENTER);
        lblResultSummary.setText("KẾT QUẢ");
        panel11.add(lblResultSummary, BorderLayout.NORTH);
        final JScrollPane scrollPane3 = new JScrollPane();
        panel11.add(scrollPane3, BorderLayout.CENTER);
        resultTable = new JTable();
        scrollPane3.setViewportView(resultTable);
        final JPanel panel12 = new JPanel();
        panel12.setLayout(new FlowLayout(FlowLayout.CENTER, 12, 4));
        panel11.add(panel12, BorderLayout.SOUTH);
        btnRetry = new JButton();
        btnRetry.setText("Làm bài mới");
        panel12.add(btnRetry);
        btnHist = new JButton();
        btnHist.setText("Xem lịch sử làm bài");
        panel12.add(btnHist);

        final JPanel panel13 = new JPanel();
        panel13.setLayout(new BorderLayout(0, 0));
        tabs.addTab("Lịch sử làm bài", panel13);
        final JScrollPane scrollPane4 = new JScrollPane();
        panel13.add(scrollPane4, BorderLayout.CENTER);
        histTable = new JTable();
        scrollPane4.setViewportView(histTable);
        final JPanel panel14 = new JPanel();
        panel14.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        panel13.add(panel14, BorderLayout.SOUTH);
        btnViewHist = new JButton();
        btnViewHist.setText("Xem chi tiết");
        panel14.add(btnViewHist);
        btnRefreshHist = new JButton();
        btnRefreshHist.setText("Làm mới");
        panel14.add(btnRefreshHist);
    }

    public JComponent $$$getRootComponent$$$() {
        return rootPanel;
    }
}
