package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.ui.common.BaseViewModel;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.enums.UserRole;
import vn.edu.hau.exam.common.util.JsonUtil;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * ViewModel for the Login screen.
 * Handles input validation, TCP connection + authentication orchestration,
 * token role extraction, and error classification.
 */
public class LoginViewModel extends BaseViewModel {

    private static final Logger log = LoggerFactory.getLogger(LoginViewModel.class);

    public static final String PROP_LOADING = "loading";
    public static final String PROP_STATUS_MESSAGE = "statusMessage";
    public static final String PROP_PASSWORD = "password";
    public static final String PROP_VALIDATION_WARNING = "validationWarning";
    public static final String PROP_LOGIN_ERROR = "loginError";
    public static final String PROP_AUTHENTICATED_ROLE = "authenticatedRole";

    public static final String DEFAULT_STATUS_MESSAGE = "Sẵn sàng kết nối tới hệ thống máy chủ";

    public record DialogMessage(String title, String message) {
    }

    private final ExamService examService;
    private boolean loading = false;
    private String statusMessage = DEFAULT_STATUS_MESSAGE;

    public LoginViewModel(ExamService examService) {
        this.examService = Objects.requireNonNull(examService, "examService must not be null");
    }

    public boolean isLoading() {
        return loading;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    /**
     * Validates inputs, connects to Load Balancer, authenticates user,
     * and emits {@link #PROP_AUTHENTICATED_ROLE} on success.
     */
    public void login(String hostInput, String portInput, String usernameInput, String passwordInput) {
        String host = hostInput != null ? hostInput.trim() : "";
        String portStr = portInput != null ? portInput.trim() : "";
        String username = usernameInput != null ? usernameInput.trim() : "";
        String password = passwordInput != null ? passwordInput.trim() : "";

        if (host.isEmpty() || portStr.isEmpty() || username.isEmpty() || password.isEmpty()) {
            firePropertyChange(PROP_VALIDATION_WARNING, null, new DialogMessage(
                    "Thiếu thông tin",
                    "Vui lòng nhập đầy đủ địa chỉ máy chủ, cổng, tên đăng nhập và mật khẩu!"
            ));
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portStr);
            if (port <= 0 || port > 65535) {
                throw new NumberFormatException("Port out of range");
            }
        } catch (NumberFormatException e) {
            firePropertyChange(PROP_VALIDATION_WARNING, null, new DialogMessage(
                    "Lỗi cổng",
                    "Cổng máy chủ phải là số nguyên dương hợp lệ!"
            ));
            return;
        }

        setLoadingState(true, "Đang kết nối tới máy chủ " + host + ":" + port + "...");

        examService.connect(host, port)
                .thenCompose(v -> {
                    setStatusMessage("Đang xác thực thông tin đăng nhập...");
                    return examService.login(username, password);
                })
                .thenAccept(tokenStr -> {
                    String role = resolveUserRole(tokenStr);
                    if (role == null || role.isBlank()) {
                        setLoadingState(false, "Đăng nhập thất bại");
                        firePropertyChange(PROP_LOGIN_ERROR, null, new DialogMessage(
                                "Lỗi",
                                "Không tìm thấy phiên làm việc sau đăng nhập!"
                        ));
                        return;
                    }

                    if (!isKnownRole(role)) {
                        setLoadingState(false, "Đăng nhập thất bại");
                        firePropertyChange(PROP_LOGIN_ERROR, null, new DialogMessage(
                                "Lỗi",
                                "Vai trò không xác định: " + role
                        ));
                        return;
                    }

                    setLoadingState(false, "Đăng nhập thành công!");
                    firePropertyChange(PROP_AUTHENTICATED_ROLE, null, role.toUpperCase());
                })
                .exceptionally(ex -> {
                    String err = unwrapErrorMessage(ex);
                    log.error("Lỗi đăng nhập: {}", err, ex);

                    if (err.contains("Connection refused") || err.contains("connect")) {
                        setLoadingState(false, "Không thể kết nối tới máy chủ. Vui lòng kiểm tra lại địa chỉ và cổng!");
                        firePropertyChange(PROP_LOGIN_ERROR, null, new DialogMessage(
                                "Lỗi kết nối",
                                "Không thể kết nối tới máy chủ tại " + host + ":" + port + "!\n" +
                                "Vui lòng kiểm tra xem máy chủ hoặc bộ điều phối đã được khởi động chưa."
                        ));
                    } else {
                        setLoadingState(false, "Đăng nhập thất bại: " + err);
                        firePropertyChange(PROP_LOGIN_ERROR, null, new DialogMessage(
                                "Lỗi đăng nhập",
                                "Đăng nhập thất bại: " + err
                        ));
                    }
                    return null;
                });
    }

    public void resetForm() {
        firePropertyChange(PROP_PASSWORD, null, "");
        setLoadingState(false, DEFAULT_STATUS_MESSAGE);
    }

    private String resolveUserRole(String loginToken) {
        String role = examService.getCurrentRole();
        if (role != null && !role.isBlank()) {
            return role;
        }
        if (examService.getCurrentToken() != null && examService.getCurrentToken().getRole() != null) {
            return examService.getCurrentToken().getRole().name();
        }
        String token = (loginToken != null && !loginToken.isBlank()) ? loginToken : examService.getSessionToken();
        if (token != null && token.contains(".")) {
            try {
                String[] parts = token.split("\\.");
                byte[] decoded = Base64.getUrlDecoder().decode(parts[0]);
                JsonNode tokenNode = JsonUtil.readTree(new String(decoded, StandardCharsets.UTF_8));
                if (tokenNode.has("role")) {
                    return tokenNode.get("role").asText();
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private boolean isKnownRole(String role) {
        try {
            UserRole.valueOf(role.toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void setLoadingState(boolean newLoading, String newStatusMessage) {
        boolean oldLoading = this.loading;
        this.loading = newLoading;
        setStatusMessage(newStatusMessage);
        if (oldLoading != newLoading) {
            firePropertyChange(PROP_LOADING, oldLoading, newLoading);
        }
    }

    private void setStatusMessage(String newStatusMessage) {
        String oldMsg = this.statusMessage;
        this.statusMessage = newStatusMessage;
        firePropertyChange(PROP_STATUS_MESSAGE, oldMsg, newStatusMessage);
    }

    private String unwrapErrorMessage(Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        return cause != null && cause.getMessage() != null ? cause.getMessage() : "Lỗi không xác định";
    }
}
