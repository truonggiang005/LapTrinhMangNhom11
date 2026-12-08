package vn.edu.hau.exam.ui.viewmodel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.edu.hau.exam.client.service.ExamClientException;
import vn.edu.hau.exam.common.dto.BatchUserResultDto;
import vn.edu.hau.exam.common.dto.LogEntryDto;
import vn.edu.hau.exam.common.dto.LogQueryResponse;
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

class AdminMainViewModelTest {

    private FakeExamService fakeService;
    private AdminMainViewModel viewModel;
    private List<PropertyChangeEvent> events;

    @BeforeEach
    void setUp() {
        fakeService = new FakeExamService();
        fakeService.connected = true;
        fakeService.currentUsername = "admin";
        fakeService.currentFullName = "Quản Trị Hệ Thống";

        viewModel = new AdminMainViewModel(fakeService);
        events = new ArrayList<>();
        viewModel.addPropertyChangeListener(events::add);
    }

    @Test
    void initialStateExposesTitleUserInfoAndRegistersListener() {
        assertEquals("Cổng Quản Trị Hệ Thống - Quản Trị Viên: Quản Trị Hệ Thống", viewModel.getWindowTitle());
        assertEquals("Quản trị viên: Quản Trị Hệ Thống (admin) | Hệ thống thi trực tuyến đa máy chủ",
                viewModel.getUserInfoText());
        assertTrue(viewModel.isConnected());
        assertEquals(1, fakeService.listeners.size());
    }

    @Test
    void clusterRefreshAndAlgorithmUpdateWorkAsExpected() {
        Map<String, Object> serverNode = Map.of(
                "serverId", "SERVER_1",
                "host", "127.0.0.1",
                "port", 9001,
                "status", "UP",
                "activeConnections", 12,
                "baseWeight", 3,
                "effectiveWeight", 3,
                "clockSkewMs", 2,
                "avgResponseTimeMs", 15
        );
        fakeService.adminStatusFuture = CompletableFuture.completedFuture(Map.of(
                "algorithm", "WEIGHTED_LEAST_CONNECTIONS",
                "activeSessions", 18,
                "servers", List.of(serverNode)
        ));

        viewModel.refreshClusterStatus();

        assertEquals("Ít kết nối nhất", viewModel.getCurrentAlgorithmText());
        assertEquals(AdminMainViewModel.AlgorithmOption.WEIGHTED_LEAST_CONNECTIONS, viewModel.getSelectedAlgorithm());
        assertEquals("18", viewModel.getActiveSessionsText());
        assertEquals(1, viewModel.getServerRows().size());
        AdminMainViewModel.ServerNodeRow row = viewModel.getServerRows().get(0);
        assertEquals("SERVER_1", row.serverId());
        assertEquals("127.0.0.1:9001", row.endpoint());
        assertTrue(row.up());
        assertEquals("Đang hoạt động", row.statusText());

        Map<String, Object> downNode = Map.of(
                "serverId", 2,
                "host", "127.0.0.1",
                "port", 9002,
                "status", "DOWN",
                "activeConnections", 0,
                "baseWeight", 2,
                "effectiveWeight", 0.0,
                "clockSkewMs", 0,
                "avgResponseTimeMs", 0.0
        );
        Map<String, Object> unknownNode = Map.of(
                "serverId", 3,
                "host", "127.0.0.1",
                "port", 9003,
                "status", "UNKNOWN",
                "activeConnections", 0,
                "baseWeight", 2,
                "effectiveWeight", 2.0,
                "clockSkewMs", 0,
                "avgResponseTimeMs", 0.0
        );
        fakeService.adminStatusFuture = CompletableFuture.completedFuture(Map.of(
                "algorithm", "WEIGHTED_LEAST_CONNECTIONS",
                "activeSessions", 1,
                "servers", List.of(serverNode, downNode, unknownNode)
        ));
        viewModel.refreshClusterStatus();
        assertEquals(3, viewModel.getServerRows().size());
        assertTrue(viewModel.getServerRows().get(0).up());
        assertEquals("Đang hoạt động", viewModel.getServerRows().get(0).statusText());
        assertFalse(viewModel.getServerRows().get(1).up());
        assertEquals("Ngừng hoạt động", viewModel.getServerRows().get(1).statusText());
        assertFalse(viewModel.getServerRows().get(2).up());
        assertEquals("Ngừng hoạt động", viewModel.getServerRows().get(2).statusText());

        viewModel.applyAlgorithm(AdminMainViewModel.AlgorithmOption.ROUND_ROBIN);
        assertEquals("ROUND_ROBIN", fakeService.lastAppliedAlgorithm);
        assertEquals(3, fakeService.adminStatusCalls);

        AdminMainViewModel.DialogMessage info = findLastValue(
                AdminMainViewModel.PROP_INFO_MESSAGE, AdminMainViewModel.DialogMessage.class);
        assertNotNull(info);
        assertEquals("Thành công", info.title());
    }

