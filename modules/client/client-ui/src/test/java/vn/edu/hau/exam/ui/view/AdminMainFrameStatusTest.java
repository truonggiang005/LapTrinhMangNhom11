package vn.edu.hau.exam.ui.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdminMainFrameStatusTest {

    @Test
    void activeStatusMatcherNeverTreatsStoppedServerAsActive() {
        assertTrue(AdminMainFrame.isActiveStatusText("Đang hoạt động"));
        assertTrue(AdminMainFrame.isActiveStatusText("● Đang hoạt động"));
        assertTrue(AdminMainFrame.isActiveStatusText("UP"));

        assertFalse(AdminMainFrame.isActiveStatusText("Ngừng hoạt động"));
        assertFalse(AdminMainFrame.isActiveStatusText("● Ngừng hoạt động"));
        assertFalse(AdminMainFrame.isActiveStatusText("DOWN"));
        assertFalse(AdminMainFrame.isActiveStatusText("UNKNOWN"));
        assertFalse(AdminMainFrame.isActiveStatusText(""));
        assertFalse(AdminMainFrame.isActiveStatusText(null));
    }
}
