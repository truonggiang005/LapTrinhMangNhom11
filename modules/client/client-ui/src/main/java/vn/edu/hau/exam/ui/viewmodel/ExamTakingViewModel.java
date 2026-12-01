package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.ui.common.BaseViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.client.service.ExamClientAdapter;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.dto.AnswerItemDto;
import vn.edu.hau.exam.common.dto.OptionDto;
import vn.edu.hau.exam.common.dto.QuestionDto;
import vn.edu.hau.exam.common.dto.StartExamResponse;
import vn.edu.hau.exam.common.dto.SubmitResultDto;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * ViewModel for the Exam Taking screen ({@code ExamTakingFrame}).
 * Manages question navigation, answer/mark state, countdown timer, offline reconnect banner,
 * autosave indicator, and submission workflow without Swing/AWT dependencies.
 */
public class ExamTakingViewModel extends BaseViewModel {

    private static final Logger log = LoggerFactory.getLogger(ExamTakingViewModel.class);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static final String PROP_TIMER_TEXT = "timerText";
    public static final String PROP_TIMER_URGENT = "timerUrgent";
    public static final String PROP_SAVE_STATUS = "saveStatus";
    public static final String PROP_OFFLINE_BANNER = "offlineBanner";
    public static final String PROP_CURRENT_QUESTION = "currentQuestion";
    public static final String PROP_PALETTE_ITEMS = "paletteItems";
    public static final String PROP_SUBMIT_BUTTON_ENABLED = "submitButtonEnabled";
    public static final String PROP_SUBMIT_BUTTON_TEXT = "submitButtonText";
    public static final String PROP_TIME_WARNING = "timeWarning";
    public static final String PROP_TIME_UP = "timeUp";
    public static final String PROP_SUBMIT_CONFIRM = "submitConfirm";
    public static final String PROP_SUBMIT_RESULT = "submitResult";
    public static final String PROP_EXIT_CONFIRM = "exitConfirm";
    public static final String PROP_ERROR_MESSAGE = "errorMessage";

    public enum PaletteStatus {
        UNANSWERED,
        ANSWERED,
        MARKED
    }

    public record OptionView(String id, String displayText, boolean selected) {
    }

    public record QuestionViewState(
            int index,
            int total,
            String titleText,
            String content,
            boolean marked,
            List<OptionView> options,
            boolean canGoPrevious,
            boolean canGoNext
    ) {
    }

    public record PaletteItemState(
            int index,
            String label,
            PaletteStatus status,
            boolean current
    ) {
    }

    public record SaveStatusState(String text, boolean error) {
    }

    public record OfflineBannerState(boolean visible, String message) {
    }

    public record DialogMessage(String title, String message) {
    }

    public record SubmitConfirmation(int answeredCount, int totalQuestions, int unansweredCount) {
    }

    public record SubmitResultSummary(double score, int correctCount, int totalQuestions, String submittedTimeText) {
    }

    private final ExamService examService;
    private final StartExamResponse startExamData;
    private final List<QuestionDto> questions;
    private final ExamClientAdapter clientListener;

    private int currentIndex = 0;
    private String timerText;
    private boolean timerUrgent = true;
    private SaveStatusState saveStatus = new SaveStatusState("Đã lưu", false);
    private OfflineBannerState offlineBanner = new OfflineBannerState(false, "");
    private QuestionViewState currentQuestionState;
    private List<PaletteItemState> paletteItems = Collections.emptyList();
    private boolean submitButtonEnabled = true;
    private String submitButtonText = "NỘP BÀI THI";
    private boolean submitting = false;

