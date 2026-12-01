package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.client.service.ExamClientListener;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.dto.AnswerItemDto;
import vn.edu.hau.exam.common.dto.AuthToken;
import vn.edu.hau.exam.common.dto.BatchUserResultDto;
import vn.edu.hau.exam.common.dto.CreateExamRequest;
import vn.edu.hau.exam.common.dto.ExamDto;
import vn.edu.hau.exam.common.dto.ExamListResponse;
import vn.edu.hau.exam.common.dto.ExamMonitorDto;
import vn.edu.hau.exam.common.dto.ExamReadinessDto;
import vn.edu.hau.exam.common.dto.ExamStatsDto;
import vn.edu.hau.exam.common.dto.HistoryListResponse;
import vn.edu.hau.exam.common.dto.LogQueryResponse;
import vn.edu.hau.exam.common.dto.PageResponse;
import vn.edu.hau.exam.common.dto.QuestionDto;
import vn.edu.hau.exam.common.dto.QuestionListResponse;
import vn.edu.hau.exam.common.dto.RetakeRequestDto;
import vn.edu.hau.exam.common.dto.SaveAnswersResponse;
import vn.edu.hau.exam.common.dto.ScoreItemDto;
import vn.edu.hau.exam.common.dto.ScoreListResponse;
import vn.edu.hau.exam.common.dto.StartExamResponse;
import vn.edu.hau.exam.common.dto.SubmitResultDto;
import vn.edu.hau.exam.common.dto.UserDto;
import vn.edu.hau.exam.common.dto.UserListResponse;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * In-memory fake implementation of {@link ExamService} for unit testing ViewModels without TCP/sockets.
 */
public class FakeExamService implements ExamService {

    public boolean connected = true;
    public String connectedHost;
    public int connectedPort;
    public CompletableFuture<Void> connectFuture;
    public CompletableFuture<String> loginFuture;

    public String sessionToken;
    public AuthToken currentToken;
    public String currentUsername;
    public String currentRole;
    public String currentFullName;
    public long serverTime = 1_700_000_000_000L;

    public final List<ExamClientListener> listeners = new CopyOnWriteArrayList<>();
    public final Map<String, AnswerItemDto> answersMap = new ConcurrentHashMap<>();
    public int disconnectCalls = 0;

    public CompletableFuture<ExamListResponse> listExamsFuture;
    public String lastListExamsKeyword;
    public String lastListExamsStatus;
    public int listExamsCalls = 0;

    public CompletableFuture<StartExamResponse> startExamFuture;
    public String lastStartedExamId;

    public CompletableFuture<RetakeRequestDto> requestRetakeFuture;
    public String lastRetakeExamId;
    public String lastRetakeReason;

    public CompletableFuture<SubmitResultDto> submitFuture;
    public String lastSubmittedAttemptId;
    public int submitCalls = 0;
    public String lastPrevQuestionId;
    public String lastCurrentQuestionId;
    public int questionChangedCalls = 0;

    public CompletableFuture<Map<String, Object>> adminStatusFuture;
    public int adminStatusCalls = 0;
    public CompletableFuture<Map<String, Object>> setAdminAlgoFuture;
    public String lastAppliedAlgorithm;
    public CompletableFuture<UserListResponse> listUsersFuture;
    public String lastListUsersKeyword;
    public String lastListUsersRole;
    public int listUsersCalls = 0;
    public CompletableFuture<UserDto> createUserFuture;
    public UserDto lastCreatedUser;
    public CompletableFuture<UserDto> updateUserFuture;
    public UserDto lastUpdatedUser;
    public CompletableFuture<Void> resetPasswordFuture;
    public String lastResetUserId;
    public String lastResetPassword;
    public CompletableFuture<Void> setUserLockedFuture;
    public String lastLockedUserId;
    public Boolean lastLockedState;
    public CompletableFuture<BatchUserResultDto> importUsersBatchFuture;
    public List<UserDto> lastImportedUsers;
    public CompletableFuture<LogQueryResponse> queryLogsFuture;
    public String lastQueryLogType;
    public String lastQueryLogKeyword;
    public int queryLogsCalls = 0;

