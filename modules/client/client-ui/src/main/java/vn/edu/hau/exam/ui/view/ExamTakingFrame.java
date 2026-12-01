package vn.edu.hau.exam.ui.view;

import vn.edu.hau.exam.ui.common.UITheme;
import vn.edu.hau.exam.ui.viewmodel.ExamTakingViewModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Giao diện làm bài thi trực tuyến dành cho Thí sinh (View thuần túy theo mẫu MVVM).
 * Chỉ dựng UI Swing, lắng nghe thay đổi trạng thái từ {@link ExamTakingViewModel}
 * và chuyển các tương tác làm bài sang ViewModel.
 */
public class ExamTakingFrame extends JFrame {

    private final ExamTakingViewModel viewModel;
    private final Runnable onExamFinished;

    private final List<JButton> paletteButtons = new ArrayList<>();

    // UI Components
    private JLabel timerLabel;
    private JLabel saveStatusLabel;
    private JPanel offlineBannerPanel;
    private JLabel offlineBannerLabel;
    private JButton submitButton;

    // Question display components
    private JLabel questionTitleLabel;
    private JTextArea questionContentArea;
    private JCheckBox markCheckBox;
    private JPanel optionsPanel;
    private ButtonGroup optionsGroup;

    private JButton prevButton;
    private JButton nextButton;

    public ExamTakingFrame(ExamTakingViewModel viewModel, Runnable onExamFinished) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel must not be null");
        this.onExamFinished = onExamFinished;