    @Test
    void createUserValidatesRequiredFieldsAndReloadsOnSuccess() {
        viewModel.createUser("sv_02", "", "Nguyễn B", "", AdminMainViewModel.UserRoleOption.STUDENT, "CNTT-01");
        assertNull(fakeService.lastCreatedUser);
        AdminMainViewModel.DialogMessage warn = findLastValue(
                AdminMainViewModel.PROP_USER_DIALOG_WARNING, AdminMainViewModel.DialogMessage.class);
        assertNotNull(warn);
        assertEquals("Thiếu thông tin", warn.title());

        viewModel.createUser(" sv_02 ", " 123456 ", " Nguyễn B ", " b@hau.edu.vn ",
                AdminMainViewModel.UserRoleOption.LECTURER, " KTPM ");
        assertNotNull(fakeService.lastCreatedUser);
        assertEquals("sv_02", fakeService.lastCreatedUser.getUsername());
        assertEquals(UserRole.LECTURER, fakeService.lastCreatedUser.getRole());
        assertEquals(1, fakeService.listUsersCalls);

        AdminMainViewModel.DialogMessage success = findLastValue(
                AdminMainViewModel.PROP_USER_DIALOG_SUCCESS, AdminMainViewModel.DialogMessage.class);
        assertNotNull(success);
        assertTrue(success.message().contains("sv_02"));
    }

    @Test
    void editResetPasswordAndLockUserFlowsValidateSelectionAndInvokeService() {
        viewModel.requestEditUser();
        AdminMainViewModel.DialogMessage noSel = findLastValue(
                AdminMainViewModel.PROP_WARNING_MESSAGE, AdminMainViewModel.DialogMessage.class);
        assertNotNull(noSel);
        assertTrue(noSel.message().contains("sửa"));

        UserDto existing = new UserDto("u-1", "sv_01", "Trần A", null, UserRole.STUDENT, "CNTT-01", "ACTIVE", 2);
        fakeService.listUsersFuture = CompletableFuture.completedFuture(new UserListResponse(List.of(existing), 1, 1, 100));
        viewModel.loadUsers(AdminMainViewModel.RoleFilter.STUDENT, " sv ");
        assertEquals("STUDENT", fakeService.lastListUsersRole);
        assertEquals("sv", fakeService.lastListUsersKeyword);
        assertEquals(1, viewModel.getUserRows().size());
        assertEquals("Đang hoạt động", viewModel.getUserRows().get(0).statusLabel());

        viewModel.selectUserRow(0);
        viewModel.requestEditUser();
        AdminMainViewModel.UserEditFormData editData = findLastValue(
                AdminMainViewModel.PROP_OPEN_EDIT_USER_DIALOG, AdminMainViewModel.UserEditFormData.class);
        assertNotNull(editData);
        assertEquals("sv_01", editData.username());

        viewModel.updateUser("u-1", "Trần A Mới", "new@hau.edu.vn", AdminMainViewModel.UserRoleOption.ADMIN, "");
        assertNotNull(fakeService.lastUpdatedUser);
        assertEquals("Trần A Mới", fakeService.lastUpdatedUser.getFullName());
        assertEquals(UserRole.ADMIN, fakeService.lastUpdatedUser.getRole());
        assertEquals(2, fakeService.lastUpdatedUser.getVersion());

        viewModel.selectUserRow(0);
        viewModel.requestResetPassword();
        AdminMainViewModel.ResetPasswordPrompt pwdPrompt = findLastValue(
                AdminMainViewModel.PROP_RESET_PASSWORD_PROMPT, AdminMainViewModel.ResetPasswordPrompt.class);
        assertNotNull(pwdPrompt);
        assertEquals("123456", pwdPrompt.defaultPassword());

        viewModel.confirmResetPassword("u-1", "sv_01", "  newpass  ");
        assertEquals("u-1", fakeService.lastResetUserId);
        assertEquals("newpass", fakeService.lastResetPassword);

        viewModel.selectUserRow(0);
        viewModel.requestToggleLockUser();
        AdminMainViewModel.LockUserConfirmation lockConfirm = findLastValue(
                AdminMainViewModel.PROP_LOCK_USER_CONFIRM, AdminMainViewModel.LockUserConfirmation.class);
        assertNotNull(lockConfirm);
        assertTrue(lockConfirm.targetLocked());
        assertEquals("KHÓA", lockConfirm.actionText());

        viewModel.confirmToggleLockUser("u-1", true);
        assertEquals("u-1", fakeService.lastLockedUserId);
        assertEquals(Boolean.TRUE, fakeService.lastLockedState);
    }

