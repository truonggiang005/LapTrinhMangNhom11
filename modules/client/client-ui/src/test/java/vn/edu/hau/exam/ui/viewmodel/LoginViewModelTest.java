package vn.edu.hau.exam.ui.viewmodel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.hau.exam.client.service.ExamClientException;

import java.beans.PropertyChangeEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class LoginViewModelTest {

    private FakeExamService fakeService;
    private LoginViewModel viewModel;
    private List<PropertyChangeEvent> events;

    @BeforeEach
    void setUp() {
        fakeService = new FakeExamService();
        viewModel = new LoginViewModel(fakeService);
        events = new ArrayList<>();
        viewModel.addPropertyChangeListener(events::add);
    }

    @Test
    void loginWithMissingFieldsEmitsValidationWarningAndDoesNotConnect() {
        viewModel.login("localhost", "9000", "", "123456");

        assertNull(fakeService.connectedHost);
        assertFalse(viewModel.isLoading());

        LoginViewModel.DialogMessage warning = findLastValue(LoginViewModel.PROP_VALIDATION_WARNING, LoginViewModel.DialogMessage.class);
        assertNotNull(warning);
        assertEquals("Thiếu thông tin", warning.title());
    }

    @Test
    void loginWithInvalidPortEmitsValidationWarning() {
        viewModel.login("localhost", "abc", "sv_01", "123456");

        assertNull(fakeService.connectedHost);
        LoginViewModel.DialogMessage warning = findLastValue(LoginViewModel.PROP_VALIDATION_WARNING, LoginViewModel.DialogMessage.class);
        assertNotNull(warning);
        assertEquals("Lỗi cổng", warning.title());
    }

    @Test
    void loginWithNonPositivePortEmitsValidationWarning() {
        viewModel.login("localhost", "0", "sv_01", "123456");

        assertNull(fakeService.connectedHost);
        LoginViewModel.DialogMessage warning = findLastValue(LoginViewModel.PROP_VALIDATION_WARNING, LoginViewModel.DialogMessage.class);
        assertNotNull(warning);
        assertEquals("Lỗi cổng", warning.title());
    }

    @Test
    void loginSuccessUpdatesLoadingAndEmitsAuthenticatedRole() {
        fakeService.currentRole = "STUDENT";
        fakeService.sessionToken = "tok-123";

        viewModel.login(" 127.0.0.1 ", " 9000 ", " sv_01 ", " 123456 ");

        assertEquals("127.0.0.1", fakeService.connectedHost);
        assertEquals(9000, fakeService.connectedPort);
        assertEquals("sv_01", fakeService.currentUsername);
        assertFalse(viewModel.isLoading());
        assertEquals("Đăng nhập thành công!", viewModel.getStatusMessage());
        assertEquals("STUDENT", findLastValue(LoginViewModel.PROP_AUTHENTICATED_ROLE, String.class));
        assertTrue(events.stream().anyMatch(e -> LoginViewModel.PROP_LOADING.equals(e.getPropertyName()) && Boolean.TRUE.equals(e.getNewValue())));
        assertTrue(events.stream().anyMatch(e -> LoginViewModel.PROP_LOADING.equals(e.getPropertyName()) && Boolean.FALSE.equals(e.getNewValue())));
    }

    @Test
    void loginResolvesRoleFromBase64TokenWhenRoleFieldIsBlank() {
        String payloadJson = "{\"userId\":\"u-1\",\"username\":\"gv_01\",\"role\":\"lecturer\"}";
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        fakeService.currentRole = "";
        fakeService.sessionToken = encoded + ".sig";

        viewModel.login("localhost", "9000", "gv_01", "123456");

        assertEquals("LECTURER", findLastValue(LoginViewModel.PROP_AUTHENTICATED_ROLE, String.class));
    }

    @Test
    void loginWithUnknownRoleEmitsErrorAndDoesNotNavigate() {
        fakeService.currentRole = "GUEST";
        fakeService.sessionToken = "tok";

        viewModel.login("localhost", "9000", "guest", "123456");

        assertNull(findLastValue(LoginViewModel.PROP_AUTHENTICATED_ROLE, String.class));
        LoginViewModel.DialogMessage error = findLastValue(LoginViewModel.PROP_LOGIN_ERROR, LoginViewModel.DialogMessage.class);
        assertNotNull(error);
        assertTrue(error.message().contains("Vai trò không xác định: GUEST"));
        assertFalse(viewModel.isLoading());
    }

    @Test
    void connectionRefusedEmitsConnectionErrorMessage() {
        CompletableFuture<Void> failed = new CompletableFuture<>();
        failed.completeExceptionally(new IOException("Connection refused: connect"));
        fakeService.connectFuture = failed;

        viewModel.login("localhost", "9000", "sv_01", "123456");

        assertFalse(viewModel.isLoading());
        LoginViewModel.DialogMessage error = findLastValue(LoginViewModel.PROP_LOGIN_ERROR, LoginViewModel.DialogMessage.class);
        assertNotNull(error);
        assertEquals("Lỗi kết nối", error.title());
        assertTrue(error.message().contains("localhost:9000"));
    }

    @Test
    void invalidCredentialsEmitsAuthErrorMessage() {
        CompletableFuture<String> failedLogin = new CompletableFuture<>();
        failedLogin.completeExceptionally(new ExamClientException(401, "Sai tên đăng nhập hoặc mật khẩu"));
        fakeService.loginFuture = failedLogin;

        viewModel.login("localhost", "9000", "sv_01", "wrong");

        assertFalse(viewModel.isLoading());
        LoginViewModel.DialogMessage error = findLastValue(LoginViewModel.PROP_LOGIN_ERROR, LoginViewModel.DialogMessage.class);
        assertNotNull(error);
        assertEquals("Lỗi đăng nhập", error.title());
        assertTrue(error.message().contains("Sai tên đăng nhập hoặc mật khẩu"));
    }

    @Test
    void resetFormClearsPasswordAndRestoresDefaultStatus() {
        viewModel.resetForm();

        assertEquals("", findLastValue(LoginViewModel.PROP_PASSWORD, String.class));
        assertEquals(LoginViewModel.DEFAULT_STATUS_MESSAGE, viewModel.getStatusMessage());
        assertFalse(viewModel.isLoading());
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