        initUI();
        bindViewModel();
        renderQuestion(viewModel.getCurrentQuestionState());
        renderPalette(viewModel.getPaletteItems());
    }

    private void initUI() {
        setTitle(viewModel.getWindowTitle());
        setSize(1150, 720);
        setMinimumSize(new Dimension(950, 600));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                viewModel.requestExit();
            }
        });

        JPanel rootPanel = new JPanel(new BorderLayout(0, 0));
        rootPanel.setBackground(UITheme.BG_COLOR);

        // 1. Top Header Bar (Timer, Save Status, Submit Button)
        JPanel topContainer = new JPanel(new BorderLayout());

        JPanel headerBar = new JPanel(new BorderLayout(16, 0));
        headerBar.setBackground(Color.WHITE);
        headerBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER_COLOR),
                new EmptyBorder(12, 20, 12, 20)
        ));

        // Top Left: Exam Info
        JPanel examInfoPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        examInfoPanel.setBackground(Color.WHITE);
        JLabel titleLabel = new JLabel(viewModel.getExamTitle());
        titleLabel.setFont(UITheme.FONT_TITLE);
        titleLabel.setForeground(UITheme.TEXT_PRIMARY);

        JLabel subLabel = new JLabel(viewModel.getExamSubtitle());
        subLabel.setFont(UITheme.FONT_BODY);
        subLabel.setForeground(UITheme.TEXT_SECONDARY);
        examInfoPanel.add(titleLabel);
        examInfoPanel.add(subLabel);

        // Top Center: Timer and Autosave Status
        JPanel centerHeaderPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 24, 0));
        centerHeaderPanel.setBackground(Color.WHITE);

        JPanel timerBox = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        timerBox.setBackground(Color.WHITE);
        JLabel timerIcon = new JLabel("⏱");
        timerIcon.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
        timerLabel = new JLabel(viewModel.getTimerText());
        timerLabel.setFont(UITheme.FONT_TIMER);
        timerLabel.setForeground(UITheme.DANGER_COLOR);
        timerBox.add(timerIcon);
        timerBox.add(timerLabel);

        ExamTakingViewModel.SaveStatusState initialSave = viewModel.getSaveStatus();
        saveStatusLabel = new JLabel(initialSave.text());
        saveStatusLabel.setFont(UITheme.FONT_SMALL);
        saveStatusLabel.setForeground(initialSave.error() ? UITheme.DANGER_COLOR : UITheme.SUCCESS_COLOR);

        centerHeaderPanel.add(timerBox);
        centerHeaderPanel.add(saveStatusLabel);

        // Top Right: Submit Button
        JPanel actionHeaderPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actionHeaderPanel.setBackground(Color.WHITE);
        submitButton = UITheme.createSuccessButton(viewModel.getSubmitButtonText());
        submitButton.setPreferredSize(new Dimension(140, 38));
        submitButton.setEnabled(viewModel.isSubmitButtonEnabled());
        submitButton.addActionListener(e -> viewModel.requestSubmit());
        actionHeaderPanel.add(submitButton);

        headerBar.add(examInfoPanel, BorderLayout.WEST);
        headerBar.add(centerHeaderPanel, BorderLayout.CENTER);
        headerBar.add(actionHeaderPanel, BorderLayout.EAST);
        topContainer.add(headerBar, BorderLayout.NORTH);

        // Reconnecting offline banner (initially hidden)
        offlineBannerPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        offlineBannerPanel.setBackground(new Color(255, 251, 230));
        offlineBannerPanel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.WARNING_COLOR));
        offlineBannerLabel = new JLabel("⚠️ Mất kết nối tới máy chủ! Hệ thống đang tự động kết nối lại... Bạn vẫn tiếp tục làm bài bình thường.");
        offlineBannerLabel.setFont(UITheme.FONT_BOLD);
        offlineBannerLabel.setForeground(new Color(212, 107, 8));
        offlineBannerPanel.add(offlineBannerLabel);
        offlineBannerPanel.setVisible(viewModel.getOfflineBanner().visible());
        topContainer.add(offlineBannerPanel, BorderLayout.SOUTH);

        rootPanel.add(topContainer, BorderLayout.NORTH);

        // 2. Main Body: Split into Question Display (Left/Center) and Navigation Palette (Right)
        JPanel bodyPanel = new JPanel(new BorderLayout(16, 0));
        bodyPanel.setBackground(UITheme.BG_COLOR);
        bodyPanel.setBorder(new EmptyBorder(16, 20, 16, 20));

        // Question Card
        JPanel questionCard = UITheme.createCardPanel();
        questionCard.setLayout(new BorderLayout(0, 12));

        // Question header: Title & Flag Checkbox
        JPanel qHeader = new JPanel(new BorderLayout());
        qHeader.setBackground(Color.WHITE);
        questionTitleLabel = new JLabel("Câu hỏi 1 / " + viewModel.getTotalQuestions());
        questionTitleLabel.setFont(UITheme.FONT_HEADER);
        questionTitleLabel.setForeground(UITheme.PRIMARY_COLOR);

        markCheckBox = new JCheckBox("🚩 Đánh dấu xem lại sau");
        markCheckBox.setFont(UITheme.FONT_BOLD);
        markCheckBox.setBackground(Color.WHITE);
        markCheckBox.setForeground(new Color(212, 107, 8));
        markCheckBox.setFocusPainted(false);
        markCheckBox.addActionListener(e -> viewModel.setCurrentQuestionMarked(markCheckBox.isSelected()));

        qHeader.add(questionTitleLabel, BorderLayout.WEST);
        qHeader.add(markCheckBox, BorderLayout.EAST);
        questionCard.add(qHeader, BorderLayout.NORTH);

        // Question Content & Options Panel
        JPanel centerQuestionPanel = new JPanel(new BorderLayout(0, 12));
        centerQuestionPanel.setBackground(Color.WHITE);

        questionContentArea = new JTextArea();
        questionContentArea.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        questionContentArea.setLineWrap(true);
        questionContentArea.setWrapStyleWord(true);
        questionContentArea.setEditable(false);
        questionContentArea.setBackground(new Color(250, 250, 250));
        questionContentArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(Color.WHITE);
        optionsGroup = new ButtonGroup();

        centerQuestionPanel.add(questionContentArea, BorderLayout.NORTH);
        centerQuestionPanel.add(new JScrollPane(optionsPanel), BorderLayout.CENTER);
        questionCard.add(centerQuestionPanel, BorderLayout.CENTER);

        // Question Footer: Previous / Next buttons
        JPanel qFooter = new JPanel(new BorderLayout());
        qFooter.setBackground(Color.WHITE);
        qFooter.setBorder(new EmptyBorder(8, 0, 0, 0));

        prevButton = UITheme.createSecondaryButton("← Câu trước");
        prevButton.setPreferredSize(new Dimension(120, 36));
        prevButton.addActionListener(e -> viewModel.previousQuestion());

        nextButton = UITheme.createPrimaryButton("Câu tiếp theo →");
        nextButton.setPreferredSize(new Dimension(140, 36));
        nextButton.addActionListener(e -> viewModel.nextQuestion());

        qFooter.add(prevButton, BorderLayout.WEST);
        qFooter.add(nextButton, BorderLayout.EAST);
        questionCard.add(qFooter, BorderLayout.SOUTH);

        bodyPanel.add(questionCard, BorderLayout.CENTER);

        // Palette Card (Right Side)
        JPanel paletteCard = UITheme.createCardPanel();
        paletteCard.setLayout(new BorderLayout(0, 12));
        paletteCard.setPreferredSize(new Dimension(280, 0));

        JLabel paletteTitle = new JLabel("Danh sách câu hỏi");
        paletteTitle.setFont(UITheme.FONT_HEADER);
        paletteTitle.setForeground(UITheme.TEXT_PRIMARY);
        paletteCard.add(paletteTitle, BorderLayout.NORTH);

        // Palette Button Grid
        JPanel buttonsGrid = new JPanel(new GridLayout(0, 5, 8, 8));
        buttonsGrid.setBackground(Color.WHITE);

        for (int i = 0; i < viewModel.getTotalQuestions(); i++) {
            final int idx = i;
            JButton qBtn = new JButton(String.valueOf(i + 1));
            qBtn.setFont(UITheme.FONT_BOLD);
            qBtn.setFocusPainted(false);
            qBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            qBtn.setBackground(Color.WHITE);
            qBtn.setForeground(UITheme.TEXT_PRIMARY);
            qBtn.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true));
            qBtn.addActionListener(e -> viewModel.goToQuestion(idx));
            paletteButtons.add(qBtn);
            buttonsGrid.add(qBtn);
        }

        JScrollPane paletteScroll = new JScrollPane(buttonsGrid);
        paletteScroll.setBorder(null);
        paletteScroll.setBackground(Color.WHITE);
        paletteCard.add(paletteScroll, BorderLayout.CENTER);

        // Palette Legend
        JPanel legendPanel = new JPanel(new GridLayout(3, 1, 0, 4));
        legendPanel.setBackground(Color.WHITE);
        legendPanel.setBorder(new EmptyBorder(8, 4, 0, 4));

        legendPanel.add(createLegendItem(Color.WHITE, UITheme.BORDER_COLOR, "Chưa trả lời"));
        legendPanel.add(createLegendItem(UITheme.PRIMARY_COLOR, UITheme.PRIMARY_COLOR, "Đã trả lời"));
        legendPanel.add(createLegendItem(new Color(250, 173, 20), new Color(212, 107, 8), "Đánh dấu xem lại"));
        paletteCard.add(legendPanel, BorderLayout.SOUTH);

        bodyPanel.add(paletteCard, BorderLayout.EAST);
        rootPanel.add(bodyPanel, BorderLayout.CENTER);

        setContentPane(rootPanel);
    }

    private JPanel createLegendItem(Color bg, Color border, String text) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        item.setBackground(Color.WHITE);
        JPanel box = new JPanel();
        box.setPreferredSize(new Dimension(14, 14));
        box.setBackground(bg);
        box.setBorder(BorderFactory.createLineBorder(border, 1));
        JLabel lbl = new JLabel(text);
        lbl.setFont(UITheme.FONT_SMALL);
        lbl.setForeground(UITheme.TEXT_SECONDARY);
        item.add(box);
        item.add(lbl);
        return item;
    }

    private void bindViewModel() {
        viewModel.addPropertyChangeListener(evt -> SwingUtilities.invokeLater(() -> onViewModelChanged(evt)));
    }

    private void onViewModelChanged(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case ExamTakingViewModel.PROP_TIMER_TEXT ->
                    timerLabel.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "00:00");
            case ExamTakingViewModel.PROP_TIMER_URGENT -> {
                if (Boolean.TRUE.equals(evt.getNewValue())) {
                    timerLabel.setForeground(UITheme.DANGER_COLOR);
                }
            }
            case ExamTakingViewModel.PROP_SAVE_STATUS -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.SaveStatusState status) {
                    saveStatusLabel.setText(status.text());
                    saveStatusLabel.setForeground(status.error() ? UITheme.DANGER_COLOR : UITheme.SUCCESS_COLOR);
                }
            }
            case ExamTakingViewModel.PROP_OFFLINE_BANNER -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.OfflineBannerState banner) {
                    offlineBannerPanel.setVisible(banner.visible());
                    if (banner.visible()) {
                        offlineBannerLabel.setText(banner.message());
                    }
                }
            }
            case ExamTakingViewModel.PROP_CURRENT_QUESTION -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.QuestionViewState questionState) {
                    renderQuestion(questionState);
                }
            }
            case ExamTakingViewModel.PROP_PALETTE_ITEMS -> {
                @SuppressWarnings("unchecked")
                List<ExamTakingViewModel.PaletteItemState> items =
                        (List<ExamTakingViewModel.PaletteItemState>) evt.getNewValue();
                renderPalette(items);
            }
            case ExamTakingViewModel.PROP_SUBMIT_BUTTON_ENABLED ->
                    submitButton.setEnabled(Boolean.TRUE.equals(evt.getNewValue()));
            case ExamTakingViewModel.PROP_SUBMIT_BUTTON_TEXT ->
                    submitButton.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case ExamTakingViewModel.PROP_TIME_WARNING -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case ExamTakingViewModel.PROP_TIME_UP -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.INFORMATION_MESSAGE);
                }
            }
            case ExamTakingViewModel.PROP_SUBMIT_CONFIRM -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.SubmitConfirmation confirm) {
                    showSubmitConfirmation(confirm);
                }
            }
            case ExamTakingViewModel.PROP_SUBMIT_RESULT -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.SubmitResultSummary summary) {
                    showResultDialog(summary);
                }
            }
            case ExamTakingViewModel.PROP_EXIT_CONFIRM -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.DialogMessage msg) {
                    showExitConfirmation(msg);
                }
            }
            case ExamTakingViewModel.PROP_ERROR_MESSAGE -> {
                if (evt.getNewValue() instanceof ExamTakingViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            default -> {
            }
        }
    }

    private void renderQuestion(ExamTakingViewModel.QuestionViewState state) {
        if (state == null) {
            return;
        }
        questionTitleLabel.setText(state.titleText());
        questionContentArea.setText(state.content());
        markCheckBox.setSelected(state.marked());

        optionsPanel.removeAll();
        optionsGroup.clearSelection();

        for (ExamTakingViewModel.OptionView opt : state.options()) {
            JRadioButton rb = new JRadioButton(opt.displayText());
            rb.setFont(UITheme.FONT_BODY);
            rb.setBackground(Color.WHITE);
            rb.setFocusPainted(false);
            rb.setBorder(new EmptyBorder(8, 8, 8, 8));
            rb.setSelected(opt.selected());
            rb.addActionListener(e -> viewModel.selectOption(opt.id()));

            optionsGroup.add(rb);
            optionsPanel.add(rb);
            optionsPanel.add(Box.createVerticalStrut(4));
        }

        optionsPanel.revalidate();
        optionsPanel.repaint();

        prevButton.setEnabled(state.canGoPrevious());
        nextButton.setEnabled(state.canGoNext());
    }

    private void renderPalette(List<ExamTakingViewModel.PaletteItemState> items) {
        if (items == null) {
            return;
        }
        for (ExamTakingViewModel.PaletteItemState item : items) {
            int idx = item.index();
            if (idx < 0 || idx >= paletteButtons.size()) {
                continue;
            }
            JButton btn = paletteButtons.get(idx);
            switch (item.status()) {
                case MARKED -> {
                    btn.setBackground(new Color(250, 173, 20));
                    btn.setForeground(Color.WHITE);
                }
                case ANSWERED -> {
                    btn.setBackground(UITheme.PRIMARY_COLOR);
                    btn.setForeground(Color.WHITE);
                }
                case UNANSWERED -> {
                    btn.setBackground(Color.WHITE);
                    btn.setForeground(UITheme.TEXT_PRIMARY);
                }
            }

            if (item.current()) {
                btn.setBorder(BorderFactory.createLineBorder(new Color(9, 109, 217), 2, true));
            } else {
                btn.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true));
            }
        }
    }

    private void showSubmitConfirmation(ExamTakingViewModel.SubmitConfirmation confirm) {
        String confirmMessage = String.format(
                "BẠN CÓ CHẮC CHẮN MUỐN NỘP BÀI THI?\n\n" +
                "• Đã trả lời: %d / %d câu hỏi\n" +
                "• Chưa trả lời: %d câu\n\n" +
                "Lưu ý: Sau khi nộp bài, bạn sẽ không thể chỉnh sửa câu trả lời nữa!",
                confirm.answeredCount(), confirm.totalQuestions(), confirm.unansweredCount());

        int choice = JOptionPane.showConfirmDialog(this,
                confirmMessage, "Xác nhận nộp bài thi",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);

        if (choice == JOptionPane.YES_OPTION) {
            viewModel.confirmSubmit();
        }
    }

    private void showResultDialog(ExamTakingViewModel.SubmitResultSummary summary) {
        String msg = String.format(
                "CHÚC MỪNG BẠN ĐÃ HOÀN THÀNH BÀI THI!\n\n" +
                "• Điểm số đạt được: %.2f / 10.0\n" +
                "• Số câu đúng: %d / %d câu\n" +
                "• Thời gian nộp bài: %s\n\n" +
                "Kết quả thi đã được lưu thành công trên hệ thống máy chủ.",
                summary.score(), summary.correctCount(), summary.totalQuestions(), summary.submittedTimeText());

        JOptionPane.showMessageDialog(this, msg, "Kết quả thi trắc nghiệm", JOptionPane.INFORMATION_MESSAGE);

        this.dispose();
        if (onExamFinished != null) {
            onExamFinished.run();
        }
    }

    private void showExitConfirmation(ExamTakingViewModel.DialogMessage msg) {
        int res = JOptionPane.showConfirmDialog(this,
                msg.message(), msg.title(), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (res == JOptionPane.YES_OPTION) {
            this.dispose();
            if (onExamFinished != null) {
                onExamFinished.run();
            }
        }
    }

    @Override
    public void dispose() {
        viewModel.dispose();
        super.dispose();
    }
}
