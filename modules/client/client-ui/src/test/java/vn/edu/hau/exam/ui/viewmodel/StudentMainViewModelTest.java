package vn.edu.hau.exam.ui.viewmodel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.hau.exam.client.service.ExamClientException;
import vn.edu.hau.exam.common.dto.ExamItemDto;
import vn.edu.hau.exam.common.dto.ExamListResponse;
import vn.edu.hau.exam.common.dto.StartExamResponse;

import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class StudentMainViewModelTest {

    private FakeExamService fakeService;
    private StudentMainViewModel viewModel;
    private List<PropertyChangeEvent> events;

    @BeforeEach
    void setUp() {
        fakeService = new FakeExamService();
        fakeService.connected = true;
        fakeService.currentUsername = "sv_01";
        fakeService.currentFullName = "Nguyễn Văn A";

        viewModel = new StudentMainViewModel(fakeService);
        events = new ArrayList<>();
        viewModel.addPropertyChangeListener(events::add);
    }

    @Test
    void initialStateExposesTitleUserInfoAndRegistersListener() {
        assertEquals("Cổng Thi Trực Tuyến - Thí Sinh: Nguyễn Văn A", viewModel.getWindowTitle());
        assertEquals("Sinh viên: Nguyễn Văn A (sv_01) - Vai trò: Sinh viên", viewModel.getUserInfoText());
        assertTrue(viewModel.isConnected());
        assertTrue(viewModel.isRefreshEnabled());
        assertFalse(viewModel.isStartButtonEnabled());
        assertFalse(viewModel.isRetakeButtonEnabled());
        assertEquals("VÀO THI NGAY", viewModel.getStartButtonText());
        assertEquals("XIN THI LẠI", viewModel.getRetakeButtonText());
        assertEquals(1, fakeService.listeners.size());
    }

    @Test
    void loadExamsForwardsFilterKeywordAndMapsExamRows() {
        ExamItemDto openExam = exam("EX-1", "Giữa kỳ Mạng", "Lập trình mạng", "OPEN", null, 8.5, 45);
        ExamItemDto retakePending = exam("EX-2", "Cuối kỳ Web", "Lập trình Web", "CLOSED", "PENDING", null, 60);
        fakeService.listExamsFuture = CompletableFuture.completedFuture(
                new ExamListResponse(2, 1, 50, List.of(openExam, retakePending))
        );

        viewModel.loadExams(StudentMainViewModel.StatusFilter.OPEN, "  Mạng  ");

        assertEquals(1, fakeService.listExamsCalls);
        assertEquals("OPEN", fakeService.lastListExamsStatus);
        assertEquals("Mạng", fakeService.lastListExamsKeyword);
        assertFalse(viewModel.isLoading());
        assertTrue(viewModel.isRefreshEnabled());

        assertEquals(2, viewModel.getExamRows().size());
        StudentMainViewModel.ExamRow first = viewModel.getExamRows().get(0);
        assertEquals("EX-1", first.id());
        assertEquals("45 phút", first.durationText());
        assertEquals("Đang diễn ra", first.statusText());
        assertEquals("8.50", first.scoreText());

        StudentMainViewModel.ExamRow second = viewModel.getExamRows().get(1);
        assertEquals("Chờ duyệt thi lại", second.statusText());
        assertEquals("-", second.scoreText());
    }

    @Test
    void loadExamsSkipsWhenDisconnectedAndEmitsErrorOnFailure() {
        fakeService.connected = false;
        viewModel.loadExams();
        assertEquals(0, fakeService.listExamsCalls);

        fakeService.connected = true;
        CompletableFuture<ExamListResponse> failed = new CompletableFuture<>();
        failed.completeExceptionally(new ExamClientException(500, "Lỗi truy vấn"));
        fakeService.listExamsFuture = failed;

        viewModel.loadExams();

        assertFalse(viewModel.isLoading());
        StudentMainViewModel.DialogMessage err = findLastValue(
                StudentMainViewModel.PROP_ERROR_MESSAGE, StudentMainViewModel.DialogMessage.class);
        assertNotNull(err);
        assertEquals("Thông báo lỗi", err.title());
        assertTrue(err.message().contains("Lỗi truy vấn"));
    }

    @Test
    void selectingRowsUpdatesStartAndRetakeButtonStates() {
        List<ExamItemDto> items = List.of(
                exam("EX-OPEN", "Ca 1", "Mạng", "OPEN", null, null, 45),
                exam("EX-PROG", "Ca 2", "Mạng", "IN_PROGRESS", null, null, 45),
                exam("EX-SUB", "Ca 3", "Mạng", "SUBMITTED", null, 7.0, 45),
                exam("EX-PEND", "Ca 4", "Mạng", "CLOSED", "PENDING", 5.0, 45)
        );
        fakeService.listExamsFuture = CompletableFuture.completedFuture(new ExamListResponse(4, 1, 50, items));
        viewModel.loadExams();

        viewModel.selectExamRow(0);
        assertTrue(viewModel.isStartButtonEnabled());
        assertEquals("VÀO THI NGAY", viewModel.getStartButtonText());
        assertFalse(viewModel.isRetakeButtonEnabled());

        viewModel.selectExamRow(1);
        assertTrue(viewModel.isStartButtonEnabled());
        assertEquals("TIẾP TỤC LÀM BÀI", viewModel.getStartButtonText());
        assertFalse(viewModel.isRetakeButtonEnabled());

        viewModel.selectExamRow(2);
        assertFalse(viewModel.isStartButtonEnabled());
        assertTrue(viewModel.isRetakeButtonEnabled());
        assertEquals("XIN THI LẠI", viewModel.getRetakeButtonText());

        viewModel.selectExamRow(3);
        assertFalse(viewModel.isStartButtonEnabled());
        assertFalse(viewModel.isRetakeButtonEnabled());
        assertEquals("CHỜ DUYỆT", viewModel.getRetakeButtonText());

        viewModel.selectExamRow(-1);
        assertFalse(viewModel.isStartButtonEnabled());
        assertFalse(viewModel.isRetakeButtonEnabled());
    }

    @Test
    void startExamFlowEmitsConfirmationThenStartedExamOrError() {
        ExamItemDto openExam = exam("EX-START", "Thi thử", "Java", "OPEN", null, null, 30);
        fakeService.listExamsFuture = CompletableFuture.completedFuture(new ExamListResponse(1, 1, 50, List.of(openExam)));
        viewModel.loadExams();
        viewModel.selectExamRow(0);

        viewModel.requestStartExam();
        StudentMainViewModel.StartExamConfirmation confirm = findLastValue(
                StudentMainViewModel.PROP_START_EXAM_CONFIRM, StudentMainViewModel.StartExamConfirmation.class);
        assertNotNull(confirm);
        assertEquals("Thi thử", confirm.title());
        assertEquals(30, confirm.durationMinutes());

        StartExamResponse startResp = new StartExamResponse();
        startResp.setAttemptId("ATT-1");
        fakeService.startExamFuture = CompletableFuture.completedFuture(startResp);

        viewModel.confirmStartExam();
        assertEquals("EX-START", fakeService.lastStartedExamId);
        assertSame(startResp, findLastValue(StudentMainViewModel.PROP_EXAM_STARTED, StartExamResponse.class));

        CompletableFuture<StartExamResponse> failedStart = new CompletableFuture<>();
        failedStart.completeExceptionally(new ExamClientException(409, "Ca thi chưa mở"));
        fakeService.startExamFuture = failedStart;

        viewModel.confirmStartExam();
        assertTrue(viewModel.isStartButtonEnabled());
        assertEquals("VÀO THI NGAY", viewModel.getStartButtonText());
        StudentMainViewModel.DialogMessage err = findLastValue(
                StudentMainViewModel.PROP_ERROR_MESSAGE, StudentMainViewModel.DialogMessage.class);
        assertNotNull(err);
        assertEquals("Lỗi vào thi", err.title());
        assertTrue(err.message().contains("Ca thi chưa mở"));
    }

    @Test
    void retakeRequestValidatesReasonSubmitsAndReloads() {
        ExamItemDto submitted = exam("EX-RET", "Cuối kỳ", "CSDL", "SUBMITTED", null, 4.0, 60);
        fakeService.listExamsFuture = CompletableFuture.completedFuture(new ExamListResponse(1, 1, 50, List.of(submitted)));
        viewModel.loadExams();
        viewModel.selectExamRow(0);

        viewModel.requestRetakeDialog();
        StudentMainViewModel.RetakePrompt prompt = findLastValue(
                StudentMainViewModel.PROP_RETAKE_PROMPT, StudentMainViewModel.RetakePrompt.class);
        assertNotNull(prompt);
        assertEquals("Cuối kỳ", prompt.examTitle());
        assertFalse(prompt.defaultReason().isBlank());

        viewModel.submitRetakeRequest("   ");
        assertNull(fakeService.lastRetakeExamId);
        StudentMainViewModel.DialogMessage warn = findLastValue(
                StudentMainViewModel.PROP_WARNING_MESSAGE, StudentMainViewModel.DialogMessage.class);
        assertNotNull(warn);
        assertTrue(warn.message().contains("Vui lòng nhập lý do xin thi lại"));

        viewModel.submitRetakeRequest("  Mất kết nối mạng  ");
        assertEquals("EX-RET", fakeService.lastRetakeExamId);
        assertEquals("Mất kết nối mạng", fakeService.lastRetakeReason);
        assertEquals(2, fakeService.listExamsCalls);

        StudentMainViewModel.DialogMessage info = findLastValue(
                StudentMainViewModel.PROP_INFO_MESSAGE, StudentMainViewModel.DialogMessage.class);
        assertNotNull(info);
        assertEquals("Gửi yêu cầu thành công", info.title());
    }

    @Test
    void connectionEventsUpdateTitleButtonsAndReloadOnReconnect() {
        ExamItemDto openExam = exam("EX-1", "Ca 1", "Mạng", "OPEN", null, null, 45);
        fakeService.listExamsFuture = CompletableFuture.completedFuture(new ExamListResponse(1, 1, 50, List.of(openExam)));
        viewModel.loadExams();
        viewModel.selectExamRow(0);
        assertTrue(viewModel.isStartButtonEnabled());

        fakeService.simulateDisconnected("timeout");
        assertFalse(viewModel.isConnected());
        assertFalse(viewModel.isRefreshEnabled());
        assertFalse(viewModel.isStartButtonEnabled());
        assertEquals("[MẤT KẾT NỐI] Cổng Thi Trực Tuyến - Thí Sinh: Nguyễn Văn A", viewModel.getWindowTitle());

        fakeService.simulateReconnecting(2, 4);
        assertTrue(viewModel.getWindowTitle().contains("(Thử lại #2 sau 4s)"));

        fakeService.simulateConnected("localhost", 9000);
        assertTrue(viewModel.isConnected());
        assertTrue(viewModel.isRefreshEnabled());
        assertEquals("Cổng Thi Trực Tuyến - Thí Sinh: Nguyễn Văn A", viewModel.getWindowTitle());
        assertEquals(2, fakeService.listExamsCalls);
    }

    @Test
    void logoutRemovesListenerDisconnectsAndEmitsLoggedOutEvent() {
        viewModel.logout();

        assertTrue(fakeService.listeners.isEmpty());
        assertEquals(1, fakeService.disconnectCalls);
        assertEquals(Boolean.TRUE, findLastValue(StudentMainViewModel.PROP_LOGGED_OUT, Boolean.class));
    }

    private ExamItemDto exam(String id, String title, String subject, String status, String retakeStatus, Double score, int duration) {
        ExamItemDto dto = new ExamItemDto(id, title, subject, duration, 0L, 0L, status, 20);
        dto.setRetakeStatus(retakeStatus);
        dto.setScore(score);
        return dto;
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
