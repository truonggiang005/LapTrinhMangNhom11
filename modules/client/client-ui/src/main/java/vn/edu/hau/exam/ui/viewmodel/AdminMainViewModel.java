package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.ui.common.BaseViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.client.service.ExamClientAdapter;
import vn.edu.hau.exam.client.service.ExamService;
import vn.edu.hau.exam.common.dto.LogEntryDto;
import vn.edu.hau.exam.common.dto.UserDto;
import vn.edu.hau.exam.common.enums.UserRole;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * ViewModel for the Administrator Portal screen ({@code AdminMainFrame}).
 * Handles cluster monitoring & load-balancer algorithm updates, user CRUD & CSV batch import,
 * log querying, and connection state without any Swing/AWT dependencies.
 */
public class AdminMainViewModel extends BaseViewModel {

    private static final Logger log = LoggerFactory.getLogger(AdminMainViewModel.class);
    private static final DateTimeFormatter LOG_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final String DISCONNECTED_PREFIX = "[MẤT KẾT NỐI] ";

    public static final String PROP_WINDOW_TITLE = "windowTitle";
    public static final String PROP_CONNECTED = "connected";
    public static final String PROP_CURRENT_ALGORITHM_TEXT = "currentAlgorithmText";
    public static final String PROP_SELECTED_ALGORITHM = "selectedAlgorithm";
    public static final String PROP_ACTIVE_SESSIONS_TEXT = "activeSessionsText";
    public static final String PROP_SERVER_ROWS = "serverRows";
    public static final String PROP_USER_ROWS = "userRows";
    public static final String PROP_LOG_ROWS = "logRows";
    public static final String PROP_INFO_MESSAGE = "infoMessage";
    public static final String PROP_WARNING_MESSAGE = "warningMessage";
    public static final String PROP_ERROR_MESSAGE = "errorMessage";
    public static final String PROP_OPEN_ADD_USER_DIALOG = "openAddUserDialog";
    public static final String PROP_OPEN_EDIT_USER_DIALOG = "openEditUserDialog";
    public static final String PROP_USER_DIALOG_SUCCESS = "userDialogSuccess";
    public static final String PROP_USER_DIALOG_WARNING = "userDialogWarning";
    public static final String PROP_USER_DIALOG_ERROR = "userDialogError";
    public static final String PROP_RESET_PASSWORD_PROMPT = "resetPasswordPrompt";
    public static final String PROP_LOCK_USER_CONFIRM = "lockUserConfirm";
    public static final String PROP_LOGGED_OUT = "loggedOut";

    public enum AlgorithmOption {
        ROUND_ROBIN("Xoay vòng tuần tự", "ROUND_ROBIN", "Xoay vòng tuần tự"),
        WEIGHTED_LEAST_CONNECTIONS("Ít kết nối nhất theo trọng số", "WEIGHTED_LEAST_CONNECTIONS", "Ít kết nối nhất");

        private final String label;
        private final String apiValue;
        private final String displayCardText;

        AlgorithmOption(String label, String apiValue, String displayCardText) {
            this.label = label;
            this.apiValue = apiValue;
            this.displayCardText = displayCardText;
        }

        public String getLabel() {
            return label;
        }

        public String getApiValue() {
            return apiValue;
        }

