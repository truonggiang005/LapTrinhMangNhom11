package vn.edu.hau.exam.ui.viewmodel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.hau.exam.client.service.ExamClientException;
import vn.edu.hau.exam.common.dto.ExamDto;
import vn.edu.hau.exam.common.dto.ExamMonitorDto;
import vn.edu.hau.exam.common.dto.ExamReadinessDto;
import vn.edu.hau.exam.common.dto.ExamStatsDto;
import vn.edu.hau.exam.common.dto.QuestionDto;
import vn.edu.hau.exam.common.dto.QuestionListResponse;
import vn.edu.hau.exam.common.dto.RetakeRequestDto;
import vn.edu.hau.exam.common.dto.ScoreItemDto;
import vn.edu.hau.exam.common.dto.ScoreListResponse;
import vn.edu.hau.exam.common.dto.UserDto;
import vn.edu.hau.exam.common.dto.UserListResponse;
import vn.edu.hau.exam.common.enums.UserRole;

import java.beans.PropertyChangeEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class LecturerMainViewModelTest {

    private FakeExamService fakeService;
    private FakeSubjectRepository fakeSubjectRepo;
    private LecturerMainViewModel viewModel;
    private List<PropertyChangeEvent> events;

    @BeforeEach
    void setUp() {
        fakeService = new FakeExamService();
        fakeService.connected = true;
        fakeService.currentUsername = "gv_01";
        fakeService.currentFullName = "TS. Lê Văn B";
        fakeSubjectRepo = new FakeSubjectRepository();

        viewModel = new LecturerMainViewModel(fakeService, fakeSubjectRepo);
        events = new ArrayList<>();
        viewModel.addPropertyChangeListener(events::add);
    }

    @Test
    void subjectCrudValidatesDuplicatesAndUpdatesCatalog() {
        viewModel.loadSubjects();
        assertEquals(2, viewModel.getSubjectRows().size());

        viewModel.addSubject("", "Tên môn", "Mô tả");
        LecturerMainViewModel.DialogMessage warn = findLastValue(
                LecturerMainViewModel.PROP_SUB_DIALOG_WARNING, LecturerMainViewModel.DialogMessage.class);
        assertNotNull(warn);
        assertEquals("Thiếu thông tin", warn.title());

        viewModel.addSubject("ltm", "Môn trùng mã", "");
        LecturerMainViewModel.DialogMessage dupErr = findLastValue(
                LecturerMainViewModel.PROP_SUB_DIALOG_ERROR, LecturerMainViewModel.DialogMessage.class);
        assertNotNull(dupErr);
        assertEquals("Trùng dữ liệu", dupErr.title());

        viewModel.addSubject("ai", "Trí tuệ nhân tạo", "Học máy");
        assertEquals(3, viewModel.getSubjectRows().size());
        assertEquals("AI", viewModel.getSubjectRows().get(2).code());

        viewModel.selectSubjectRow(2);
        viewModel.requestDeleteSubject();
        LecturerMainViewModel.DeleteSubjectConfirmation confirm = findLastValue(
                LecturerMainViewModel.PROP_DELETE_SUBJECT_CONFIRM, LecturerMainViewModel.DeleteSubjectConfirmation.class);
        assertNotNull(confirm);
        assertEquals("AI", confirm.code());

        viewModel.confirmDeleteSubject("AI");
        assertEquals(2, viewModel.getSubjectRows().size());
    }

    @Test
    void questionBankLoadMergeCreateUpdateDeleteWorkAsExpected() {
        QuestionDto q1 = new QuestionDto("Q-1", 1, "REST là gì?", List.of());
        q1.setSubject("Hệ điều hành");
        q1.setChapter(2);
        q1.setDifficulty("EASY");
        q1.setVersion(3);

        fakeService.listQuestionsFuture = CompletableFuture.completedFuture(
                new QuestionListResponse(List.of(q1), 1, 1, 200));

        viewModel.loadQuestions("TẤT CẢ", LecturerMainViewModel.DifficultyFilter.EASY, " REST ");

        assertNull(fakeService.lastListQuestionsSubject);
        assertEquals("EASY", fakeService.lastListQuestionsDifficulty);
        assertEquals("REST", fakeService.lastListQuestionsKeyword);
        assertEquals(1, viewModel.getQuestionRows().size());
        assertEquals("Dễ", viewModel.getQuestionRows().get(0).difficultyLabel());
        assertTrue(viewModel.getSubjectNames().contains("Hệ điều hành"));

        viewModel.createQuestion("Lập trình mạng", 1, LecturerMainViewModel.DifficultyOption.MEDIUM,
                "   ", "A", "B", "", "", 0);
        assertNull(fakeService.lastCreatedQuestion);

        viewModel.createQuestion("Lập trình mạng", 1, LecturerMainViewModel.DifficultyOption.HARD,
                "Câu mới?", "A1", "B1", "C1", "D1", 2);
        assertNotNull(fakeService.lastCreatedQuestion);
        assertEquals("HARD", fakeService.lastCreatedQuestion.getDifficulty());
        assertTrue(fakeService.lastCreatedQuestion.getOptions().get(2).getIsCorrect());

        viewModel.selectQuestionRow(0);
        viewModel.requestEditQuestion();
        LecturerMainViewModel.QuestionEditFormData editData = findLastValue(
                LecturerMainViewModel.PROP_OPEN_EDIT_QUESTION_DIALOG, LecturerMainViewModel.QuestionEditFormData.class);
        assertNotNull(editData);
        assertEquals("Q-1", editData.id());

        viewModel.updateQuestion("Q-1", "Lập trình mạng", 4, LecturerMainViewModel.DifficultyOption.MEDIUM, "Nội dung mới");
        assertNotNull(fakeService.lastUpdatedQuestion);
        assertEquals(3, fakeService.lastUpdatedQuestion.getVersion());
        assertEquals("Nội dung mới", fakeService.lastUpdatedQuestion.getContent());

        viewModel.selectQuestionRow(0);
        viewModel.requestDeleteQuestion();
        LecturerMainViewModel.DeleteQuestionConfirmation delConfirm = findLastValue(
                LecturerMainViewModel.PROP_DELETE_QUESTION_CONFIRM, LecturerMainViewModel.DeleteQuestionConfirmation.class);
        assertNotNull(delConfirm);
        assertEquals("Q-1", delConfirm.questionId());

        viewModel.confirmDeleteQuestion("Q-1");
        assertEquals("Q-1", fakeService.lastDeletedQuestionId);
    }

    @Test
    void examCreationRandomPickReadinessAndMonitorUpdateState() {
        QuestionDto q1 = new QuestionDto("Q-10", 1, "Câu 1", List.of());
        QuestionDto q2 = new QuestionDto("Q-11", 2, "Câu 2", List.of());
        fakeService.listQuestionsFuture = CompletableFuture.completedFuture(
                new QuestionListResponse(List.of(q1, q2), 2, 1, 200));

        viewModel.loadSubjectQuestionsForExamPick("Lập trình mạng");
        assertEquals(2, viewModel.getExamPickRows().size());
        assertTrue(viewModel.getSelectedQuestionCountText().contains("2 câu hỏi"));

        viewModel.setAllExamQuestionsSelected(false);
        assertTrue(viewModel.getSelectedQuestionCountText().contains("0 câu hỏi"));

        viewModel.createExam("Thi giữa kỳ", "Lập trình mạng", 45);
        assertNull(fakeService.lastCreatedExamRequest);
        LecturerMainViewModel.DialogMessage noQ = findLastValue(
                LecturerMainViewModel.PROP_WARNING_MESSAGE, LecturerMainViewModel.DialogMessage.class);
        assertNotNull(noQ);
        assertEquals("Chưa chọn câu hỏi", noQ.title());

        viewModel.selectRandomExamQuestions(1);
        assertTrue(viewModel.getSelectedQuestionCountText().contains("1 câu hỏi"));

        UserDto sv = new UserDto("usr-sv-99", "sv99", "Sinh Viên 99", null, UserRole.STUDENT, "CNTT", "ACTIVE", 1);
        fakeService.listUsersFuture = CompletableFuture.completedFuture(new UserListResponse(List.of(sv), 1, 1, 100));
        ExamDto createdExam = new ExamDto("EX-777", "Thi giữa kỳ", "Lập trình mạng", 0, 0, 45, 1, "OPEN");
        fakeService.createExamFuture = CompletableFuture.completedFuture(createdExam);
        fakeService.examReadinessFuture = CompletableFuture.completedFuture(
                new ExamReadinessDto("EX-777", 4, 4, true, "OK"));
        fakeService.examMonitorFuture = CompletableFuture.completedFuture(
                new ExamMonitorDto("EX-777", "Thi giữa kỳ", 30, 5, 10, 15, 1_700_000_000L));

        viewModel.createExam("Thi giữa kỳ", "Lập trình mạng", 45);

        assertNotNull(fakeService.lastCreatedExamRequest);
        assertEquals("FIXED", fakeService.lastCreatedExamRequest.getExamType());
        assertEquals(List.of("usr-sv-99"), fakeService.lastCreatedExamRequest.getAssignedStudentIds());
        assertEquals("EX-777", viewModel.getMonitorExamId());
        assertEquals("EX-777", viewModel.getScoreExamId());
        assertEquals(LecturerMainViewModel.ReadinessLevel.READY, viewModel.getReadinessStatus().level());
        assertEquals("30", viewModel.getMonitorStats().totalAssigned());
        assertEquals("15", viewModel.getMonitorStats().submitted());
    }

    @Test
    void scoresStatsAndCsvExportWriteBomAndFormattedRows(@TempDir Path tempDir) throws Exception {
        ScoreItemDto s1 = new ScoreItemDto("u1", "SV001", "Nguyễn Văn An", 8.75, 17, 20, 0L, false, "SUBMITTED");
        fakeService.scoresFuture = CompletableFuture.completedFuture(new ScoreListResponse(List.of(s1), 1, 1, 100, true));
        fakeService.statsFuture = CompletableFuture.completedFuture(
                new ExamStatsDto("EX-1", 8.75, 8.75, 8.75, 1, Map.of("0-5", 0, "5-7", 0, "7-9", 1, "9-10", 0), Map.of()));

        viewModel.loadScoresAndStats("EX-1");

        assertEquals(1, viewModel.getScoreRows().size());
        assertEquals("SV001", viewModel.getScoreRows().get(0).studentCode());
        assertEquals("17 câu", viewModel.getScoreRows().get(0).correctText());
        assertTrue(viewModel.getScoreStats().distributionText().contains("7-9: 1"));

        fakeService.fetchAllScoresFuture = CompletableFuture.completedFuture(List.of(s1));
        Path outCsv = tempDir.resolve("BangDiem_EX-1.csv");

        viewModel.exportScoresCsv("EX-1", outCsv);

        assertFalse(viewModel.isExportProgressVisible());
        assertTrue(viewModel.isExportButtonEnabled());
        byte[] bytes = Files.readAllBytes(outCsv);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String content = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        assertTrue(content.contains("STT,Mã sinh viên,Họ và tên"));
        assertTrue(content.contains("1,\"SV001\",\"Nguyễn Văn An\",8.75,17,\"-\",\"Đã nộp bài\""));
    }

    @Test
    void retakeApprovalConnectionRefreshAndLogoutWorkCorrectly() {
        RetakeRequestDto pending = new RetakeRequestDto("REQ-123456789", "EX-1", "Giữa kỳ", "LTM",
                "u1", "SV001", "Nguyễn An", "Mất mạng", "PENDING", 0L, 0L);
        fakeService.retakeRequestsFuture = CompletableFuture.completedFuture(List.of(pending));

        viewModel.loadRetakeRequests(LecturerMainViewModel.RetakeFilter.PENDING);
        assertEquals("PENDING", fakeService.lastRetakeFilter);
        assertEquals(1, viewModel.getRetakeRows().size());
        assertEquals("REQ-1234...", viewModel.getRetakeRows().get(0).shortId());
        assertFalse(viewModel.isApproveRetakeEnabled());

        viewModel.selectRetakeRow(0);
        assertTrue(viewModel.isApproveRetakeEnabled());
        assertTrue(viewModel.isRejectRetakeEnabled());

        viewModel.requestApproveRetake();
        LecturerMainViewModel.RetakeDecisionConfirmation approveConfirm = findLastValue(
                LecturerMainViewModel.PROP_RETAKE_DECISION_CONFIRM, LecturerMainViewModel.RetakeDecisionConfirmation.class);
        assertNotNull(approveConfirm);
        assertTrue(approveConfirm.approve());

        viewModel.confirmRetakeDecision("REQ-123456789", true);
        assertEquals("REQ-123456789", fakeService.lastDecideRetakeId);
        assertEquals("APPROVE", fakeService.lastDecideRetakeAction);

        CompletableFuture<Void> failedReject = new CompletableFuture<>();
        failedReject.completeExceptionally(new ExamClientException(409, "Đã xử lý trước đó"));
        fakeService.decideRetakeFuture = failedReject;
        viewModel.confirmRetakeDecision("REQ-123456789", false);
        LecturerMainViewModel.DialogMessage err = findLastValue(
                LecturerMainViewModel.PROP_ERROR_MESSAGE, LecturerMainViewModel.DialogMessage.class);
        assertNotNull(err);
        assertTrue(err.message().contains("Đã xử lý trước đó"));

        fakeService.simulateDisconnected("drop");
        assertFalse(viewModel.isConnected());
        assertFalse(viewModel.isExportButtonEnabled());
        assertFalse(viewModel.isRetakeRefreshEnabled());
        assertFalse(viewModel.isApproveRetakeEnabled());

        int prevQ = fakeService.listQuestionsCalls;
        int prevR = fakeService.listRetakeRequestsCalls;
        fakeService.simulateConnected("localhost", 9000);
        assertTrue(viewModel.isConnected());
        assertEquals(prevQ + 1, fakeService.listQuestionsCalls);
        assertEquals(prevR + 1, fakeService.listRetakeRequestsCalls);

        viewModel.logout();
        assertTrue(fakeService.listeners.isEmpty());
        assertEquals(1, fakeService.disconnectCalls);
        assertEquals(Boolean.TRUE, findLastValue(LecturerMainViewModel.PROP_LOGGED_OUT, Boolean.class));
    }

    private <T> T findLastValue(String propertyName, Class<T> type) {
        T found = null;
        for (PropertyChangeEvent evt : events) {
            if (propertyName.equals(evt.getPropertyName()) && type.isInstance(evt.getNewValue())) {
                found = type.cast(evt.getNewValue());
            }
        }
        return found;
    }
}