    public ExamTakingViewModel(ExamService examService, StartExamResponse startExamData) {
        this.examService = Objects.requireNonNull(examService, "examService must not be null");
        this.startExamData = Objects.requireNonNull(startExamData, "startExamData must not be null");
        this.questions = startExamData.getQuestions() != null
                ? startExamData.getQuestions()
                : Collections.emptyList();
        this.timerText = formatTime(startExamData.getRemainingSeconds());

        this.clientListener = new ExamClientAdapter() {
            @Override
            public void onClockTick(long remainingSeconds) {
                updateTimer(remainingSeconds);
            }

            @Override
            public void onTimeWarning(String message, long remainingSeconds) {
                firePropertyChange(PROP_TIME_WARNING, null,
                        new DialogMessage("Cảnh báo thời gian", safeText(message)));
            }

            @Override
            public void onTimeUp() {
                firePropertyChange(PROP_TIME_UP, null, new DialogMessage(
                        "Hết giờ làm bài",
                        "Đã hết thời gian làm bài!\nHệ thống đang tự động nộp bài thi của bạn..."
                ));
                confirmSubmit();
            }

            @Override
            public void onSaveStatusChanged(String statusText, boolean isError) {
                SaveStatusState oldState = saveStatus;
                saveStatus = new SaveStatusState(safeText(statusText), isError);
                firePropertyChange(PROP_SAVE_STATUS, oldState, saveStatus);
            }

            @Override
            public void onReconnecting(int attemptCount, int delaySeconds) {
                String msg = String.format(
                        "⚠️ Mất kết nối tới máy chủ! Đang tự động kết nối lại (lần %d, sau %ds)... Bạn vẫn tiếp tục làm bài bình thường.",
                        attemptCount, delaySeconds);
                updateOfflineBanner(true, msg);
            }

            @Override
            public void onConnected(String host, int port) {
                updateOfflineBanner(false, "");
            }

            @Override
            public void onDisconnected(String reason) {
                updateOfflineBanner(true, "⚠️ Mất kết nối mạng! Đang tự động kết nối lại tới máy chủ...");
            }
        };
        this.examService.addListener(clientListener);

        refreshQuestionAndPalette();
    }

    public String getWindowTitle() {
        return String.format("Bài thi: %s - %s | Thí sinh: %s",
                safeText(startExamData.getExamTitle()),
                safeText(startExamData.getSubject()),
                safeText(examService.getCurrentFullName()));
    }

    public String getExamTitle() {
        return safeText(startExamData.getExamTitle());
    }

    public String getExamSubtitle() {
        return String.format("Môn: %s | Tổng số câu: %d | Thời gian: %d phút",
                safeText(startExamData.getSubject()),
                questions.size(),
                startExamData.getDurationMinutes());
    }

    public int getTotalQuestions() {
        return questions.size();
    }

    public String getTimerText() {
        return timerText;
    }

    public boolean isTimerUrgent() {
        return timerUrgent;
    }

    public SaveStatusState getSaveStatus() {
        return saveStatus;
    }

    public OfflineBannerState getOfflineBanner() {
        return offlineBanner;
    }

    public QuestionViewState getCurrentQuestionState() {
        return currentQuestionState;
    }

    public List<PaletteItemState> getPaletteItems() {
        return paletteItems;
    }

    public boolean isSubmitButtonEnabled() {
        return submitButtonEnabled;
    }

    public String getSubmitButtonText() {
        return submitButtonText;
    }

    public void goToQuestion(int newIndex) {
        if (newIndex < 0 || newIndex >= questions.size()) {
            return;
        }
        String prevQuestionId = questions.get(currentIndex).getId();
        this.currentIndex = newIndex;
        String currentQuestionId = questions.get(currentIndex).getId();
        examService.onQuestionChanged(prevQuestionId, currentQuestionId);
        refreshQuestionAndPalette();
    }

    public void previousQuestion() {
        goToQuestion(currentIndex - 1);
    }

    public void nextQuestion() {
        goToQuestion(currentIndex + 1);
    }

    public void selectOption(String optionId) {
        QuestionDto currentQuestion = getCurrentQuestionDto();
        if (currentQuestion == null) {
            return;
        }
        boolean marked = resolveMarked(currentQuestion);
        examService.setAnswer(currentQuestion.getId(), optionId, marked);
        refreshQuestionAndPalette();
    }

    public void setCurrentQuestionMarked(boolean marked) {
        QuestionDto currentQuestion = getCurrentQuestionDto();
        if (currentQuestion == null) {
            return;
        }
        String selectedOptId = resolveSelectedOptionId(currentQuestion);
        examService.setAnswer(currentQuestion.getId(), selectedOptId, marked);
        refreshQuestionAndPalette();
    }

