package vn.edu.hau.exam.client.service;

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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Client-side service contract decoupling UI/ViewModels from TCP socket implementation.
 */
public interface ExamService {

    // Lifecycle & Connection
    CompletableFuture<Void> connect(String targetHost, int targetPort);

    void disconnect();

    boolean isConnected();

    long getClockOffset();

    long getServerTime();

    void addListener(ExamClientListener listener);

    void removeListener(ExamClientListener listener);

    // Authentication & Session
    CompletableFuture<String> login(String username, String password);

    CompletableFuture<Void> resumeSession(String tokenStr);

    void logout();

    String getSessionToken();

    AuthToken getCurrentToken();

    String getCurrentUsername();

    String getCurrentRole();

    String getCurrentFullName();

    // Student Exam Operations
    CompletableFuture<ExamListResponse> listExams(String keyword, String status, int page, int pageSize, boolean forceRefresh);

    CompletableFuture<StartExamResponse> startExam(String examId);

    void setAnswer(String questionId, String optionId, boolean isMarked);

    void onQuestionChanged(String previousQuestionId, String currentQuestionId);

    CompletableFuture<SaveAnswersResponse> saveAnswers(boolean force);

    CompletableFuture<SubmitResultDto> submit(String attemptId);

    CompletableFuture<SubmitResultDto> getResult(String attemptId);

    CompletableFuture<HistoryListResponse> listHistory(int page, int pageSize);

    Map<String, AnswerItemDto> getAnswersMap();

    Set<String> getDirtyQuestionIds();

    // Lecturer & Admin Operations
    CompletableFuture<QuestionListResponse> listQuestions(String keyword, String subject, Integer difficulty, int page, int pageSize);

    CompletableFuture<QuestionListResponse> listQuestions(String keyword, String subject, Integer chapter, String difficulty, int page, int pageSize);

    CompletableFuture<QuestionDto> createQuestion(QuestionDto question);

    CompletableFuture<QuestionDto> updateQuestion(QuestionDto question);

    CompletableFuture<Void> deleteQuestion(String questionId);

    CompletableFuture<ExamDto> createExam(ExamDto exam);

    CompletableFuture<ExamDto> createExam(CreateExamRequest examRequest);

    CompletableFuture<ExamReadinessDto> getExamReadiness(String examId);

    CompletableFuture<ExamMonitorDto> getExamMonitor(String examId);

    CompletableFuture<ScoreListResponse> getScores(String examId, String keyword, int page, int pageSize, String sort);

    CompletableFuture<ExamStatsDto> getStats(String examId);

    // Retake Requests
    CompletableFuture<RetakeRequestDto> requestRetake(String examId, String reason);

    CompletableFuture<List<RetakeRequestDto>> listRetakeRequests(String examId, String statusFilter);

    CompletableFuture<Void> decideRetakeRequest(String requestId, String action);

    // User Management
    CompletableFuture<UserDto> createUser(UserDto user);

    CompletableFuture<UserDto> updateUser(UserDto user);

    CompletableFuture<Void> resetUserPassword(String userId, String newPassword);

    CompletableFuture<Void> setUserLocked(String userId, boolean locked);

    CompletableFuture<BatchUserResultDto> importUsersBatch(List<UserDto> users);

    CompletableFuture<UserListResponse> listUsers(String keyword, String role, int page, int pageSize);

    // Admin Cluster & Logs
    CompletableFuture<Map<String, Object>> getAdminStatus();

    CompletableFuture<Map<String, Object>> setAdminAlgorithm(String algorithm, Map<String, Integer> weights);

    CompletableFuture<LogQueryResponse> queryLogs(String logType, String keyword, Long startTime, Long endTime, int page, int pageSize);

    // Pagination Helpers
    <T> CompletableFuture<List<T>> fetchAll(
            BiFunction<Integer, Integer, CompletableFuture<PageResponse<T>>> pageFetcher,
            Consumer<Double> progressCallback);

    CompletableFuture<List<ScoreItemDto>> fetchAllScores(String examId, Consumer<Double> progressCallback);
}
