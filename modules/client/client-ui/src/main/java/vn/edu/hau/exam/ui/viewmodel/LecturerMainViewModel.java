package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.ui.common.BaseViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.client.service.ExamClientAdapter;
import vn.edu.hau.exam.client.repository.SubjectItem;
import vn.edu.hau.exam.client.repository.SubjectRepository;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.dto.CreateExamRequest;
import vn.edu.hau.exam.common.dto.OptionDto;
import vn.edu.hau.exam.common.dto.QuestionDto;
import vn.edu.hau.exam.common.dto.RetakeRequestDto;
import vn.edu.hau.exam.common.dto.ScoreItemDto;
import vn.edu.hau.exam.common.dto.UserDto;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletionException;

/**
 * ViewModel for the Lecturer Portal screen ({@code LecturerMainFrame}).
 * Manages subject catalog, question bank CRUD, visual exam creation & monitoring,
 * scores/stats & CSV export, retake approval workflow, and connection state without Swing/AWT dependencies.
 */
public class LecturerMainViewModel extends BaseViewModel {

    private static final Logger log = LoggerFactory.getLogger(LecturerMainViewModel.class);
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final String DISCONNECTED_PREFIX = "[MẤT KẾT NỐI] ";
    private static final String ALL_SUBJECTS_LABEL = "TẤT CẢ";

    public static final String PROP_WINDOW_TITLE = "windowTitle";
    public static final String PROP_CONNECTED = "connected";
    public static final String PROP_SUBJECT_ROWS = "subjectRows";
    public static final String PROP_SUBJECT_NAMES = "subjectNames";
    public static final String PROP_QUESTION_ROWS = "questionRows";
    public static final String PROP_EXAM_PICK_ROWS = "examPickRows";
    public static final String PROP_SELECTED_QUESTION_COUNT_TEXT = "selectedQuestionCountText";
    public static final String PROP_MONITOR_EXAM_ID = "monitorExamId";
    public static final String PROP_SCORE_EXAM_ID = "scoreExamId";
    public static final String PROP_READINESS_STATUS = "readinessStatus";
    public static final String PROP_MONITOR_STATS = "monitorStats";
    public static final String PROP_SCORE_ROWS = "scoreRows";
    public static final String PROP_SCORE_STATS = "scoreStats";
    public static final String PROP_EXPORT_PROGRESS_VISIBLE = "exportProgressVisible";
    public static final String PROP_EXPORT_PROGRESS_VALUE = "exportProgressValue";
    public static final String PROP_EXPORT_BUTTON_ENABLED = "exportButtonEnabled";
    public static final String PROP_RETAKE_ROWS = "retakeRows";
    public static final String PROP_RETAKE_REFRESH_ENABLED = "retakeRefreshEnabled";
    public static final String PROP_APPROVE_RETAKE_ENABLED = "approveRetakeEnabled";
    public static final String PROP_REJECT_RETAKE_ENABLED = "rejectRetakeEnabled";

    public static final String PROP_INFO_MESSAGE = "infoMessage";
    public static final String PROP_WARNING_MESSAGE = "warningMessage";
    public static final String PROP_ERROR_MESSAGE = "errorMessage";
    public static final String PROP_OPEN_ADD_SUBJECT_DIALOG = "openAddSubjectDialog";
    public static final String PROP_DELETE_SUBJECT_CONFIRM = "deleteSubjectConfirm";
    public static final String PROP_OPEN_ADD_QUESTION_DIALOG = "openAddQuestionDialog";
    public static final String PROP_OPEN_EDIT_QUESTION_DIALOG = "openEditQuestionDialog";
    public static final String PROP_DELETE_QUESTION_CONFIRM = "deleteQuestionConfirm";
    public static final String PROP_SUB_DIALOG_SUCCESS = "subDialogSuccess";
    public static final String PROP_SUB_DIALOG_WARNING = "subDialogWarning";
    public static final String PROP_SUB_DIALOG_ERROR = "subDialogError";
    public static final String PROP_SUB_DIALOG_ERROR_AND_CLOSE = "subDialogErrorAndClose";
    public static final String PROP_OPEN_EXPORT_CSV_CHOOSER = "openExportCsvChooser";
    public static final String PROP_RETAKE_DECISION_CONFIRM = "retakeDecisionConfirm";
    public static final String PROP_LOGGED_OUT = "loggedOut";

    public enum DifficultyFilter {
        ALL("TẤT CẢ", null),
        EASY("Dễ", "EASY"),
        MEDIUM("Trung bình", "MEDIUM"),
        HARD("Khó", "HARD");

        private final String label;
        private final String apiValue;

        DifficultyFilter(String label, String apiValue) {
            this.label = label;
            this.apiValue = apiValue;
        }

