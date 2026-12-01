package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.ui.common.BaseViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.client.service.ExamClientAdapter;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.dto.ExamItemDto;
import vn.edu.hau.exam.common.dto.ExamListResponse;
import vn.edu.hau.exam.common.dto.StartExamResponse;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * ViewModel for the Student Portal screen ({@code StudentMainFrame}).
 * Manages exam listing, filtering, connection status, retake submission, and exam entry commands
 * without referencing any Swing UI components.
 */
public class StudentMainViewModel extends BaseViewModel {

    private static final Logger log = LoggerFactory.getLogger(StudentMainViewModel.class);
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final String DISCONNECTED_PREFIX = "[MẤT KẾT NỐI] ";
    private static final String DEFAULT_RETAKE_REASON =
            "Em gặp sự cố thiết bị hoặc mất kết nối trong quá trình thi, kính mong Thầy/Cô cho phép em được thi lại.";

    public static final String PROP_WINDOW_TITLE = "windowTitle";
    public static final String PROP_CONNECTED = "connected";
    public static final String PROP_LOADING = "loading";
    public static final String PROP_REFRESH_ENABLED = "refreshEnabled";
    public static final String PROP_EXAMS = "exams";
    public static final String PROP_START_BUTTON_ENABLED = "startButtonEnabled";
    public static final String PROP_START_BUTTON_TEXT = "startButtonText";
    public static final String PROP_RETAKE_BUTTON_ENABLED = "retakeButtonEnabled";
    public static final String PROP_RETAKE_BUTTON_TEXT = "retakeButtonText";
    public static final String PROP_INFO_MESSAGE = "infoMessage";
    public static final String PROP_WARNING_MESSAGE = "warningMessage";
    public static final String PROP_ERROR_MESSAGE = "errorMessage";
    public static final String PROP_START_EXAM_CONFIRM = "startExamConfirm";
    public static final String PROP_EXAM_STARTED = "examStarted";
    public static final String PROP_RETAKE_PROMPT = "retakePrompt";
    public static final String PROP_LOGGED_OUT = "loggedOut";

    public enum StatusFilter {
        ALL("TẤT CẢ", "ALL"),
        OPEN("Đang diễn ra", "OPEN"),
        IN_PROGRESS("Đang làm bài dở", "IN_PROGRESS"),
        NOT_OPEN("Chưa mở", "NOT_OPEN"),
        SUBMITTED("Đã nộp bài", "SUBMITTED"),
        CLOSED("Đã kết thúc", "CLOSED");

        private final String label;
        private final String apiValue;

        StatusFilter(String label, String apiValue) {
            this.label = label;
            this.apiValue = apiValue;
        }

        public String getLabel() {
            return label;
        }