    public CompletableFuture<QuestionListResponse> listQuestionsFuture;
    public String lastListQuestionsKeyword;
    public String lastListQuestionsSubject;
    public String lastListQuestionsDifficulty;
    public int listQuestionsCalls = 0;
    public CompletableFuture<QuestionDto> createQuestionFuture;
    public QuestionDto lastCreatedQuestion;
    public CompletableFuture<QuestionDto> updateQuestionFuture;
    public QuestionDto lastUpdatedQuestion;
    public CompletableFuture<Void> deleteQuestionFuture;
    public String lastDeletedQuestionId;
    public CompletableFuture<ExamDto> createExamFuture;
    public CreateExamRequest lastCreatedExamRequest;
    public CompletableFuture<ExamReadinessDto> examReadinessFuture;
    public CompletableFuture<ExamMonitorDto> examMonitorFuture;
    public CompletableFuture<ScoreListResponse> scoresFuture;
    public CompletableFuture<ExamStatsDto> statsFuture;
    public CompletableFuture<List<ScoreItemDto>> fetchAllScoresFuture;
    public CompletableFuture<List<RetakeRequestDto>> retakeRequestsFuture;
    public String lastRetakeFilter;
    public int listRetakeRequestsCalls = 0;
    public CompletableFuture<Void> decideRetakeFuture;
    public String lastDecideRetakeId;
    public String lastDecideRetakeAction;

    public void simulateDisconnected(String reason) {
        this.connected = false;
        for (ExamClientListener listener : listeners) {
            listener.onDisconnected(reason);
        }
    }

    public void simulateReconnecting(int attemptCount, int delaySeconds) {
        this.connected = false;
        for (ExamClientListener listener : listeners) {
            listener.onReconnecting(attemptCount, delaySeconds);
        }
    }

    public void simulateConnected(String host, int port) {
        this.connected = true;
        for (ExamClientListener listener : listeners) {
            listener.onConnected(host, port);
        }
    }

    public void simulateClockTick(long remainingSeconds) {
        for (ExamClientListener listener : listeners) {
            listener.onClockTick(remainingSeconds);
        }
    }

    public void simulateTimeWarning(String message, long remainingSeconds) {
        for (ExamClientListener listener : listeners) {
            listener.onTimeWarning(message, remainingSeconds);
        }
    }

    public void simulateTimeUp() {
        for (ExamClientListener listener : listeners) {
            listener.onTimeUp();
        }
    }

    public void simulateSaveStatusChanged(String statusText, boolean isError) {
        for (ExamClientListener listener : listeners) {
            listener.onSaveStatusChanged(statusText, isError);
        }
    }

