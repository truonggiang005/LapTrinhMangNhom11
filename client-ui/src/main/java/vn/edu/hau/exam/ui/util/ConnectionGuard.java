package vn.edu.hau.exam.ui.util;

import vn.edu.hau.exam.client.ExamClient;
import vn.edu.hau.exam.client.event.ExamClientAdapter;

import javax.swing.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Guards a Swing frame against network disconnection by disabling server-dependent
 * controls, marking the frame title with "[MẤT KẾT NỐI]", and reloading on reconnect.
 */
public class ConnectionGuard extends ExamClientAdapter {

    private static final String DISCONNECTED_PREFIX = "[MẤT KẾT NỐI] ";

    private final JFrame frame;
    private final ExamClient client;
    private final String baseTitle;
    private final List<JComponent> serverControls;
    private final Consumer<Boolean> onStateChanged;
    private final Runnable onReconnected;
    private volatile boolean detached = false;

    private ConnectionGuard(JFrame frame, ExamClient client, String baseTitle,
                            List<JComponent> serverControls,
                            Consumer<Boolean> onStateChanged,
                            Runnable onReconnected) {
        this.frame = frame;
        this.client = client;
        this.baseTitle = baseTitle;
        this.serverControls = serverControls;
        this.onStateChanged = onStateChanged;
        this.onReconnected = onReconnected;
    }

    /**
     * Attaches a ConnectionGuard to client and applies the initial connection state.
     */
    public static ConnectionGuard attach(JFrame frame, ExamClient client, String baseTitle,
                                         List<JComponent> serverControls,
                                         Consumer<Boolean> onStateChanged,
                                         Runnable onReconnected) {
        ConnectionGuard guard = new ConnectionGuard(frame, client, baseTitle, serverControls, onStateChanged, onReconnected);
        client.addListener(guard);
        guard.applyConnectedState(client.isConnected(), null);
        return guard;
    }

    public void detach() {
        detached = true;
        client.removeListener(this);
    }

    @Override
    public void onDisconnected(String reason) {
        SwingUtilities.invokeLater(() -> {
            if (!detached) {
                applyConnectedState(false, DISCONNECTED_PREFIX + baseTitle);
            }
        });
    }

    @Override
    public void onReconnecting(int attemptCount, int delaySeconds) {
        String title = String.format("%s(Thử lại #%d sau %ds) %s",
                DISCONNECTED_PREFIX, attemptCount, delaySeconds, baseTitle);
        SwingUtilities.invokeLater(() -> {
            if (!detached) {
                applyConnectedState(false, title);
            }
        });
    }

    @Override
    public void onConnected(String host, int port) {
        SwingUtilities.invokeLater(() -> {
            if (!detached) {
                applyConnectedState(true, baseTitle);
                if (onReconnected != null) {
                    onReconnected.run();
                }
            }
        });
    }

    private void applyConnectedState(boolean connected, String overrideTitle) {
        frame.setTitle(overrideTitle != null ? overrideTitle : (connected ? baseTitle : DISCONNECTED_PREFIX + baseTitle));
        for (JComponent comp : serverControls) {
            if (comp != null) {
                comp.setEnabled(connected);
            }
        }
        if (onStateChanged != null) {
            onStateChanged.accept(connected);
        }
    }
}