        public String getApiValue() {
            return apiValue;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record ExamRow(
            String id,
            String title,
            String subject,
            String durationText,
            String openTimeText,
            String closeTimeText,
            int totalQuestions,
            String statusText,
            String scoreText
    ) {
    }

    public record DialogMessage(String title, String message) {
    }

    public record StartExamConfirmation(String title, String subject, int durationMinutes) {
    }

    public record RetakePrompt(String examTitle, String subject, String defaultReason) {
    }

    private final ExamService examService;
    private final String baseTitle;
    private final ExamClientAdapter connectionListener;

    private List<ExamItemDto> currentExams = Collections.emptyList();
    private List<ExamRow> examRows = Collections.emptyList();
    private StatusFilter statusFilter = StatusFilter.ALL;
    private String searchKeyword = "";
    private int selectedRowIndex = -1;

    private boolean connected;
    private boolean loading = false;
    private boolean startingExam = false;
    private boolean submittingRetake = false;
    private String windowTitle;
    private boolean startButtonEnabled = false;
    private String startButtonText = "VÀO THI NGAY";
    private boolean retakeButtonEnabled = false;
    private String retakeButtonText = "XIN THI LẠI";

    public StudentMainViewModel(ExamService examService) {
        this.examService = Objects.requireNonNull(examService, "examService must not be null");
        this.baseTitle = "Cổng Thi Trực Tuyến - Thí Sinh: " + safeText(examService.getCurrentFullName());
        this.connected = examService.isConnected();
        this.windowTitle = this.connected ? this.baseTitle : DISCONNECTED_PREFIX + this.baseTitle;

        this.connectionListener = new ExamClientAdapter() {
            @Override
            public void onDisconnected(String reason) {
                applyConnectionState(false, DISCONNECTED_PREFIX + baseTitle);
            }

            @Override
            public void onReconnecting(int attemptCount, int delaySeconds) {
                String title = String.format("%s(Thử lại #%d sau %ds) %s",
                        DISCONNECTED_PREFIX, attemptCount, delaySeconds, baseTitle);
                applyConnectionState(false, title);
            }

            @Override
            public void onConnected(String host, int port) {
                applyConnectionState(true, baseTitle);
                loadExams();
            }
        };
        this.examService.addListener(connectionListener);
    }

    public String getBaseTitle() {
        return baseTitle;
    }

    public String getWindowTitle() {
        return windowTitle;
    }

    public String getUserInfoText() {
        return String.format("Sinh viên: %s (%s) - Vai trò: Sinh viên",
                safeText(examService.getCurrentFullName()),
                safeText(examService.getCurrentUsername()));
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isLoading() {
        return loading;
    }

    public boolean isRefreshEnabled() {
        return connected && !loading;
    }

    public List<ExamRow> getExamRows() {
        return examRows;
    }

    public boolean isStartButtonEnabled() {
        return startButtonEnabled;
    }

    public String getStartButtonText() {
        return startButtonText;
    }

    public boolean isRetakeButtonEnabled() {
        return retakeButtonEnabled;
    }

    public String getRetakeButtonText() {
        return retakeButtonText;
    }

    public void setStatusFilter(StatusFilter filter) {
        this.statusFilter = filter != null ? filter : StatusFilter.ALL;
    }

    public StatusFilter getStatusFilter() {
        return statusFilter;
    }

    public void setSearchKeyword(String keyword) {
        this.searchKeyword = keyword != null ? keyword.trim() : "";
    }

    public void selectExamRow(int rowIndex) {
        this.selectedRowIndex = rowIndex;
        recomputeActionStates();
    }

    public void loadExams(StatusFilter filter, String keyword) {
        setStatusFilter(filter);
        setSearchKeyword(keyword);
        loadExams();
    }

    public void loadExams() {
        if (!examService.isConnected()) {
            return;
        }

        String kw = searchKeyword.isEmpty() ? null : searchKeyword;
        String filter = statusFilter.getApiValue();

        setLoadingState(true);

        examService.listExams(kw, filter, 1, 50, true)
                .thenAccept(response -> {
                    setLoadingState(false);
                    applyExamListResponse(response);
                })
                .exceptionally(ex -> {
                    setLoadingState(false);
                    String errMsg = unwrapErrorMessage(ex);
                    log.error("Lỗi tải danh sách ca thi: {}", errMsg, ex);
                    firePropertyChange(PROP_ERROR_MESSAGE, null,
                            new DialogMessage("Thông báo lỗi", "Lỗi tải danh sách ca thi: " + errMsg));
                    return null;
                });
    }

    public void requestStartExam() {
        if (!examService.isConnected()) {
            return;
        }
        ExamItemDto selected = getSelectedExam();
        if (selected == null) {
            return;
        }
        firePropertyChange(PROP_START_EXAM_CONFIRM, null,
                new StartExamConfirmation(selected.getTitle(), selected.getSubject(), selected.getDurationMinutes()));
    }

    public void confirmStartExam() {
        if (!examService.isConnected()) {
            return;
        }
        ExamItemDto selected = getSelectedExam();
        if (selected == null) {
            return;
        }

        startingExam = true;
        recomputeActionStates();

        examService.startExam(selected.getId())
                .thenAccept(startResp -> {
                    startingExam = false;
                    recomputeActionStates();
                    firePropertyChange(PROP_EXAM_STARTED, null, startResp);
                })
                .exceptionally(ex -> {
                    startingExam = false;
                    recomputeActionStates();
                    String errMsg = unwrapErrorMessage(ex);
                    log.error("Không thể vào thi {}: {}", selected.getId(), errMsg, ex);
                    firePropertyChange(PROP_ERROR_MESSAGE, null,
                            new DialogMessage("Lỗi vào thi", "Không thể vào thi: " + errMsg));
                    return null;
                });
    }

    public void requestRetakeDialog() {
        if (!examService.isConnected()) {
            return;
        }
        ExamItemDto selected = getSelectedExam();
        if (selected == null) {
            return;
        }
        firePropertyChange(PROP_RETAKE_PROMPT, null,
                new RetakePrompt(selected.getTitle(), selected.getSubject(), DEFAULT_RETAKE_REASON));
    }

    public void submitRetakeRequest(String reasonInput) {
        if (!examService.isConnected()) {
            return;
        }
        ExamItemDto selected = getSelectedExam();
        if (selected == null) {
            return;
        }

        String reason = reasonInput != null ? reasonInput.trim() : "";
        if (reason.isEmpty()) {
            firePropertyChange(PROP_WARNING_MESSAGE, null,
                    new DialogMessage("Thông báo", "Vui lòng nhập lý do xin thi lại!"));
            return;
        }

        submittingRetake = true;
        recomputeActionStates();

        examService.requestRetake(selected.getId(), reason)
                .thenAccept(dto -> {
                    submittingRetake = false;
                    recomputeActionStates();
                    firePropertyChange(PROP_INFO_MESSAGE, null,
                            new DialogMessage(
                                    "Gửi yêu cầu thành công",
                                    "Đã gửi yêu cầu xin thi lại thành công!\nVui lòng chờ Giảng viên phê duyệt để bắt đầu làm bài lại."
                            ));
                    loadExams();
                })
                .exceptionally(ex -> {
                    submittingRetake = false;
                    recomputeActionStates();
                    String errMsg = unwrapErrorMessage(ex);
                    log.error("Lỗi gửi yêu cầu xin thi lại {}: {}", selected.getId(), errMsg, ex);
                    firePropertyChange(PROP_ERROR_MESSAGE, null,
                            new DialogMessage("Lỗi gửi yêu cầu", "Lỗi gửi yêu cầu xin thi lại: " + errMsg));
                    return null;
                });
    }

    public void logout() {
        dispose();
        examService.disconnect();
        firePropertyChange(PROP_LOGGED_OUT, false, true);
    }

    @Override
    public void dispose() {
        examService.removeListener(connectionListener);
    }

    private void applyConnectionState(boolean newConnected, String newTitle) {
        boolean oldConnected = this.connected;
        boolean oldRefresh = isRefreshEnabled();
        String oldTitle = this.windowTitle;

        this.connected = newConnected;
        this.windowTitle = newTitle;

        if (!Objects.equals(oldTitle, newTitle)) {
            firePropertyChange(PROP_WINDOW_TITLE, oldTitle, newTitle);
        }
        if (oldConnected != newConnected) {
            firePropertyChange(PROP_CONNECTED, oldConnected, newConnected);
        }
        boolean newRefresh = isRefreshEnabled();
        if (oldRefresh != newRefresh) {
            firePropertyChange(PROP_REFRESH_ENABLED, oldRefresh, newRefresh);
        }
        recomputeActionStates();
    }

    private void setLoadingState(boolean newLoading) {
        boolean oldLoading = this.loading;
        boolean oldRefresh = isRefreshEnabled();
        this.loading = newLoading;

        if (oldLoading != newLoading) {
            firePropertyChange(PROP_LOADING, oldLoading, newLoading);
        }
        boolean newRefresh = isRefreshEnabled();
        if (oldRefresh != newRefresh) {
            firePropertyChange(PROP_REFRESH_ENABLED, oldRefresh, newRefresh);
        }
    }

    private void applyExamListResponse(ExamListResponse response) {
        List<ExamItemDto> items = (response != null && response.getExams() != null)
                ? new ArrayList<>(response.getExams())
                : Collections.emptyList();
        this.currentExams = items;
        this.selectedRowIndex = -1;

        List<ExamRow> rows = new ArrayList<>(items.size());
        for (ExamItemDto item : items) {
            String openStr = item.getStartTime() > 0
                    ? DATE_FORMATTER.format(Instant.ofEpochMilli(item.getStartTime()))
                    : "-";
            String closeStr = item.getEndTime() > 0
                    ? DATE_FORMATTER.format(Instant.ofEpochMilli(item.getEndTime()))
                    : "-";
            String scoreStr = item.getScore() != null
                    ? String.format("%.2f", item.getScore())
                    : "-";
            String statusLabel = resolveStatusLabel(item.getStatus(), item.getRetakeStatus());

            rows.add(new ExamRow(
                    item.getId(),
                    item.getTitle(),
                    item.getSubject(),
                    item.getDurationMinutes() + " phút",
                    openStr,
                    closeStr,
                    item.getTotalQuestions(),
                    statusLabel,
                    scoreStr
            ));
        }

        List<ExamRow> oldRows = this.examRows;
        this.examRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_EXAMS, oldRows, this.examRows);
        recomputeActionStates();
    }

    private String resolveStatusLabel(String rawStatus, String retakeStatus) {
        if ("PENDING".equalsIgnoreCase(retakeStatus)) {
            return "Chờ duyệt thi lại";
        }
        if ("REJECTED".equalsIgnoreCase(retakeStatus)) {
            return "Từ chối thi lại";
        }
        if ("OPEN".equalsIgnoreCase(rawStatus)) {
            return "Đang diễn ra";
        }
        if ("IN_PROGRESS".equalsIgnoreCase(rawStatus)) {
            return "Đang làm dở";
        }
        if ("SUBMITTED".equalsIgnoreCase(rawStatus)) {
            return "Đã nộp bài";
        }
        if ("NOT_OPEN".equalsIgnoreCase(rawStatus)) {
            return "Chưa mở";
        }
        if ("CLOSED".equalsIgnoreCase(rawStatus)) {
            return "Đã kết thúc";
        }
        if ("FINALIZED".equalsIgnoreCase(rawStatus)) {
            return "Đã tổng kết";
        }
        return "Chưa mở";
    }

    private void recomputeActionStates() {
        ExamItemDto selected = getSelectedExam();

        boolean newStartEnabled = false;
        String newStartText = "VÀO THI NGAY";
        boolean newRetakeEnabled = false;
        String newRetakeText = "XIN THI LẠI";

        if (connected && selected != null) {
            String status = selected.getStatus();
            boolean canStart = "OPEN".equalsIgnoreCase(status) || "IN_PROGRESS".equalsIgnoreCase(status);
            newStartEnabled = !startingExam && canStart;
            if (startingExam) {
                newStartText = "Đang khởi tạo...";
            } else if ("IN_PROGRESS".equalsIgnoreCase(status)) {
                newStartText = "TIẾP TỤC LÀM BÀI";
            }

            boolean canRequestRetake = "SUBMITTED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status);
            if (submittingRetake) {
                newRetakeEnabled = false;
                newRetakeText = "Đang gửi...";
            } else if ("PENDING".equalsIgnoreCase(selected.getRetakeStatus())) {
                newRetakeEnabled = false;
                newRetakeText = "CHỜ DUYỆT";
            } else if (canRequestRetake) {
                newRetakeEnabled = true;
            }
        }

        boolean oldStartEnabled = this.startButtonEnabled;
        String oldStartText = this.startButtonText;
        boolean oldRetakeEnabled = this.retakeButtonEnabled;
        String oldRetakeText = this.retakeButtonText;

        this.startButtonEnabled = newStartEnabled;
        this.startButtonText = newStartText;
        this.retakeButtonEnabled = newRetakeEnabled;
        this.retakeButtonText = newRetakeText;

        if (oldStartEnabled != newStartEnabled) {
            firePropertyChange(PROP_START_BUTTON_ENABLED, oldStartEnabled, newStartEnabled);
        }
        if (!Objects.equals(oldStartText, newStartText)) {
            firePropertyChange(PROP_START_BUTTON_TEXT, oldStartText, newStartText);
        }
        if (oldRetakeEnabled != newRetakeEnabled) {
            firePropertyChange(PROP_RETAKE_BUTTON_ENABLED, oldRetakeEnabled, newRetakeEnabled);
        }
        if (!Objects.equals(oldRetakeText, newRetakeText)) {
            firePropertyChange(PROP_RETAKE_BUTTON_TEXT, oldRetakeText, newRetakeText);
        }
    }

    private ExamItemDto getSelectedExam() {
        if (selectedRowIndex < 0 || selectedRowIndex >= currentExams.size()) {
            return null;
        }
        return currentExams.get(selectedRowIndex);
    }

    private String safeText(String value) {
        return value != null ? value : "";
    }

    private String unwrapErrorMessage(Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        return cause != null && cause.getMessage() != null ? cause.getMessage() : "Lỗi không xác định";
    }
}