        public String getApiValue() {
            return apiValue;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum DifficultyOption {
        EASY("Dễ", "EASY"),
        MEDIUM("Trung bình", "MEDIUM"),
        HARD("Khó", "HARD");

        private final String label;
        private final String apiValue;

        DifficultyOption(String label, String apiValue) {
            this.label = label;
            this.apiValue = apiValue;
        }

        public String getApiValue() {
            return apiValue;
        }

        public static DifficultyOption fromApiValue(String apiValue) {
            if ("EASY".equalsIgnoreCase(apiValue)) {
                return EASY;
            }
            if ("HARD".equalsIgnoreCase(apiValue)) {
                return HARD;
            }
            return MEDIUM;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum ExamTypeOption {
        FIXED("Đề thi cố định"),
        RANDOM_STRUCTURE("Đề thi ngẫu nhiên");

        private final String label;

        ExamTypeOption(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum RetakeFilter {
        ALL("TẤT CẢ", "ALL"),
        PENDING("Chờ duyệt", "PENDING"),
        APPROVED("Đã duyệt", "APPROVED"),
        REJECTED("Từ chối", "REJECTED");

        private final String label;
        private final String apiValue;

        RetakeFilter(String label, String apiValue) {
            this.label = label;
            this.apiValue = apiValue;
        }

        public String getApiValue() {
            return apiValue;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum ReadinessLevel {
        NEUTRAL,
        READY,
        NOT_READY,
        ERROR
    }

    public record DialogMessage(String title, String message) {
    }

    public record SubjectRow(String code, String name, String description) {
    }

    public record DeleteSubjectConfirmation(String code, String name) {
    }

    public record QuestionRow(String id, String subject, String chapterText, String difficultyLabel, String content, int version) {
    }

    public record QuestionAddFormData(List<String> subjectNames, String defaultSubject) {
    }

    public record QuestionEditFormData(
            String id,
            List<String> subjectNames,
            String subject,
            int chapter,
            DifficultyOption difficulty,
            String content
    ) {
    }

    public record DeleteQuestionConfirmation(String questionId) {
    }

    public record ExamPickQuestionRow(boolean selected, String id, String chapterText, String difficultyLabel, String content) {
    }

    public record ReadinessState(String text, ReadinessLevel level) {
    }

    public record MonitorStatsState(String totalAssigned, String notStarted, String inProgress, String submitted) {
    }

    public record ScoreRow(
            String studentCode,
            String fullName,
            String className,
            String scoreText,
            String correctText,
            String submittedAtText,
            String statusLabel
    ) {
    }

    public record ScoreStatsState(String avgText, String highestText, String lowestText, String distributionText) {
    }

    public record RetakeRow(
            String shortId,
            String studentCode,
            String studentName,
            String examId,
            String examTitle,
            String subject,
            String reason,
            String createdAtText,
            String statusLabel
    ) {
    }

    public record RetakeDecisionConfirmation(String requestId, boolean approve, String title, String message) {
    }

    private final ExamService examService;
    private final SubjectRepository subjectRepository;
    private final String baseTitle;
    private final ExamClientAdapter connectionListener;

    private boolean connected;
    private String windowTitle;

    // Tab 1 state
    private List<SubjectRow> subjectRows = Collections.emptyList();
    private List<String> subjectNames = Collections.emptyList();
    private int selectedSubjectRowIndex = -1;

    // Tab 2 state
    private String questionSubjectFilter = ALL_SUBJECTS_LABEL;
    private DifficultyFilter questionDifficultyFilter = DifficultyFilter.ALL;
    private String questionSearchKeyword = "";
    private List<QuestionDto> currentQuestions = Collections.emptyList();
    private List<QuestionRow> questionRows = Collections.emptyList();
    private int selectedQuestionRowIndex = -1;

    // Tab 3 state
    private String selectedExamSubject = "";
    private List<QuestionDto> examPickQuestions = new ArrayList<>();
    private final List<Boolean> examPickSelections = new ArrayList<>();
    private List<ExamPickQuestionRow> examPickRows = Collections.emptyList();
    private String selectedQuestionCountText = "Danh sách câu hỏi của môn đã chọn (Đã chọn: 0 câu hỏi):";
    private String monitorExamId = "exam-001";
    private ReadinessState readinessStatus = new ReadinessState("Chưa kiểm tra đồng bộ", ReadinessLevel.NEUTRAL);
    private MonitorStatsState monitorStats = new MonitorStatsState("0", "0", "0", "0");

    // Tab 4 state
    private String scoreExamId = "exam-001";
    private List<ScoreRow> scoreRows = Collections.emptyList();
    private ScoreStatsState scoreStats = new ScoreStatsState("0.00", "0.00", "0.00", "Chưa có dữ liệu");
    private boolean exportingCsv = false;
    private boolean exportProgressVisible = false;
    private int exportProgressValue = 0;

    // Tab 5 state
    private RetakeFilter retakeFilter = RetakeFilter.ALL;
    private List<RetakeRequestDto> currentRetakeRequests = Collections.emptyList();
    private List<RetakeRow> retakeRows = Collections.emptyList();
    private int selectedRetakeRowIndex = -1;
    private boolean loadingRetake = false;
    private boolean decidingRetake = false;
    private boolean approveRetakeEnabled = false;
    private boolean rejectRetakeEnabled = false;

    public LecturerMainViewModel(ExamService examService, SubjectRepository subjectRepository) {
        this.examService = Objects.requireNonNull(examService, "examService must not be null");
        this.subjectRepository = Objects.requireNonNull(subjectRepository, "subjectRepository must not be null");
        this.baseTitle = "Cổng Giảng Viên - Quản Lý Đào Tạo & Thi Trực Tuyến: " + safeText(examService.getCurrentFullName());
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
                refreshOnlineData();
            }
        };
        this.examService.addListener(connectionListener);
    }

    public String getWindowTitle() {
        return windowTitle;
    }

    public String getUserInfoText() {
        return String.format("Giảng viên: %s (%s) | Vai trò: Giảng viên",
                safeText(examService.getCurrentFullName()),
                safeText(examService.getCurrentUsername()));
    }

    public boolean isConnected() {
        return connected;
    }

    public List<SubjectRow> getSubjectRows() {
        return subjectRows;
    }

    public List<String> getSubjectNames() {
        return subjectNames;
    }

    public List<QuestionRow> getQuestionRows() {
        return questionRows;
    }

    public List<ExamPickQuestionRow> getExamPickRows() {
        return examPickRows;
    }

    public String getSelectedQuestionCountText() {
        return selectedQuestionCountText;
    }

    public String getMonitorExamId() {
        return monitorExamId;
    }

    public ReadinessState getReadinessStatus() {
        return readinessStatus;
    }

    public MonitorStatsState getMonitorStats() {
        return monitorStats;
    }

    public String getScoreExamId() {
        return scoreExamId;
    }

    public List<ScoreRow> getScoreRows() {
        return scoreRows;
    }

    public ScoreStatsState getScoreStats() {
        return scoreStats;
    }

    public boolean isExportProgressVisible() {
        return exportProgressVisible;
    }

    public int getExportProgressValue() {
        return exportProgressValue;
    }

    public boolean isExportButtonEnabled() {
        return connected && !exportingCsv;
    }

    public List<RetakeRow> getRetakeRows() {
        return retakeRows;
    }

    public boolean isRetakeRefreshEnabled() {
        return connected && !loadingRetake;
    }

    public boolean isApproveRetakeEnabled() {
        return approveRetakeEnabled;
    }

    public boolean isRejectRetakeEnabled() {
        return rejectRetakeEnabled;
    }

    public void initialize() {
        loadSubjects();
        refreshOnlineData();
    }

    public void refreshOnlineData() {
        loadQuestions();
        loadSubjectQuestionsForExamPick();
        loadRetakeRequests();
    }

    // =========================================================================
    // Tab 1: Subject Management
    // =========================================================================

    public void loadSubjects() {
        List<SubjectItem> list = subjectRepository.findAll();
        List<SubjectRow> rows = new ArrayList<>(list.size());
        for (SubjectItem s : list) {
            rows.add(new SubjectRow(safeText(s.getCode()), safeText(s.getName()), safeText(s.getDescription())));
        }
        this.selectedSubjectRowIndex = -1;

        List<SubjectRow> oldRows = this.subjectRows;
        this.subjectRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_SUBJECT_ROWS, oldRows, this.subjectRows);

        List<String> oldNames = this.subjectNames;
        List<String> names = Collections.unmodifiableList(subjectRepository.getSubjectNames());
        this.subjectNames = names;
        if (selectedExamSubject.isEmpty() && !names.isEmpty()) {
            selectedExamSubject = names.get(0);
        }
        firePropertyChange(PROP_SUBJECT_NAMES, oldNames, names);
    }

    public void selectSubjectRow(int rowIndex) {
        this.selectedSubjectRowIndex = rowIndex;
    }

    public void requestAddSubject() {
        firePropertyChange(PROP_OPEN_ADD_SUBJECT_DIALOG, null, Boolean.TRUE);
    }

    public void addSubject(String codeInput, String nameInput, String descInput) {
        String code = safeTrim(codeInput);
        String name = safeTrim(nameInput);
        String desc = safeTrim(descInput);

        if (code.isEmpty() || name.isEmpty()) {
            firePropertyChange(PROP_SUB_DIALOG_WARNING, null, new DialogMessage(
                    "Thiếu thông tin",
                    "Vui lòng nhập đầy đủ mã môn và tên môn!"
            ));
            return;
        }

        boolean ok = subjectRepository.add(code, name, desc);
        if (ok) {
            firePropertyChange(PROP_SUB_DIALOG_SUCCESS, null, new DialogMessage(
                    "Thành công",
                    "Thêm môn thi thành công: " + name
            ));
            loadSubjects();
        } else {
            firePropertyChange(PROP_SUB_DIALOG_ERROR, null, new DialogMessage(
                    "Trùng dữ liệu",
                    "Mã môn hoặc tên môn thi này đã tồn tại!"
            ));
        }
    }

    public void requestDeleteSubject() {
        if (selectedSubjectRowIndex < 0 || selectedSubjectRowIndex >= subjectRows.size()) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn môn thi cần xóa!"
            ));
            return;
        }
        SubjectRow row = subjectRows.get(selectedSubjectRowIndex);
        firePropertyChange(PROP_DELETE_SUBJECT_CONFIRM, null,
                new DeleteSubjectConfirmation(row.code(), row.name()));
    }

    public void confirmDeleteSubject(String code) {
        subjectRepository.delete(code);
        loadSubjects();
    }

    // =========================================================================
    // Tab 2: Question Bank
    // =========================================================================

    public void selectQuestionRow(int rowIndex) {
        this.selectedQuestionRowIndex = rowIndex;
    }

    public void loadQuestions(String subjectFilter, DifficultyFilter difficultyFilter, String keyword) {
        this.questionSubjectFilter = subjectFilter != null ? subjectFilter : ALL_SUBJECTS_LABEL;
        this.questionDifficultyFilter = difficultyFilter != null ? difficultyFilter : DifficultyFilter.ALL;
        this.questionSearchKeyword = safeTrim(keyword);
        loadQuestions();
    }

    public void loadQuestions() {
        if (!examService.isConnected()) {
            return;
        }
        String subj = ALL_SUBJECTS_LABEL.equalsIgnoreCase(questionSubjectFilter) ? null : questionSubjectFilter;
        String diffParam = questionDifficultyFilter.getApiValue();
        String kw = questionSearchKeyword.isEmpty() ? null : questionSearchKeyword;

        examService.listQuestions(kw, subj, null, diffParam, 1, 200)
                .thenAccept(resp -> applyLoadedQuestions(resp != null ? resp.getQuestions() : null))
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi tải ngân hàng câu hỏi: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestAddQuestion() {
        if (!examService.isConnected()) {
            return;
        }
        String defaultSubject = !ALL_SUBJECTS_LABEL.equalsIgnoreCase(questionSubjectFilter)
                ? questionSubjectFilter
                : null;
        firePropertyChange(PROP_OPEN_ADD_QUESTION_DIALOG, null,
                new QuestionAddFormData(subjectRepository.getSubjectNames(), defaultSubject));
    }

    public void createQuestion(String subject, int chapter, DifficultyOption difficulty, String contentInput,
                               String optA, String optB, String optC, String optD, int correctIndex) {
        if (!examService.isConnected()) {
            return;
        }
        String content = safeTrim(contentInput);
        if (content.isEmpty() || optA == null || optA.isBlank() || optB == null || optB.isBlank()) {
            firePropertyChange(PROP_SUB_DIALOG_WARNING, null, new DialogMessage(
                    "Thiếu thông tin",
                    "Vui lòng nhập nội dung câu hỏi và các phương án trả lời!"
            ));
            return;
        }

        QuestionDto newQ = new QuestionDto();
        newQ.setSubject(subject);
        newQ.setChapter(chapter);
        newQ.setDifficulty(difficulty != null ? difficulty.getApiValue() : DifficultyOption.MEDIUM.getApiValue());
        newQ.setContent(content);

        List<OptionDto> options = List.of(
                new OptionDto("opt-1", "A", safeTrim(optA), correctIndex == 0),
                new OptionDto("opt-2", "B", safeTrim(optB), correctIndex == 1),
                new OptionDto("opt-3", "C", safeTrim(optC), correctIndex == 2),
                new OptionDto("opt-4", "D", safeTrim(optD), correctIndex == 3)
        );
        newQ.setOptions(options);

        examService.createQuestion(newQ)
                .thenAccept(created -> {
                    firePropertyChange(PROP_SUB_DIALOG_SUCCESS, null, new DialogMessage(
                            "Thành công",
                            "Tạo câu hỏi thành công!"
                    ));
                    loadQuestions();
                    loadSubjectQuestionsForExamPick();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_SUB_DIALOG_ERROR, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi tạo câu hỏi: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestEditQuestion() {
        if (!examService.isConnected()) {
            return;
        }
        QuestionDto targetQ = getSelectedQuestion();
        if (targetQ == null) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn một câu hỏi để chỉnh sửa!"
            ));
            return;
        }

        QuestionEditFormData formData = new QuestionEditFormData(
                targetQ.getId(),
                subjectRepository.getSubjectNames(),
                safeText(targetQ.getSubject()),
                targetQ.getChapter() != null ? targetQ.getChapter() : 1,
                DifficultyOption.fromApiValue(targetQ.getDifficulty()),
                safeText(targetQ.getContent())
        );
        firePropertyChange(PROP_OPEN_EDIT_QUESTION_DIALOG, null, formData);
    }

    public void updateQuestion(String questionId, String subject, int chapter, DifficultyOption difficulty, String contentInput) {
        if (!examService.isConnected()) {
            return;
        }
        QuestionDto source = findQuestionById(questionId);
        if (source == null) {
            return;
        }

        QuestionDto payload = new QuestionDto();
        payload.setId(source.getId());
        payload.setOrderNum(source.getOrderNum());
        payload.setOptions(source.getOptions());
        payload.setVersion(source.getVersion());
        payload.setSubject(subject);
        payload.setChapter(chapter);
        payload.setDifficulty(difficulty != null ? difficulty.getApiValue() : DifficultyOption.MEDIUM.getApiValue());
        payload.setContent(safeTrim(contentInput));

        examService.updateQuestion(payload)
                .thenAccept(updated -> {
                    firePropertyChange(PROP_SUB_DIALOG_SUCCESS, null, new DialogMessage(
                            "Thành công",
                            "Cập nhật câu hỏi thành công!"
                    ));
                    loadQuestions();
                    loadSubjectQuestionsForExamPick();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_SUB_DIALOG_ERROR_AND_CLOSE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi cập nhật: " + unwrapErrorMessage(ex)
                    ));
                    loadQuestions();
                    return null;
                });
    }