    @Test
    void importUsersFromCsvParsesValidRowsHandlesEmptyAndBatchErrors(@TempDir Path tempDir) throws Exception {
        Path emptyCsv = tempDir.resolve("empty.csv");
        Files.writeString(emptyCsv, "username,fullName,password\n", StandardCharsets.UTF_8);

        viewModel.importUsersFromCsv(emptyCsv);
        assertNull(fakeService.lastImportedUsers);
        AdminMainViewModel.DialogMessage emptyWarn = findLastValue(
                AdminMainViewModel.PROP_WARNING_MESSAGE, AdminMainViewModel.DialogMessage.class);
        assertNotNull(emptyWarn);
        assertTrue(emptyWarn.message().contains("Không tìm thấy"));

        Path validCsv = tempDir.resolve("users.csv");
        Files.writeString(validCsv,
                "username,fullName,password,email,role,className\n"
                        + "sv10,Lê C,pass1,c@hau.edu.vn,STUDENT,CNTT-02\n"
                        + "gv10,Phạm D,pass2,d@hau.edu.vn,INVALID_ROLE,KHOA\n",
                StandardCharsets.UTF_8);

        fakeService.importUsersBatchFuture = CompletableFuture.completedFuture(
                new BatchUserResultDto(2, 2, 0, List.of()));

        viewModel.importUsersFromCsv(validCsv);
        assertNotNull(fakeService.lastImportedUsers);
        assertEquals(2, fakeService.lastImportedUsers.size());
        assertEquals(UserRole.STUDENT, fakeService.lastImportedUsers.get(1).getRole());
        AdminMainViewModel.DialogMessage importedInfo = findLastValue(
                AdminMainViewModel.PROP_INFO_MESSAGE, AdminMainViewModel.DialogMessage.class);
        assertNotNull(importedInfo);
        assertTrue(importedInfo.message().contains("2 / 2"));

        CompletableFuture<BatchUserResultDto> failed = new CompletableFuture<>();
        failed.completeExceptionally(new ExamClientException(400, "Trùng username"));
        fakeService.importUsersBatchFuture = failed;

        viewModel.importUsersFromCsv(validCsv);
        AdminMainViewModel.DialogMessage batchErr = findLastValue(
                AdminMainViewModel.PROP_ERROR_MESSAGE, AdminMainViewModel.DialogMessage.class);
        assertNotNull(batchErr);
        assertTrue(batchErr.message().contains("Trùng username"));
    }

    @Test
    void queryLogsMapsEntriesConnectionReconnectRefreshesAndLogoutDisconnects() {
        LogEntryDto entry = new LogEntryDto(0L, "DISTRIBUTION", "REQ-1", null, "LOGIN", "SERVER_1", "OK", null);
        fakeService.queryLogsFuture = CompletableFuture.completedFuture(
                new LogQueryResponse("DISTRIBUTION", 1, 1, 100, List.of(entry)));

        viewModel.loadLogs(AdminMainViewModel.LogTypeFilter.DISTRIBUTION, " LOGIN ");
        assertEquals("DISTRIBUTION", fakeService.lastQueryLogType);
        assertEquals("LOGIN", fakeService.lastQueryLogKeyword);
        assertEquals(1, viewModel.getLogRows().size());
        assertEquals("REQ-1", viewModel.getLogRows().get(0).id());
        assertEquals("-", viewModel.getLogRows().get(0).userId());

        fakeService.simulateDisconnected("drop");
        assertFalse(viewModel.isConnected());
        assertEquals("[MẤT KẾT NỐI] Cổng Quản Trị Hệ Thống - Quản Trị Viên: Quản Trị Hệ Thống",
                viewModel.getWindowTitle());

        int prevStatusCalls = fakeService.adminStatusCalls;
        int prevUserCalls = fakeService.listUsersCalls;
        int prevLogCalls = fakeService.queryLogsCalls;
        fakeService.simulateConnected("localhost", 9000);
        assertTrue(viewModel.isConnected());
        assertEquals(prevStatusCalls + 1, fakeService.adminStatusCalls);
        assertEquals(prevUserCalls + 1, fakeService.listUsersCalls);
        assertEquals(prevLogCalls + 1, fakeService.queryLogsCalls);

        viewModel.logout();
        assertTrue(fakeService.listeners.isEmpty());
        assertEquals(1, fakeService.disconnectCalls);
        assertEquals(Boolean.TRUE, findLastValue(AdminMainViewModel.PROP_LOGGED_OUT, Boolean.class));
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