    @Override
    public CompletableFuture<Void> connect(String targetHost, int targetPort) {
        this.connectedHost = targetHost;
        this.connectedPort = targetPort;
        if (connectFuture != null) {
            return connectFuture;
        }
        this.connected = true;
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void disconnect() {
        disconnectCalls++;
        connected = false;
    }

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public long getClockOffset() {
        return 0;
    }

    @Override
    public long getServerTime() {
        return serverTime;
    }

    @Override
    public void addListener(ExamClientListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeListener(ExamClientListener listener) {
        listeners.remove(listener);
    }

    @Override
    public CompletableFuture<String> login(String username, String password) {
        this.currentUsername = username;
        if (loginFuture != null) {
            return loginFuture;
        }
        return CompletableFuture.completedFuture(sessionToken);
    }

    @Override
    public CompletableFuture<Void> resumeSession(String tokenStr) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void logout() {
        disconnect();
        sessionToken = null;
        currentToken = null;
        currentUsername = null;
        currentRole = null;
        currentFullName = null;
    }

    @Override
    public String getSessionToken() {
        return sessionToken;
    }

    @Override
    public AuthToken getCurrentToken() {
        return currentToken;
    }

    @Override
    public String getCurrentUsername() {
        return currentUsername;
    }

    @Override
    public String getCurrentRole() {
        return currentRole;
    }

    @Override
    public String getCurrentFullName() {
        return currentFullName;
    }

    @Override
    public CompletableFuture<ExamListResponse> listExams(String keyword, String status, int page, int pageSize, boolean forceRefresh) {
        this.listExamsCalls++;
        this.lastListExamsKeyword = keyword;
        this.lastListExamsStatus = status;
        if (listExamsFuture != null) {
            return listExamsFuture;
        }
        return CompletableFuture.completedFuture(new ExamListResponse());
    }

    @Override
    public CompletableFuture<StartExamResponse> startExam(String examId) {
        this.lastStartedExamId = examId;
        if (startExamFuture != null) {
            return startExamFuture;
        }
        return CompletableFuture.completedFuture(new StartExamResponse());
    }

    @Override
    public void setAnswer(String questionId, String optionId, boolean isMarked) {
        answersMap.put(questionId, new AnswerItemDto(questionId, optionId, isMarked));
    }

    @Override
    public void onQuestionChanged(String previousQuestionId, String currentQuestionId) {
        this.questionChangedCalls++;
        this.lastPrevQuestionId = previousQuestionId;
        this.lastCurrentQuestionId = currentQuestionId;
    }

    @Override
    public CompletableFuture<SaveAnswersResponse> saveAnswers(boolean force) {
        return CompletableFuture.completedFuture(new SaveAnswersResponse(0, serverTime, 0));
    }

    @Override
    public CompletableFuture<SubmitResultDto> submit(String attemptId) {
        this.submitCalls++;
        this.lastSubmittedAttemptId = attemptId;
        if (submitFuture != null) {
            return submitFuture;
        }
        return CompletableFuture.completedFuture(new SubmitResultDto());
    }

    @Override
    public CompletableFuture<SubmitResultDto> getResult(String attemptId) {
        return CompletableFuture.completedFuture(new SubmitResultDto());
    }

    @Override
    public CompletableFuture<HistoryListResponse> listHistory(int page, int pageSize) {
        return CompletableFuture.completedFuture(new HistoryListResponse());
    }

    @Override
    public Map<String, AnswerItemDto> getAnswersMap() {
        return answersMap;
    }

    @Override
    public Set<String> getDirtyQuestionIds() {
        return Collections.emptySet();
    }

    @Override
    public CompletableFuture<QuestionListResponse> listQuestions(String keyword, String subject, Integer difficulty, int page, int pageSize) {
        return CompletableFuture.completedFuture(new QuestionListResponse());
    }

    @Override
    public CompletableFuture<QuestionListResponse> listQuestions(String keyword, String subject, Integer chapter, String difficulty, int page, int pageSize) {
        this.listQuestionsCalls++;
        this.lastListQuestionsKeyword = keyword;
        this.lastListQuestionsSubject = subject;
        this.lastListQuestionsDifficulty = difficulty;
        if (listQuestionsFuture != null) {
            return listQuestionsFuture;
        }
        return CompletableFuture.completedFuture(new QuestionListResponse());
    }

    @Override
    public CompletableFuture<QuestionDto> createQuestion(QuestionDto question) {
        this.lastCreatedQuestion = question;
        if (createQuestionFuture != null) {
            return createQuestionFuture;
        }
        return CompletableFuture.completedFuture(question);
    }

    @Override
    public CompletableFuture<QuestionDto> updateQuestion(QuestionDto question) {
        this.lastUpdatedQuestion = question;
        if (updateQuestionFuture != null) {
            return updateQuestionFuture;
        }
        return CompletableFuture.completedFuture(question);
    }

    @Override
    public CompletableFuture<Void> deleteQuestion(String questionId) {
        this.lastDeletedQuestionId = questionId;
        if (deleteQuestionFuture != null) {
            return deleteQuestionFuture;
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<ExamDto> createExam(ExamDto exam) {
        return CompletableFuture.completedFuture(exam);
    }

    @Override
    public CompletableFuture<ExamDto> createExam(CreateExamRequest examRequest) {
        this.lastCreatedExamRequest = examRequest;
        if (createExamFuture != null) {
            return createExamFuture;
        }
        return CompletableFuture.completedFuture(new ExamDto());
    }

    @Override
    public CompletableFuture<ExamReadinessDto> getExamReadiness(String examId) {
        if (examReadinessFuture != null) {
            return examReadinessFuture;
        }
        return CompletableFuture.completedFuture(new ExamReadinessDto());
    }

    @Override
    public CompletableFuture<ExamMonitorDto> getExamMonitor(String examId) {
        if (examMonitorFuture != null) {
            return examMonitorFuture;
        }
        return CompletableFuture.completedFuture(new ExamMonitorDto());
    }

    @Override
    public CompletableFuture<ScoreListResponse> getScores(String examId, String keyword, int page, int pageSize, String sort) {
        if (scoresFuture != null) {
            return scoresFuture;
        }
        return CompletableFuture.completedFuture(new ScoreListResponse());
    }

    @Override
    public CompletableFuture<ExamStatsDto> getStats(String examId) {
        if (statsFuture != null) {
            return statsFuture;
        }
        return CompletableFuture.completedFuture(new ExamStatsDto());
    }

    @Override
    public CompletableFuture<RetakeRequestDto> requestRetake(String examId, String reason) {
        this.lastRetakeExamId = examId;
        this.lastRetakeReason = reason;
        if (requestRetakeFuture != null) {
            return requestRetakeFuture;
        }
        return CompletableFuture.completedFuture(new RetakeRequestDto());
    }

    @Override
    public CompletableFuture<List<RetakeRequestDto>> listRetakeRequests(String examId, String statusFilter) {
        this.listRetakeRequestsCalls++;
        this.lastRetakeFilter = statusFilter;
        if (retakeRequestsFuture != null) {
            return retakeRequestsFuture;
        }
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public CompletableFuture<Void> decideRetakeRequest(String requestId, String action) {
        this.lastDecideRetakeId = requestId;
        this.lastDecideRetakeAction = action;
        if (decideRetakeFuture != null) {
            return decideRetakeFuture;
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<UserDto> createUser(UserDto user) {
        this.lastCreatedUser = user;
        if (createUserFuture != null) {
            return createUserFuture;
        }
        return CompletableFuture.completedFuture(user);
    }

    @Override
    public CompletableFuture<UserDto> updateUser(UserDto user) {
        this.lastUpdatedUser = user;
        if (updateUserFuture != null) {
            return updateUserFuture;
        }
        return CompletableFuture.completedFuture(user);
    }

    @Override
    public CompletableFuture<Void> resetUserPassword(String userId, String newPassword) {
        this.lastResetUserId = userId;
        this.lastResetPassword = newPassword;
        if (resetPasswordFuture != null) {
            return resetPasswordFuture;
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> setUserLocked(String userId, boolean locked) {
        this.lastLockedUserId = userId;
        this.lastLockedState = locked;
        if (setUserLockedFuture != null) {
            return setUserLockedFuture;
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<BatchUserResultDto> importUsersBatch(List<UserDto> users) {
        this.lastImportedUsers = users;
        if (importUsersBatchFuture != null) {
            return importUsersBatchFuture;
        }
        return CompletableFuture.completedFuture(new BatchUserResultDto());
    }

    @Override
    public CompletableFuture<UserListResponse> listUsers(String keyword, String role, int page, int pageSize) {
        this.listUsersCalls++;
        this.lastListUsersKeyword = keyword;
        this.lastListUsersRole = role;
        if (listUsersFuture != null) {
            return listUsersFuture;
        }
        return CompletableFuture.completedFuture(new UserListResponse());
    }

    @Override
    public CompletableFuture<Map<String, Object>> getAdminStatus() {
        this.adminStatusCalls++;
        if (adminStatusFuture != null) {
            return adminStatusFuture;
        }
        return CompletableFuture.completedFuture(Collections.emptyMap());
    }

    @Override
    public CompletableFuture<Map<String, Object>> setAdminAlgorithm(String algorithm, Map<String, Integer> weights) {
        this.lastAppliedAlgorithm = algorithm;
        if (setAdminAlgoFuture != null) {
            return setAdminAlgoFuture;
        }
        return CompletableFuture.completedFuture(Collections.emptyMap());
    }

    @Override
    public CompletableFuture<LogQueryResponse> queryLogs(String logType, String keyword, Long startTime, Long endTime, int page, int pageSize) {
        this.queryLogsCalls++;
        this.lastQueryLogType = logType;
        this.lastQueryLogKeyword = keyword;
        if (queryLogsFuture != null) {
            return queryLogsFuture;
        }
        return CompletableFuture.completedFuture(new LogQueryResponse());
    }

    @Override
    public <T> CompletableFuture<List<T>> fetchAll(
            BiFunction<Integer, Integer, CompletableFuture<PageResponse<T>>> pageFetcher,
            Consumer<Double> progressCallback) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public CompletableFuture<List<ScoreItemDto>> fetchAllScores(String examId, Consumer<Double> progressCallback) {
        if (progressCallback != null) {
            progressCallback.accept(0.5);
            progressCallback.accept(1.0);
        }
        if (fetchAllScoresFuture != null) {
            return fetchAllScoresFuture;
        }
        return CompletableFuture.completedFuture(Collections.emptyList());
    }
}
