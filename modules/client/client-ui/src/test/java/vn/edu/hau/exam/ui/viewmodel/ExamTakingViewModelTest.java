package vn.edu.hau.exam.ui.viewmodel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.hau.exam.client.service.ExamClientException;
import vn.edu.hau.exam.common.dto.OptionDto;
import vn.edu.hau.exam.common.dto.QuestionDto;
import vn.edu.hau.exam.common.dto.StartExamResponse;
import vn.edu.hau.exam.common.dto.SubmitResultDto;

import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class ExamTakingViewModelTest {

    private FakeExamService fakeService;
    private StartExamResponse startResponse;
    private ExamTakingViewModel viewModel;
    private List<PropertyChangeEvent> events;

    @BeforeEach
    void setUp() {
        fakeService = new FakeExamService();
        fakeService.currentFullName = "Nguyễn Văn A";

        QuestionDto q1 = new QuestionDto("Q1", 1, "TCP là giao thức tầng nào?", List.of(
                new OptionDto("O1", "A", "Transport"),
                new OptionDto("O2", "B", "Network")
        ));
        q1.setSelectedOptionId("O1");

        QuestionDto q2 = new QuestionDto("Q2", 2, "Cổng mặc định MySQL?", List.of(
                new OptionDto("O3", "A", "3306"),
                new OptionDto("O4", "B", "5432")
        ));
        q2.setMarked(true);

        QuestionDto q3 = new QuestionDto("Q3", 3, "HTTP dùng TCP hay UDP?", List.of(
                new OptionDto("O5", "A", "TCP"),
                new OptionDto("O6", "B", "ICMP")
        ));

        startResponse = new StartExamResponse();
        startResponse.setAttemptId("ATT-99");
        startResponse.setExamId("EX-1");
        startResponse.setExamTitle("Giữa kỳ LTM");
        startResponse.setSubject("Lập trình mạng");
        startResponse.setDurationMinutes(45);
        startResponse.setRemainingSeconds(2700L);
        startResponse.setQuestions(List.of(q1, q2, q3));

        viewModel = new ExamTakingViewModel(fakeService, startResponse);
        events = new ArrayList<>();
        viewModel.addPropertyChangeListener(events::add);
    }

    @Test
    void initialStateLoadsMetadataFirstQuestionAndRecoveredPalette() {
        assertEquals("Bài thi: Giữa kỳ LTM - Lập trình mạng | Thí sinh: Nguyễn Văn A", viewModel.getWindowTitle());
        assertEquals("Giữa kỳ LTM", viewModel.getExamTitle());
        assertEquals("Môn: Lập trình mạng | Tổng số câu: 3 | Thời gian: 45 phút", viewModel.getExamSubtitle());
        assertEquals("45:00", viewModel.getTimerText());
        assertEquals(1, fakeService.listeners.size());

        ExamTakingViewModel.QuestionViewState qState = viewModel.getCurrentQuestionState();
        assertEquals("Câu hỏi 1 / 3", qState.titleText());
        assertFalse(qState.canGoPrevious());
        assertTrue(qState.canGoNext());
        assertTrue(qState.options().get(0).selected());
        assertFalse(qState.options().get(1).selected());

        List<ExamTakingViewModel.PaletteItemState> palette = viewModel.getPaletteItems();
        assertEquals(3, palette.size());
        assertEquals(ExamTakingViewModel.PaletteStatus.ANSWERED, palette.get(0).status());
        assertTrue(palette.get(0).current());
        assertEquals(ExamTakingViewModel.PaletteStatus.MARKED, palette.get(1).status());
        assertEquals(ExamTakingViewModel.PaletteStatus.UNANSWERED, palette.get(2).status());
    }

    @Test
    void navigationUpdatesCurrentQuestionNotifiesServiceAndGuardsBounds() {
        viewModel.previousQuestion();
        assertEquals(0, fakeService.questionChangedCalls);

        viewModel.nextQuestion();
        assertEquals(1, fakeService.questionChangedCalls);
        assertEquals("Q1", fakeService.lastPrevQuestionId);
        assertEquals("Q2", fakeService.lastCurrentQuestionId);
        assertEquals("Câu hỏi 2 / 3", viewModel.getCurrentQuestionState().titleText());
        assertTrue(viewModel.getCurrentQuestionState().marked());

        viewModel.goToQuestion(2);
        assertFalse(viewModel.getCurrentQuestionState().canGoNext());
        assertTrue(viewModel.getCurrentQuestionState().canGoPrevious());

        viewModel.goToQuestion(10);
        assertEquals(2, viewModel.getCurrentQuestionState().index());
    }

    @Test
    void selectingOptionAndMarkingPreservesBothInAnswersAndPalette() {
        viewModel.goToQuestion(2);
        viewModel.selectOption("O5");

        assertNotNull(fakeService.answersMap.get("Q3"));
        assertEquals("O5", fakeService.answersMap.get("Q3").getSelectedOptionId());
        assertFalse(fakeService.answersMap.get("Q3").isMarked());
        assertEquals(ExamTakingViewModel.PaletteStatus.ANSWERED, viewModel.getPaletteItems().get(2).status());

        viewModel.setCurrentQuestionMarked(true);
        assertEquals("O5", fakeService.answersMap.get("Q3").getSelectedOptionId());
        assertTrue(fakeService.answersMap.get("Q3").isMarked());
        assertEquals(ExamTakingViewModel.PaletteStatus.MARKED, viewModel.getPaletteItems().get(2).status());
    }

    @Test
    void serverPushEventsUpdateTimerSaveStatusAndOfflineBanner() {
        fakeService.simulateClockTick(299L);
        assertEquals("04:59", viewModel.getTimerText());
        assertTrue(viewModel.isTimerUrgent());

        fakeService.simulateSaveStatusChanged("Chưa lưu – đang thử lại", true);
        assertEquals("Chưa lưu – đang thử lại", viewModel.getSaveStatus().text());
        assertTrue(viewModel.getSaveStatus().error());

        fakeService.simulateDisconnected("drop");
        assertTrue(viewModel.getOfflineBanner().visible());

        fakeService.simulateReconnecting(3, 8);
        assertTrue(viewModel.getOfflineBanner().visible());
        assertTrue(viewModel.getOfflineBanner().message().contains("lần 3"));

        fakeService.simulateConnected("localhost", 9000);
        assertFalse(viewModel.getOfflineBanner().visible());

        fakeService.simulateTimeWarning("Còn 1 phút!", 60L);
        ExamTakingViewModel.DialogMessage warning = findLastValue(
                ExamTakingViewModel.PROP_TIME_WARNING, ExamTakingViewModel.DialogMessage.class);
        assertNotNull(warning);
        assertEquals("Còn 1 phút!", warning.message());
    }

    @Test
    void manualSubmitConfirmationCountsAnswersAndHandlesSuccessAndFailure() {
        viewModel.requestSubmit();
        ExamTakingViewModel.SubmitConfirmation confirm = findLastValue(
                ExamTakingViewModel.PROP_SUBMIT_CONFIRM, ExamTakingViewModel.SubmitConfirmation.class);
        assertNotNull(confirm);
        assertEquals(1, confirm.answeredCount());
        assertEquals(3, confirm.totalQuestions());
        assertEquals(2, confirm.unansweredCount());

        CompletableFuture<SubmitResultDto> failed = new CompletableFuture<>();
        failed.completeExceptionally(new ExamClientException(500, "Lỗi lưu bài"));
        fakeService.submitFuture = failed;

        viewModel.confirmSubmit();
        assertTrue(viewModel.isSubmitButtonEnabled());
        assertEquals("NỘP BÀI THI", viewModel.getSubmitButtonText());
        ExamTakingViewModel.DialogMessage err = findLastValue(
                ExamTakingViewModel.PROP_ERROR_MESSAGE, ExamTakingViewModel.DialogMessage.class);
        assertNotNull(err);
        assertTrue(err.message().contains("Lỗi lưu bài"));

        SubmitResultDto result = new SubmitResultDto("ATT-99", "EX-1", "SUBMITTED", 9.0, 9, 10, false, 1_700_000_100L);
        fakeService.submitFuture = CompletableFuture.completedFuture(result);

        viewModel.confirmSubmit();
        assertEquals("ATT-99", fakeService.lastSubmittedAttemptId);
        assertTrue(fakeService.listeners.isEmpty());

        ExamTakingViewModel.SubmitResultSummary summary = findLastValue(
                ExamTakingViewModel.PROP_SUBMIT_RESULT, ExamTakingViewModel.SubmitResultSummary.class);
        assertNotNull(summary);
        assertEquals(9.0, summary.score(), 0.001);
        assertEquals(9, summary.correctCount());
        assertEquals(10, summary.totalQuestions());
    }

    @Test
    void timeUpEmitsNoticeAndAutoSubmitsAttempt() {
        SubmitResultDto result = new SubmitResultDto("ATT-99", "EX-1", "SUBMITTED", 6.5, 13, 20, false, 1_700_000_200L);
        fakeService.submitFuture = CompletableFuture.completedFuture(result);

        fakeService.simulateTimeUp();

        ExamTakingViewModel.DialogMessage timeUp = findLastValue(
                ExamTakingViewModel.PROP_TIME_UP, ExamTakingViewModel.DialogMessage.class);
        assertNotNull(timeUp);
        assertEquals("Hết giờ làm bài", timeUp.title());
        assertEquals(1, fakeService.submitCalls);
        assertEquals("ATT-99", fakeService.lastSubmittedAttemptId);
        assertNotNull(findLastValue(ExamTakingViewModel.PROP_SUBMIT_RESULT, ExamTakingViewModel.SubmitResultSummary.class));
    }

    @Test
    void requestExitAndDisposeEmitConfirmAndRemoveListener() {
        viewModel.requestExit();
        ExamTakingViewModel.DialogMessage exitConfirm = findLastValue(
                ExamTakingViewModel.PROP_EXIT_CONFIRM, ExamTakingViewModel.DialogMessage.class);
        assertNotNull(exitConfirm);
        assertEquals("Cảnh báo thoát bài thi", exitConfirm.title());

        viewModel.dispose();
        assertTrue(fakeService.listeners.isEmpty());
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