    public void requestSubmit() {
        int answeredCount = countAnsweredQuestions();
        int total = questions.size();
        int unanswered = total - answeredCount;
        firePropertyChange(PROP_SUBMIT_CONFIRM, null,
                new SubmitConfirmation(answeredCount, total, unanswered));
    }

    public void confirmSubmit() {
        if (submitting) {
            return;
        }
        submitting = true;
        setSubmitButtonState(false, "Đang nộp bài...");

        examService.submit(startExamData.getAttemptId())
                .thenAccept(result -> {
                    submitting = false;
                    dispose();
                    double score = result != null && result.getScore() != null ? result.getScore() : 0.0;
                    int correct = result != null && result.getCorrectCount() != null ? result.getCorrectCount() : 0;
                    int total = result != null && result.getTotalQuestions() != null
                            ? result.getTotalQuestions()
                            : questions.size();
                    String timeStr = LocalTime.now().format(TIME_FORMATTER);
                    firePropertyChange(PROP_SUBMIT_RESULT, null,
                            new SubmitResultSummary(score, correct, total, timeStr));
                })
                .exceptionally(ex -> {
                    submitting = false;
                    setSubmitButtonState(true, "NỘP BÀI THI");
                    String errMsg = unwrapErrorMessage(ex);
                    log.error("Lỗi khi nộp bài attempt={}: {}", startExamData.getAttemptId(), errMsg, ex);
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi nộp bài",
                            "Lỗi khi nộp bài: " + errMsg + "\nHãy thử lại hoặc nhờ giám thị trợ giúp."
                    ));
                    return null;
                });
    }

    public void requestExit() {
        firePropertyChange(PROP_EXIT_CONFIRM, null, new DialogMessage(
                "Cảnh báo thoát bài thi",
                "Bài thi đang diễn ra! Nếu thoát màn hình, thời gian thi vẫn sẽ tiếp tục trôi.\n"
                        + "Bạn có chắc chắn muốn quay lại danh sách ca thi không?"
        ));
    }

    @Override
    public void dispose() {
        examService.removeListener(clientListener);
    }

    private void updateTimer(long remainingSeconds) {
        String oldTimer = this.timerText;
        String newTimer = formatTime(remainingSeconds);
        this.timerText = newTimer;
        if (!Objects.equals(oldTimer, newTimer)) {
            firePropertyChange(PROP_TIMER_TEXT, oldTimer, newTimer);
        }

        boolean newUrgent = remainingSeconds <= 300;
        if (newUrgent && !this.timerUrgent) {
            this.timerUrgent = true;
            firePropertyChange(PROP_TIMER_URGENT, false, true);
        } else if (!newUrgent && this.timerUrgent) {
            this.timerUrgent = false;
            firePropertyChange(PROP_TIMER_URGENT, true, false);
        } else if (newUrgent) {
            firePropertyChange(PROP_TIMER_URGENT, false, true);
        }
    }

    private void updateOfflineBanner(boolean visible, String message) {
        OfflineBannerState oldBanner = this.offlineBanner;
        this.offlineBanner = new OfflineBannerState(visible, message);
        firePropertyChange(PROP_OFFLINE_BANNER, oldBanner, this.offlineBanner);
    }

    private void setSubmitButtonState(boolean enabled, String text) {
        boolean oldEnabled = this.submitButtonEnabled;
        String oldText = this.submitButtonText;
        this.submitButtonEnabled = enabled;
        this.submitButtonText = text;
        if (oldEnabled != enabled) {
            firePropertyChange(PROP_SUBMIT_BUTTON_ENABLED, oldEnabled, enabled);
        }
        if (!Objects.equals(oldText, text)) {
            firePropertyChange(PROP_SUBMIT_BUTTON_TEXT, oldText, text);
        }
    }

    private void refreshQuestionAndPalette() {
        QuestionViewState oldQuestion = this.currentQuestionState;
        this.currentQuestionState = buildCurrentQuestionState();
        firePropertyChange(PROP_CURRENT_QUESTION, oldQuestion, this.currentQuestionState);

        List<PaletteItemState> oldPalette = this.paletteItems;
        this.paletteItems = buildPaletteItems();
        firePropertyChange(PROP_PALETTE_ITEMS, oldPalette, this.paletteItems);
    }

    private QuestionViewState buildCurrentQuestionState() {
        QuestionDto currentQuestion = getCurrentQuestionDto();
        if (currentQuestion == null) {
            return new QuestionViewState(0, 0, "Câu hỏi 0 / 0", "", false, Collections.emptyList(), false, false);
        }

        boolean marked = resolveMarked(currentQuestion);
        String selectedOptionId = resolveSelectedOptionId(currentQuestion);

        List<OptionDto> rawOptions = currentQuestion.getOptions() != null
                ? currentQuestion.getOptions()
                : Collections.emptyList();
        List<OptionView> optionViews = new ArrayList<>(rawOptions.size());
        for (OptionDto opt : rawOptions) {
            String display = String.format(" %s.  %s", safeText(opt.getOptionKey()), safeText(opt.getContent()));
            boolean isSelected = selectedOptionId != null && selectedOptionId.equals(opt.getId());
            optionViews.add(new OptionView(opt.getId(), display, isSelected));
        }

        return new QuestionViewState(
                currentIndex,
                questions.size(),
                String.format("Câu hỏi %d / %d", currentIndex + 1, questions.size()),
                safeText(currentQuestion.getContent()),
                marked,
                Collections.unmodifiableList(optionViews),
                currentIndex > 0,
                currentIndex < questions.size() - 1
        );
    }

    private List<PaletteItemState> buildPaletteItems() {
        if (questions.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, AnswerItemDto> answers = getAnswersMapSafe();
        List<PaletteItemState> items = new ArrayList<>(questions.size());
        for (int i = 0; i < questions.size(); i++) {
            QuestionDto q = questions.get(i);
            AnswerItemDto ans = answers.get(q.getId());
            String selectedOptId = ans != null ? ans.getSelectedOptionId() : q.getSelectedOptionId();
            boolean marked = ans != null ? ans.isMarked() : q.isMarked();
            boolean answered = selectedOptId != null && !selectedOptId.isBlank();

            PaletteStatus status;
            if (marked) {
                status = PaletteStatus.MARKED;
            } else if (answered) {
                status = PaletteStatus.ANSWERED;
            } else {
                status = PaletteStatus.UNANSWERED;
            }
            items.add(new PaletteItemState(i, String.valueOf(i + 1), status, i == currentIndex));
        }
        return Collections.unmodifiableList(items);
    }

    private int countAnsweredQuestions() {
        Map<String, AnswerItemDto> answers = getAnswersMapSafe();
        int count = 0;
        for (QuestionDto q : questions) {
            AnswerItemDto ans = answers.get(q.getId());
            String selectedOptId = ans != null ? ans.getSelectedOptionId() : q.getSelectedOptionId();
            if (selectedOptId != null && !selectedOptId.isBlank()) {
                count++;
            }
        }
        return count;
    }

    private QuestionDto getCurrentQuestionDto() {
        if (currentIndex < 0 || currentIndex >= questions.size()) {
            return null;
        }
        return questions.get(currentIndex);
    }

    private boolean resolveMarked(QuestionDto question) {
        AnswerItemDto existing = getAnswersMapSafe().get(question.getId());
        return existing != null ? existing.isMarked() : question.isMarked();
    }

    private String resolveSelectedOptionId(QuestionDto question) {
        AnswerItemDto existing = getAnswersMapSafe().get(question.getId());
        return existing != null ? existing.getSelectedOptionId() : question.getSelectedOptionId();
    }

    private Map<String, AnswerItemDto> getAnswersMapSafe() {
        Map<String, AnswerItemDto> answers = examService.getAnswersMap();
        return answers != null ? answers : Collections.emptyMap();
    }

    private String formatTime(long totalSeconds) {
        if (totalSeconds < 0) {
            totalSeconds = 0;
        }
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private String safeText(String value) {
        return value != null ? value : "";
    }

    private String unwrapErrorMessage(Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        return cause != null && cause.getMessage() != null ? cause.getMessage() : "Lỗi không xác định";
    }
}