        public String getDisplayCardText() {
            return displayCardText;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum RoleFilter {
        ALL("TẤT CẢ", null),
        STUDENT("Sinh viên", "STUDENT"),
        LECTURER("Giảng viên", "LECTURER"),
        ADMIN("Quản trị viên", "ADMIN");

        private final String label;
        private final String apiValue;

        RoleFilter(String label, String apiValue) {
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

    public enum UserRoleOption {
        STUDENT("Sinh viên", UserRole.STUDENT),
        LECTURER("Giảng viên", UserRole.LECTURER),
        ADMIN("Quản trị viên", UserRole.ADMIN);

        private final String label;
        private final UserRole role;

        UserRoleOption(String label, UserRole role) {
            this.label = label;
            this.role = role;
        }

        public UserRole getRole() {
            return role;
        }

        public static UserRoleOption fromUserRole(UserRole role) {
            if (role == UserRole.LECTURER) {
                return LECTURER;
            }
            if (role == UserRole.ADMIN) {
                return ADMIN;
            }
            return STUDENT;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum LogTypeFilter {
        ALL("Tất cả", null),
        DISTRIBUTION("Điều phối tải", "DISTRIBUTION"),
        SYNC("Đồng bộ dữ liệu", "SYNC"),
        AUDIT("Kiểm toán hệ thống", "AUDIT");

        private final String label;
        private final String apiValue;

        LogTypeFilter(String label, String apiValue) {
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

    public record ServerNodeRow(
            Object serverId,
            String endpoint,
            boolean up,
            String statusText,
            Object activeConnections,
            Object baseWeight,
            Object effectiveWeight,
            Object clockSkewMs,
            Object avgResponseTimeMs
    ) {
    }

    public record UserRow(
            String id,
            String username,
            String fullName,
            String email,
            String roleLabel,
            String className,
            String statusLabel,
            int version
    ) {
    }

    public record LogRow(
            String timeText,
            String logType,
            String id,
            String userId,
            String action,
            String targetServer,
            String status,
            String details
    ) {
    }

    public record UserEditFormData(
            String id,
            String username,
            String fullName,
            String email,
            UserRoleOption roleOption,
            String className
    ) {
    }

    public record ResetPasswordPrompt(String userId, String username, String defaultPassword) {
    }

    public record LockUserConfirmation(String userId, String username, boolean targetLocked, String actionText) {
    }

    public record DialogMessage(String title, String message) {
    }

    private final ExamService examService;
    private final String baseTitle;
    private final ExamClientAdapter connectionListener;

    private boolean connected;
    private String windowTitle;

    // Tab 1 state
    private String currentAlgorithmText = AlgorithmOption.ROUND_ROBIN.getDisplayCardText();
    private AlgorithmOption selectedAlgorithm = AlgorithmOption.ROUND_ROBIN;
    private String activeSessionsText = "0";
    private List<ServerNodeRow> serverRows = Collections.emptyList();

    // Tab 2 state
    private RoleFilter roleFilter = RoleFilter.ALL;
    private String userSearchKeyword = "";
    private List<UserDto> currentUsers = Collections.emptyList();
    private List<UserRow> userRows = Collections.emptyList();
    private int selectedUserRowIndex = -1;

    // Tab 3 state
    private LogTypeFilter logTypeFilter = LogTypeFilter.ALL;
    private String logKeyword = "";
    private List<LogRow> logRows = Collections.emptyList();

    public AdminMainViewModel(ExamService examService) {
        this.examService = Objects.requireNonNull(examService, "examService must not be null");
        this.baseTitle = "Cổng Quản Trị Hệ Thống - Quản Trị Viên: " + safeText(examService.getCurrentFullName());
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
                refreshAll();
            }
        };
        this.examService.addListener(connectionListener);
    }

    public String getWindowTitle() {
        return windowTitle;
    }

    public String getUserInfoText() {
        return String.format("Quản trị viên: %s (%s) | Hệ thống thi trực tuyến đa máy chủ",
                safeText(examService.getCurrentFullName()),
                safeText(examService.getCurrentUsername()));
    }

    public boolean isConnected() {
        return connected;
    }

    public String getCurrentAlgorithmText() {
        return currentAlgorithmText;
    }

    public AlgorithmOption getSelectedAlgorithm() {
        return selectedAlgorithm;
    }

    public String getActiveSessionsText() {
        return activeSessionsText;
    }

    public List<ServerNodeRow> getServerRows() {
        return serverRows;
    }

    public List<UserRow> getUserRows() {
        return userRows;
    }

    public List<LogRow> getLogRows() {
        return logRows;
    }

    public void refreshAll() {
        refreshClusterStatus();
        loadUsers();
        loadLogs();
    }

    // =========================================================================
    // Tab 1: Cluster Monitoring & Algorithm
    // =========================================================================

    public void refreshClusterStatus() {
        if (!examService.isConnected()) {
            return;
        }
        examService.getAdminStatus()
                .thenAccept(this::applyClusterStatus)
                .exceptionally(ex -> {
                    log.warn("Lỗi làm mới cụm máy chủ: {}", unwrapErrorMessage(ex));
                    return null;
                });
    }

    public void applyAlgorithm(AlgorithmOption option) {
        if (!examService.isConnected() || option == null) {
            return;
        }
        examService.setAdminAlgorithm(option.getApiValue(), null)
                .thenAccept(res -> {
                    firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                            "Thành công",
                            "Chuyển đổi thuật toán điều phối thành công: " + option.getLabel()
                    ));
                    refreshClusterStatus();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi cập nhật thuật toán: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    // =========================================================================
    // Tab 2: User Management
    // =========================================================================

    public void selectUserRow(int rowIndex) {
        this.selectedUserRowIndex = rowIndex;
    }

    public void loadUsers(RoleFilter filter, String keyword) {
        this.roleFilter = filter != null ? filter : RoleFilter.ALL;
        this.userSearchKeyword = keyword != null ? keyword.trim() : "";
        loadUsers();
    }

    public void loadUsers() {
        if (!examService.isConnected()) {
            return;
        }
        String roleParam = roleFilter.getApiValue();
        String kw = userSearchKeyword.isEmpty() ? null : userSearchKeyword;

        examService.listUsers(kw, roleParam, 1, 100)
                .thenAccept(resp -> applyUserList(resp != null ? resp.getUsers() : null))
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi tải người dùng: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestAddUser() {
        if (!examService.isConnected()) {
            return;
        }
        firePropertyChange(PROP_OPEN_ADD_USER_DIALOG, null, Boolean.TRUE);
    }

    public void createUser(String usernameInput, String passwordInput, String fullNameInput,
                           String emailInput, UserRoleOption roleOption, String classNameInput) {
        if (!examService.isConnected()) {
            return;
        }
        String username = safeTrim(usernameInput);
        String password = safeTrim(passwordInput);
        String fullName = safeTrim(fullNameInput);

        if (username.isEmpty() || password.isEmpty() || fullName.isEmpty()) {
            firePropertyChange(PROP_USER_DIALOG_WARNING, null, new DialogMessage(
                    "Thiếu thông tin",
                    "Vui lòng nhập tên đăng nhập, mật khẩu và họ tên!"
            ));
            return;
        }

        UserDto newUser = new UserDto();
        newUser.setUsername(username);
        newUser.setPassword(password);
        newUser.setFullName(fullName);
        newUser.setEmail(safeTrim(emailInput));
        newUser.setRole(roleOption != null ? roleOption.getRole() : UserRole.STUDENT);
        newUser.setClassName(safeTrim(classNameInput));
        newUser.setStatus("ACTIVE");

        examService.createUser(newUser)
                .thenAccept(created -> {
                    String createdName = created != null ? safeText(created.getUsername()) : username;
                    firePropertyChange(PROP_USER_DIALOG_SUCCESS, null, new DialogMessage(
                            "Thành công",
                            "Tạo người dùng thành công: " + createdName
                    ));
                    loadUsers();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_USER_DIALOG_ERROR, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi tạo người dùng: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestEditUser() {
        if (!examService.isConnected()) {
            return;
        }
        UserDto targetUser = getSelectedUser();
        if (targetUser == null) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn một người dùng để sửa!"
            ));
            return;
        }

        UserEditFormData formData = new UserEditFormData(
                targetUser.getId(),
                safeText(targetUser.getUsername()),
                safeText(targetUser.getFullName()),
                safeText(targetUser.getEmail()),
                UserRoleOption.fromUserRole(targetUser.getRole()),
                safeText(targetUser.getClassName())
        );
        firePropertyChange(PROP_OPEN_EDIT_USER_DIALOG, null, formData);
    }

    public void updateUser(String userId, String fullNameInput, String emailInput,
                           UserRoleOption roleOption, String classNameInput) {
        if (!examService.isConnected()) {
            return;
        }
        UserDto source = findUserById(userId);
        if (source == null) {
            return;
        }

        UserDto payload = new UserDto(
                source.getId(),
                source.getUsername(),
                safeTrim(fullNameInput),
                safeTrim(emailInput),
                roleOption != null ? roleOption.getRole() : UserRole.STUDENT,
                safeTrim(classNameInput),
                source.getStatus(),
                source.getVersion()
        );

        examService.updateUser(payload)
                .thenAccept(updated -> {
                    firePropertyChange(PROP_USER_DIALOG_SUCCESS, null, new DialogMessage(
                            "Thành công",
                            "Cập nhật người dùng thành công!"
                    ));
                    loadUsers();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_USER_DIALOG_ERROR, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi cập nhật: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestResetPassword() {
        if (!examService.isConnected()) {
            return;
        }
        UserDto targetUser = getSelectedUser();
        if (targetUser == null) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn người dùng cần đặt lại mật khẩu!"
            ));
            return;
        }
        firePropertyChange(PROP_RESET_PASSWORD_PROMPT, null, new ResetPasswordPrompt(
                targetUser.getId(),
                safeText(targetUser.getUsername()),
                "123456"
        ));
    }

    public void confirmResetPassword(String userId, String username, String newPasswordInput) {
        if (!examService.isConnected() || newPasswordInput == null) {
            return;
        }
        String newPass = newPasswordInput.trim();
        if (newPass.isEmpty()) {
            return;
        }

        examService.resetUserPassword(userId, newPass)
                .thenAccept(v -> {
                    firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                            "Thành công",
                            "Đặt lại mật khẩu thành công cho '" + safeText(username) + "'!"
                    ));
                    loadUsers();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi đặt lại mật khẩu: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void requestToggleLockUser() {
        if (!examService.isConnected()) {
            return;
        }
        UserDto targetUser = getSelectedUser();
        if (targetUser == null) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Vui lòng chọn người dùng cần khóa/mở khóa!"
            ));
            return;
        }

        boolean isLocked = "LOCKED".equalsIgnoreCase(targetUser.getStatus());
        boolean targetLockState = !isLocked;
        String actionText = targetLockState ? "KHÓA" : "MỞ KHÓA";

        firePropertyChange(PROP_LOCK_USER_CONFIRM, null, new LockUserConfirmation(
                targetUser.getId(),
                safeText(targetUser.getUsername()),
                targetLockState,
                actionText
        ));
    }

    public void confirmToggleLockUser(String userId, boolean targetLockState) {
        if (!examService.isConnected()) {
            return;
        }
        examService.setUserLocked(userId, targetLockState)
                .thenAccept(v -> {
                    firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                            "Thành công",
                            "Thao tác thành công!"
                    ));
                    loadUsers();
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi thực hiện: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    public void importUsersFromCsv(Path csvPath) {
        if (!examService.isConnected() || csvPath == null) {
            return;
        }

        List<UserDto> usersToImport = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String line;
            boolean firstLine = true;
            while ((line = br.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length >= 3) {
                    UserDto u = new UserDto();
                    u.setUsername(parts[0].trim());
                    u.setFullName(parts[1].trim());
                    u.setPassword(parts[2].trim());
                    if (parts.length >= 4) {
                        u.setEmail(parts[3].trim());
                    }
                    if (parts.length >= 5) {
                        try {
                            u.setRole(UserRole.valueOf(parts[4].trim().toUpperCase()));
                        } catch (Exception ex) {
                            u.setRole(UserRole.STUDENT);
                        }
                    } else {
                        u.setRole(UserRole.STUDENT);
                    }
                    if (parts.length >= 6) {
                        u.setClassName(parts[5].trim());
                    }
                    usersToImport.add(u);
                }
            }
        } catch (Exception ex) {
            firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                    "Lỗi",
                    "Lỗi đọc file CSV: " + ex.getMessage()
            ));
            return;
        }

        if (usersToImport.isEmpty()) {
            firePropertyChange(PROP_WARNING_MESSAGE, null, new DialogMessage(
                    "Thông báo",
                    "Không tìm thấy dữ liệu người dùng nào trong file!"
            ));
            return;
        }

        examService.importUsersBatch(usersToImport)
                .thenAccept(result -> {
                    loadUsers();
                    int imported = result != null ? result.getImportedCount() : 0;
                    int total = result != null ? result.getTotalRows() : usersToImport.size();
                    firePropertyChange(PROP_INFO_MESSAGE, null, new DialogMessage(
                            "Nhập CSV hoàn tất",
                            String.format("Nhập thành công %d / %d tài khoản!", imported, total)
                    ));
                })
                .exceptionally(ex -> {
                    firePropertyChange(PROP_ERROR_MESSAGE, null, new DialogMessage(
                            "Lỗi",
                            "Lỗi nhập file CSV: " + unwrapErrorMessage(ex)
                    ));
                    return null;
                });
    }

    // =========================================================================
    // Tab 3: System & Audit Logs
    // =========================================================================

    public void loadLogs(LogTypeFilter filter, String keyword) {
        this.logTypeFilter = filter != null ? filter : LogTypeFilter.ALL;
        this.logKeyword = keyword != null ? keyword.trim() : "";
        loadLogs();
    }

    public void loadLogs() {
        if (!examService.isConnected()) {
            return;
        }
        String logType = logTypeFilter.getApiValue();
        String kw = logKeyword.isEmpty() ? null : logKeyword;

        examService.queryLogs(logType, kw, null, null, 1, 100)
                .thenAccept(resp -> applyLogEntries(resp != null ? resp.getEntries() : null))
                .exceptionally(ex -> {
                    log.warn("Lỗi truy vấn nhật ký: {}", unwrapErrorMessage(ex));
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
    // Internal state updaters & helpers
    // =========================================================================

    private void applyConnectionState(boolean newConnected, String newTitle) {
        boolean oldConnected = this.connected;
        String oldTitle = this.windowTitle;

        this.connected = newConnected;
        this.windowTitle = newTitle;

        if (!Objects.equals(oldTitle, newTitle)) {
            firePropertyChange(PROP_WINDOW_TITLE, oldTitle, newTitle);
        }
        if (oldConnected != newConnected) {
            firePropertyChange(PROP_CONNECTED, oldConnected, newConnected);
        }
    }

    private void applyClusterStatus(Map<String, Object> data) {
        if (data == null) {
            return;
        }

        if (data.containsKey("algorithm")) {
            String algo = String.valueOf(data.get("algorithm"));
            AlgorithmOption opt = "ROUND_ROBIN".equalsIgnoreCase(algo)
                    ? AlgorithmOption.ROUND_ROBIN
                    : AlgorithmOption.WEIGHTED_LEAST_CONNECTIONS;

            String oldAlgoText = this.currentAlgorithmText;
            this.currentAlgorithmText = opt.getDisplayCardText();
            firePropertyChange(PROP_CURRENT_ALGORITHM_TEXT, oldAlgoText, this.currentAlgorithmText);

            AlgorithmOption oldOpt = this.selectedAlgorithm;
            this.selectedAlgorithm = opt;
            firePropertyChange(PROP_SELECTED_ALGORITHM, oldOpt, opt);
        }

        if (data.containsKey("activeSessions")) {
            String oldSessions = this.activeSessionsText;
            this.activeSessionsText = String.valueOf(data.get("activeSessions"));
            firePropertyChange(PROP_ACTIVE_SESSIONS_TEXT, oldSessions, this.activeSessionsText);
        }

        List<ServerNodeRow> rows = new ArrayList<>();
        Object serversObj = data.get("servers");
        if (serversObj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    String rawSt = String.valueOf(m.get("status"));
                    boolean isUp = "UP".equalsIgnoreCase(rawSt);
                    String statusText = isUp ? "Đang hoạt động" : "Ngừng hoạt động";
                    String endpoint = m.get("host") + ":" + m.get("port");

                    rows.add(new ServerNodeRow(
                            m.get("serverId"),
                            endpoint,
                            isUp,
                            statusText,
                            m.get("activeConnections"),
                            m.get("baseWeight"),
                            m.get("effectiveWeight"),
                            m.get("clockSkewMs"),
                            m.get("avgResponseTimeMs")
                    ));
                }
            }
        }

        List<ServerNodeRow> oldRows = this.serverRows;
        this.serverRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_SERVER_ROWS, oldRows, this.serverRows);
    }

    private void applyUserList(List<UserDto> users) {
        List<UserDto> raw = users != null ? new ArrayList<>(users) : Collections.emptyList();
        this.currentUsers = raw;
        this.selectedUserRowIndex = -1;

        List<UserRow> rows = new ArrayList<>(raw.size());
        for (UserDto u : raw) {
            String roleVN = "Sinh viên";
            if (u.getRole() == UserRole.LECTURER) {
                roleVN = "Giảng viên";
            } else if (u.getRole() == UserRole.ADMIN) {
                roleVN = "Quản trị viên";
            }

            String stVN = "LOCKED".equalsIgnoreCase(u.getStatus()) ? "Bị khóa" : "Đang hoạt động";

            rows.add(new UserRow(
                    u.getId(),
                    safeText(u.getUsername()),
                    safeText(u.getFullName()),
                    u.getEmail() != null ? u.getEmail() : "-",
                    roleVN,
                    u.getClassName() != null ? u.getClassName() : "-",
                    stVN,
                    u.getVersion() != null ? u.getVersion() : 1
            ));
        }

        List<UserRow> oldRows = this.userRows;
        this.userRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_USER_ROWS, oldRows, this.userRows);
    }

    private void applyLogEntries(List<LogEntryDto> entries) {
        List<LogRow> rows = new ArrayList<>();
        if (entries != null) {
            for (LogEntryDto l : entries) {
                String timeStr = l.getTimestamp() > 0
                        ? LOG_TIME_FORMATTER.format(Instant.ofEpochMilli(l.getTimestamp()))
                        : "-";
                rows.add(new LogRow(
                        timeStr,
                        safeText(l.getLogType()),
                        safeText(l.getId()),
                        l.getUserId() != null ? l.getUserId() : "-",
                        l.getAction() != null ? l.getAction() : "-",
                        l.getTargetServer() != null ? l.getTargetServer() : "-",
                        l.getStatus() != null ? l.getStatus() : "-",
                        l.getDetails() != null ? l.getDetails() : "-"
                ));
            }
        }

        List<LogRow> oldRows = this.logRows;
        this.logRows = Collections.unmodifiableList(rows);
        firePropertyChange(PROP_LOG_ROWS, oldRows, this.logRows);
    }

    private UserDto getSelectedUser() {
        if (selectedUserRowIndex < 0 || selectedUserRowIndex >= currentUsers.size()) {
            return null;
        }
        return currentUsers.get(selectedUserRowIndex);
    }

    private UserDto findUserById(String userId) {
        if (userId == null) {
            return getSelectedUser();
        }
        for (UserDto u : currentUsers) {
            if (userId.equals(u.getId())) {
                return u;
            }
        }
        return getSelectedUser();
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