    public void requestDeleteQuestion() {
        if (!examService.isConnected()) {
            return;
        }
        QuestionDto targetQ = getSelectedQuestion();
        if (targetQ == null) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn câu hỏi cần xóa!"
            ));
            return;
        }
        firePropertyChange(PROP_DELETE_QUESTION_CONFIRM, null,
                new DeleteQuestionConfirmation(targetQ.getId()));
    }

    public void confirmDeleteQuestion(String questionId) {
        if (!examService.isConnected()) {
            return;
        }
        examService.deleteQuestion(questionId)
                .thenAccept(v -> {
                    firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                            "Thành công",
                            "Xóa câu hỏi thành công!"
                    ));
                    loadQuestions();
                    loadSubjectQuestionsForExamPick();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi xóa câu hỏi: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    // =========================================================================
    // Tab 3: Create Exam & Monitor
    // =========================================================================

    public void loadSubjectQuestionsForExamPick(String subject) {
        this.selectedExamSubject = safeText(subject);
        loadSubjectQuestionsForExamPick();
    }

    public void loadSubjectQuestionsForExamPick() {
        if (!examService.isConnected() || selectedExamSubject.isBlank()) {
            return;
        }

        examService.listQuestions(null, selectedExamSubject, null, null, 1, 200)
                .thenAccept(resp -> applyExamPickQuestions(resp != null ? resp.getQuestions() : null))
                .exceptionally(ex -> {
                    applyExamPickQuestions(Collections.emptyList());
                    return null;
                });
    }

    public void setExamPickRowSelected(int rowIndex, boolean selected) {
        if (rowIndex < 0 || rowIndex >= examPickSelections.size()) {
            return;
        }
        examPickSelections.set(rowIndex, selected);
        publishExamPickState(false);
    }

    public void setAllExamQuestionsSelected(boolean selected) {
        for (int i = 0; i < examPickSelections.size(); i++) {
            examPickSelections.set(i, selected);
        }
        publishExamPickState(true);
    }

    public void selectRandomExamQuestions(int count) {
        int totalRows = examPickSelections.size();
        if (totalRows == 0) {
            return;
        }
        for (int i = 0; i < totalRows; i++) {
            examPickSelections.set(i, false);
        }
        List<Integer> indices = new ArrayList<>(totalRows);
        for (int i = 0; i < totalRows; i++) {
            indices.add(i);
        }
        Collections.shuffle(indices);

        int pick = Math.max(0, Math.min(count, totalRows));
        for (int i = 0; i < pick; i++) {
            examPickSelections.set(indices.get(i), true);
        }
        publishExamPickState(true);
    }

    public void createExam(String titleInput, String subject, int durationMinutes) {
        if (!examService.isConnected()) {
            return;
        }
        String title = safeTrim(titleInput);
        if (title.isEmpty()) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thiếu thông tin",
                    "Vui lòng nhập tên ca thi!"
            ));
            return;
        }

        List<String> chosenQuestionIds = new ArrayList<>();
        for (int i = 0; i < examPickQuestions.size() && i < examPickSelections.size(); i++) {
            if (Boolean.TRUE.equals(examPickSelections.get(i))) {
                chosenQuestionIds.add(examPickQuestions.get(i).getId());
            }
        }

        if (chosenQuestionIds.isEmpty()) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Chưa chọn câu hỏi",
                    "Vui lòng chọn ít nhất 1 câu hỏi cho ca thi này!\n(Nếu chưa có câu hỏi, hãy sang Tab Ngân Hàng Câu Hỏi để tạo)"
            ));
            return;
        }

        examService.listUsers(null, "STUDENT", 1, 100)
                .thenAccept(userResp -> {
                    List<String> studentIds = new ArrayList<>();
                    if (userResp != null && userResp.getUsers() != null) {
                        for (UserDto u : userResp.getUsers()) {
                            studentIds.add(u.getId());
                        }
                    }
                    if (studentIds.isEmpty()) {
                        studentIds.addAll(Arrays.asList("usr-sv-01", "usr-sv-02", "usr-sv-03", "usr-sv-04", "usr-sv-05"));
                    }

                    long now = System.currentTimeMillis();
                    CreateExamRequest req = new CreateExamRequest();
                    req.setTitle(title);
                    req.setSubject(subject);
                    req.setDurationMinutes(durationMinutes);
                    req.setStartTime(now);
                    req.setEndTime(now + (long) durationMinutes * 60L * 1000L * 4L);
                    req.setExamType("FIXED");
                    req.setQuestionIds(chosenQuestionIds);
                    req.setAssignedStudentIds(studentIds);

                    examService.createExam(req)
                            .thenAccept(exam -> {
                                String createdId = exam != null ? safeText(exam.getId()) : "";
                                String createdTitle = exam != null ? safeText(exam.getTitle()) : title;
                                String createdSubj = exam != null ? safeText(exam.getSubject()) : safeText(subject);

                                firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                                        "Tạo ca thi thành công",
                                        "Tạo ca thi thành công!\n"
                                                + "• Mã ca thi: " + createdId + "\n"
                                                + "• Tên ca thi: " + createdTitle + "\n"
                                                + "• Môn thi: " + createdSubj + "\n"
                                                + "• Số lượng câu hỏi: " + chosenQuestionIds.size() + "\n"
                                                + "• Số sinh viên dự thi: " + studentIds.size()
                                ));

                                if (!createdId.isEmpty()) {
                                    setMonitorExamId(createdId);
                                    setScoreExamId(createdId);
                                    checkReadiness(createdId);
                                    refreshMonitor(createdId);
                                }
                            })
                            .exceptionally(ex -> {
                                firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                                        "Lỗi",
                                        "Lỗi tạo ca thi: " + unwrapErrorMessage(ex)
                                ));
                                return null;
                            });
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi lấy danh sách sinh viên: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void checkReadiness(String examIdInput) {
        if (!examService.isConnected()) {
            return;
        }
        String examId = safeTrim(examIdInput);
        if (examId.isEmpty()) {
            return;
        }
        this.monitorExamId = examId;
        updateReadinessStatus(new ReadinessState("Đang kiểm tra 4 máy chủ...", ReadinessLevel.NEUTRAL));

        examService.getExamReadiness(examId)
                .thenAccept(dto -> {
                    if (dto != null && dto.isReady()) {
                        updateReadinessStatus(new ReadinessState("● Đã đồng bộ sẵn sàng trên cả 4 máy chủ", ReadinessLevel.READY));
                    } else {
                        updateReadinessStatus(new ReadinessState("● Chưa đồng bộ đủ 4 máy chủ", ReadinessLevel.NOT_READY));
                    }
                })
                .exceptionally(ex -> {
                    updateReadinessStatus(new ReadinessState("Lỗi kiểm tra đồng bộ", ReadinessLevel.ERROR));
                    return null;
                });
    }

    public void refreshMonitor(String examIdInput) {
        if (!examService.isConnected()) {
            return;
        }
        String examId = safeTrim(examIdInput);
        if (examId.isEmpty()) {
            return;
        }
        this.monitorExamId = examId;

        examService.getExamMonitor(examId)
                .thenAccept(dto -> {
                    if (dto == null) {
                        return;
                    }
                    MonitorStatsState oldStats = this.monitorStats;
                    this.monitorStats = new MonitorStatsState(
                            String.valueOf(dto.getTotalAssigned()),
                            String.valueOf(dto.getNotStartedCount()),
                            String.valueOf(dto.getInProgressCount()),
                            String.valueOf(dto.getSubmittedCount())
                    );
                    firePropertyChange(PROP_MONITOR_STATS, oldStats, this.monitorStats);
                })
                .exceptionally(ex -> {
                    log.warn("Lỗi giám sát ca thi: {}", unwrapErrorMessage(ex));
                    return null;
                });
    }

    // =========================================================================
    // Tab 4: Scores & CSV Export
    // =========================================================================

    public void loadScoresAndStats(String examIdInput) {
        if (!examService.isConnected()) {
            return;
        }
        String examId = safeTrim(examIdInput);
        if (examId.isEmpty()) {
            return;
        }
        this.scoreExamId = examId;

        examService.getScores(examId, null, 1, 100, "score_desc")
                .thenAccept(resp -> applyScores(resp != null ? resp.getScores() : null))
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi tải bảng điểm: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });

        examService.getStats(examId)
                .thenAccept(stats -> {
                    if (stats == null) {
                        return;
                    }
                    String avgStr = stats.getAverageScore() != null ? String.format("%.2f", stats.getAverageScore()) : "0.00";
                    String highStr = stats.getHighestScore() != null ? String.format("%.2f", stats.getHighestScore()) : "0.00";
                    String lowStr = stats.getLowestScore() != null ? String.format("%.2f", stats.getLowestScore()) : "0.00";
                    String distStr = scoreStats.distributionText();
                    if (stats.getScoreDistribution() != null) {
                        Map<String, Integer> dist = stats.getScoreDistribution();
                        distStr = String.format("0-5: %d | 5-7: %d | 7-9: %d | 9-10: %d",
                                dist.getOrDefault("0-5", 0),
                                dist.getOrDefault("5-7", 0),
                                dist.getOrDefault("7-9", 0),
                                dist.getOrDefault("9-10", 0));
                    }

                    ScoreStatsState oldStats = this.scoreStats;
                    this.scoreStats = new ScoreStatsState(avgStr, highStr, lowStr, distStr);
                    firePropertyChange(PROP_SCORE_STATS, oldStats, this.scoreStats);
                })
                .exceptionally(ex -> null);
    }

    public void requestExportScoresCsv(String examIdInput) {
        if (!examService.isConnected()) {
            return;
        }
        String examId = safeTrim(examIdInput);
        if (examId.isEmpty()) {
            return;
        }
        this.scoreExamId = examId;
        firePropertyChange(PROP_OPEN_EXPORT_CSV_CHOOSER, null, "BangDiem_" + examId + ".csv");
    }

    public void exportScoresCsv(String examIdInput, Path targetPath) {
        if (!examService.isConnected() || targetPath == null) {
            return;
        }
        String examId = safeTrim(examIdInput);
        if (examId.isEmpty()) {
            return;
        }

        setExportState(true, true, 0);

        examService.fetchAllScores(examId, progress -> setExportProgress((int) (progress * 100)))
                .thenAccept(scores -> {
                    List<ScoreItemDto> safeScores = scores != null ? scores : Collections.emptyList();
                    try (OutputStream fos = Files.newOutputStream(targetPath);
                         OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
                         PrintWriter pw = new PrintWriter(osw)) {

                        fos.write(0xEF);
                        fos.write(0xBB);
                        fos.write(0xBF);

                        pw.println("STT,Mã sinh viên,Họ và tên,Điểm số,Số câu đúng,Thời gian nộp bài,Trạng thái");

                        int idx = 1;
                        for (ScoreItemDto s : safeScores) {
                            String subStr = formatTimestamp(s.getSubmittedAt());
                            String scoreVal = s.getScore() != null ? String.format(Locale.US, "%.2f", s.getScore()) : "-";
                            String stVN = mapScoreStatusLabel(s.getStatus());

                            pw.printf("%d,\"%s\",\"%s\",%s,%s,\"%s\",\"%s\"%n",
                                    idx++,
                                    safeText(s.getStudentCode()),
                                    safeText(s.getFullName()),
                                    scoreVal,
                                    s.getCorrectCount() != null ? s.getCorrectCount() : 0,
                                    subStr,
                                    stVN
                            );
                        }
                        pw.flush();

                        setExportState(false, false, 100);
                        firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                                "Xuất Excel thành công",
                                String.format("Xuất thành công %d bản ghi bảng điểm ra file:\n%s",
                                        safeScores.size(), targetPath.toAbsolutePath())
                        ));
                    } catch (Exception ex) {
                        setExportState(false, false, 0);
                        firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                                "Lỗi",
                                "Lỗi ghi file CSV: " + ex.getMessage()
                        ));
                    }
                })
                .exceptionally(ex -> {
                    setExportState(false, false, 0);
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi xuất bảng điểm: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    // =========================================================================
    // Tab 5: Retake Approvals
    // =========================================================================

    public void selectRetakeRow(int rowIndex) {
        this.selectedRetakeRowIndex = rowIndex;
        recomputeRetakeActionStates();
    }

    public void loadRetakeRequests(RetakeFilter filter) {
        this.retakeFilter = filter != null ? filter : RetakeFilter.ALL;
        loadRetakeRequests();
    }

    public void loadRetakeRequests() {
        if (!examService.isConnected()) {
            return;
        }
        setRetakeLoading(true);

        examService.listRetakeRequests(null, retakeFilter.getApiValue())
                .thenAccept(list -> {
                    setRetakeLoading(false);
                    applyRetakeRequests(list);
                })
                .exceptionally(ex -> {
                    setRetakeLoading(false);
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Thông báo",
                            "Lỗi tải danh sách xin thi lại: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestApproveRetake() {
        if (!examService.isConnected()) {
            return;
        }
        RetakeRequestDto req = getSelectedRetakeRequest();
        if (req == null) {
            return;
        }
        String message = String.format(
                "Bạn có chắc chắn muốn PHÊ DUYỆT cho thí sinh được thi lại?\n\n"
                        + "• Thí sinh: %s (%s)\n"
                        + "• Ca thi: %s\n"
                        + "• Môn thi: %s\n"
                        + "• Lý do: %s\n\n"
                        + "Hệ thống sẽ xóa bài làm cũ và mở lại ca thi để thí sinh có thể vào thi lại ngay!",
                safeText(req.getStudentName()),
                safeText(req.getStudentCode()),
                safeText(req.getExamTitle()),
                safeText(req.getSubject()),
                safeText(req.getReason()));
        firePropertyChange(PROP_RETAKE_DECISION_CONFIRM, null,
                new RetakeDecisionConfirmation(req.getId(), true, "Xác nhận phê duyệt thi lại", message));
    }

    public void requestRejectRetake() {
        if (!examService.isConnected()) {
            return;
        }
        RetakeRequestDto req = getSelectedRetakeRequest();
        if (req == null) {
            return;
        }
        String message = String.format(
                "Bạn có chắc chắn muốn TỪ CHỐI yêu cầu xin thi lại của thí sinh:\n"
                        + "• Thí sinh: %s (%s)\n"
                        + "• Ca thi: %s\n"
                        + "• Lý do xin thi lại: %s",
                safeText(req.getStudentName()),
                safeText(req.getStudentCode()),
                safeText(req.getExamTitle()),
                safeText(req.getReason()));
        firePropertyChange(PROP_RETAKE_DECISION_CONFIRM, null,
                new RetakeDecisionConfirmation(req.getId(), false, "Xác nhận từ chối", message));
    }

    public void confirmRetakeDecision(String requestId, boolean approve) {
        if (!examService.isConnected() || requestId == null) {
            return;
        }
        RetakeRequestDto targetReq = findRetakeById(requestId);
        String studentName = targetReq != null ? safeText(targetReq.getStudentName()) : "";
        String studentCode = targetReq != null ? safeText(targetReq.getStudentCode()) : "";

        decidingRetake = true;
        recomputeRetakeActionStates();

        String action = approve ? "APPROVE" : "REJECT";
        examService.decideRetakeRequest(requestId, action)
                .thenAccept(v -> {
                    decidingRetake = false;
                    recomputeRetakeActionStates();
                    if (approve) {
                        firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                                "Phê duyệt thành công",
                                String.format("Đã phê duyệt cho sinh viên %s (%s) thi lại ca thi thành công!\nBài làm cũ đã được xóa và ca thi đã sẵn sàng.",
                                        studentName, studentCode)
                        ));
                    } else {
                        firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                                "Từ chối thành công",
                                "Đã từ chối yêu cầu xin thi lại thành công."
                        ));
                    }
                    loadRetakeRequests();
                })
                .exceptionally(ex -> {
                    decidingRetake = false;
                    recomputeRetakeActionStates();
                    String errMsg = unwrapErrorMessage(ex);
                    DialogMessage msg = approve
                            ? new DialogMessage("Lỗi phê duyệt", "Lỗi phê duyệt thi lại: " + errMsg)
                            : new DialogMessage("Lỗi", "Lỗi từ chối yêu cầu: " + errMsg);
                    firePropertyChange(PROP_ERROR_MESSAGE, null, msg);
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

    // =========================================================================
    // Internal helpers
    // =========================================================================

    private void applyConnectionState(boolean newConnected, String newTitle) {
        boolean oldConnected = this.connected;
        boolean oldExportEnabled = isExportButtonEnabled();
        boolean oldRefreshRetake = isRetakeRefreshEnabled();
        String oldTitle = this.windowTitle;

        this.connected = newConnected;
        this.windowTitle = newTitle;

        if (!Objects.equals(oldTitle, newTitle)) {
            firePropertyChange(PROP_WINDOW_TITLE, oldTitle, newTitle);
        }
        if (oldConnected != newConnected) {
            firePropertyChange(PROP_CONNECTED, oldConnected, newConnected);
        }
        if (oldExportEnabled != isExportButtonEnabled()) {
            firePropertyChange(PROP_EXPORT_BUTTON_ENABLED, oldExportEnabled, isExportButtonEnabled());
        }
        if (oldRefreshRetake != isRetakeRefreshEnabled()) {
            firePropertyChange(PROP_RETAKE_REFRESH_ENABLED, oldRefreshRetake, isRetakeRefreshEnabled());
        }
        recomputeRetakeActionStates();
    }

    private void applyLoadedQuestions(List<QuestionDto> loaded) {
        List<QuestionDto> raw = loaded != null ? new ArrayList<>(loaded) : Collections.emptyList();
        this.currentQuestions = raw;
        this.selectedQuestionRowIndex = -1;

        List<QuestionRow> rows = new ArrayList<>(raw.size());
        Set<String> foundSubjects = new HashSet<>();
        for (QuestionDto q : raw) {
            if (q.getSubject() != null && !q.getSubject().isBlank()) {
                foundSubjects.add(q.getSubject());
            }
            rows.add(new QuestionRow(
                    safeText(q.getId()),
                    q.getSubject() != null ? q.getSubject() : "-",
                    q.getChapter() != null ? String.valueOf(q.getChapter()) : "-",
                    mapDifficultyLabel(q.getDifficulty()),
                    safeText(q.getContent()),
                    q.getVersion() != null ? q.getVersion() : 1
            ));
        }

        List<QuestionRow> oldRows = this.questionRows;
        this.questionRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_QUESTION_ROWS, oldRows, this.questionRows);

        if (subjectRepository.mergeFromQuestionSubjects(foundSubjects)) {
            loadSubjects();
        }
    }

    private void applyExamPickQuestions(List<QuestionDto> loaded) {
        this.examPickQuestions = loaded != null ? new ArrayList<>(loaded) : new ArrayList<>();
        this.examPickSelections.clear();
        for (int i = 0; i < this.examPickQuestions.size(); i++) {
            this.examPickSelections.add(Boolean.TRUE);
        }
        publishExamPickState(true);
    }

    private void publishExamPickState(boolean fireRows) {
        int selectedCount = 0;
        if (fireRows) {
            List<ExamPickQuestionRow> rows = new ArrayList<>(examPickQuestions.size());
            for (int i = 0; i < examPickQuestions.size(); i++) {
                QuestionDto q = examPickQuestions.get(i);
                boolean chosen = i < examPickSelections.size() && Boolean.TRUE.equals(examPickSelections.get(i));
                if (chosen) {
                    selectedCount++;
                }
                rows.add(new ExamPickQuestionRow(
                        chosen,
                        safeText(q.getId()),
                        q.getChapter() != null ? String.valueOf(q.getChapter()) : "-",
                        mapDifficultyLabel(q.getDifficulty()),
                        safeText(q.getContent())
                ));
            }
            List<ExamPickQuestionRow> oldRows = this.examPickRows;
            this.examPickRows = Collections.unmodifiableList(rows);
            firePropertyChange(PROP_EXAM_PICK_ROWS, oldRows, this.examPickRows);
        } else {
            for (Boolean chosen : examPickSelections) {
                if (Boolean.TRUE.equals(chosen)) {
                    selectedCount++;
                }
            }
        }

        String oldCountText = this.selectedQuestionCountText;
        this.selectedQuestionCountText = String.format(
                "Danh sách câu hỏi của môn đã chọn (Đã chọn: %d câu hỏi):", selectedCount);
        firePropertyChange(PROP_SELECTED_QUESTION_COUNT_TEXT, oldCountText, this.selectedQuestionCountText);
    }

    private void applyScores(List<ScoreItemDto> scores) {
        List<ScoreRow> rows = new ArrayList<>();
        if (scores != null) {
            for (ScoreItemDto s : scores) {
                String submitStr = formatTimestamp(s.getSubmittedAt());
                String scoreStr = s.getScore() != null ? String.format("%.2f", s.getScore()) : "-";
                String correctStr = s.getCorrectCount() != null ? s.getCorrectCount() + " câu" : "-";
                rows.add(new ScoreRow(
                        safeText(s.getStudentCode()),
                        safeText(s.getFullName()),
                        "-",
                        scoreStr,
                        correctStr,
                        submitStr,
                        mapScoreStatusLabel(s.getStatus())
                ));
            }
        }
        List<ScoreRow> oldRows = this.scoreRows;
        this.scoreRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_SCORE_ROWS, oldRows, this.scoreRows);
    }

    private void applyRetakeRequests(List<RetakeRequestDto> list) {
        List<RetakeRequestDto> raw = list != null ? new ArrayList<>(list) : Collections.emptyList();
        this.currentRetakeRequests = raw;
        this.selectedRetakeRowIndex = -1;

        List<RetakeRow> rows = new ArrayList<>(raw.size());
        for (RetakeRequestDto req : raw) {
            String fullId = safeText(req.getId());
            String shortId = fullId.length() > 8 ? fullId.substring(0, 8) + "..." : fullId;
            String stDisplay = "Chờ duyệt";
            if ("APPROVED".equalsIgnoreCase(req.getStatus())) {
                stDisplay = "Đã duyệt";
            } else if ("REJECTED".equalsIgnoreCase(req.getStatus())) {
                stDisplay = "Từ chối";
            }
            rows.add(new RetakeRow(
                    shortId,
                    safeText(req.getStudentCode()),
                    safeText(req.getStudentName()),
                    safeText(req.getExamId()),
                    req.getExamTitle() != null ? req.getExamTitle() : safeText(req.getExamId()),
                    req.getSubject() != null ? req.getSubject() : "-",
                    safeText(req.getReason()),
                    formatTimestamp(req.getCreatedAt()),
                    stDisplay
            ));
        }

        List<RetakeRow> oldRows = this.retakeRows;
        this.retakeRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_RETAKE_ROWS, oldRows, this.retakeRows);
        recomputeRetakeActionStates();
    }

    private void setRetakeLoading(boolean loading) {
        boolean oldRefresh = isRetakeRefreshEnabled();
        this.loadingRetake = loading;
        boolean newRefresh = isRetakeRefreshEnabled();
        if (oldRefresh != newRefresh) {
            firePropertyChange(PROP_RETAKE_REFRESH_ENABLED, oldRefresh, newRefresh);
        }
    }

    private void recomputeRetakeActionStates() {
        RetakeRequestDto selected = getSelectedRetakeRequest();
        boolean isPending = connected && !decidingRetake && selected != null
                && "PENDING".equalsIgnoreCase(selected.getStatus());

        boolean oldApprove = this.approveRetakeEnabled;
        boolean oldReject = this.rejectRetakeEnabled;
        this.approveRetakeEnabled = isPending;
        this.rejectRetakeEnabled = isPending;

        if (oldApprove != isPending) {
            firePropertyChange(PROP_APPROVE_RETAKE_ENABLED, oldApprove, isPending);
        }
        if (oldReject != isPending) {
            firePropertyChange(PROP_REJECT_RETAKE_ENABLED, oldReject, isPending);
        }
    }

    private void setMonitorExamId(String examId) {
        String oldId = this.monitorExamId;
        this.monitorExamId = examId;
        firePropertyChange(PROP_MONITOR_EXAM_ID, oldId, examId);
    }

    private void setScoreExamId(String examId) {
        String oldId = this.scoreExamId;
        this.scoreExamId = examId;
        firePropertyChange(PROP_SCORE_EXAM_ID, oldId, examId);
    }

    private void updateReadinessStatus(ReadinessState newState) {
        ReadinessState oldState = this.readinessStatus;
        this.readinessStatus = newState;
        firePropertyChange(PROP_READINESS_STATUS, oldState, newState);
    }

    private void setExportState(boolean exporting, boolean progressVisible, int progressValue) {
        boolean oldVisible = this.exportProgressVisible;
        boolean oldBtnEnabled = isExportButtonEnabled();

        this.exportingCsv = exporting;
        this.exportProgressVisible = progressVisible;
        setExportProgress(progressValue);

        if (oldVisible != progressVisible) {
            firePropertyChange(PROP_EXPORT_PROGRESS_VISIBLE, oldVisible, progressVisible);
        }
        if (oldBtnEnabled != isExportButtonEnabled()) {
            firePropertyChange(PROP_EXPORT_BUTTON_ENABLED, oldBtnEnabled, isExportButtonEnabled());
        }
    }

    private void setExportProgress(int value) {
        int clamped = Math.max(0, Math.min(100, value));
        int oldVal = this.exportProgressValue;
        this.exportProgressValue = clamped;
        if (oldVal != clamped) {
            firePropertyChange(PROP_EXPORT_PROGRESS_VALUE, oldVal, clamped);
        }
    }

    private QuestionDto getSelectedQuestion() {
        if (selectedQuestionRowIndex < 0 || selectedQuestionRowIndex >= currentQuestions.size()) {
            return null;
        }
        return currentQuestions.get(selectedQuestionRowIndex);
    }

    private QuestionDto findQuestionById(String questionId) {
        if (questionId == null) {
            return getSelectedQuestion();
        }
        for (QuestionDto q : currentQuestions) {
            if (questionId.equals(q.getId())) {
                return q;
            }
        }
        return getSelectedQuestion();
    }

    private RetakeRequestDto getSelectedRetakeRequest() {
        if (selectedRetakeRowIndex < 0 || selectedRetakeRowIndex >= currentRetakeRequests.size()) {
            return null;
        }
        return currentRetakeRequests.get(selectedRetakeRowIndex);
    }

    private RetakeRequestDto findRetakeById(String requestId) {
        if (requestId == null) {
            return getSelectedRetakeRequest();
        }
        for (RetakeRequestDto req : currentRetakeRequests) {
            if (requestId.equals(req.getId())) {
                return req;
            }
        }
        return getSelectedRetakeRequest();
    }

    private String mapDifficultyLabel(String difficulty) {
        if ("EASY".equalsIgnoreCase(difficulty)) {
            return "Dễ";
        }
        if ("HARD".equalsIgnoreCase(difficulty)) {
            return "Khó";
        }
        return "Trung bình";
    }

    private String mapScoreStatusLabel(String status) {
        if ("IN_PROGRESS".equalsIgnoreCase(status)) {
            return "Đang làm bài";
        }
        if ("NOT_STARTED".equalsIgnoreCase(status)) {
            return "Chưa thi";
        }
        return "Đã nộp bài";
    }

    private String formatTimestamp(Long epochMillis) {
        if (epochMillis == null || epochMillis <= 0) {
            return "-";
        }
        return DATE_FORMATTER.format(Instant.ofEpochMilli(epochMillis));
    }

    private String safeTrim(String value) {
        return value != null ? value.trim() : "";
    }

    private String safeText(String value) {
        return value != null ? value : "";
    }

    private String unwrapErrorMessage(Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        return cause != null && cause.getMessage() != null ? cause.getMessage() : "Lỗi không xác định";
    }
}
