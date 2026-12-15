package vn.edu.hau.exam.lite.client;

import com.intellij.uiDesigner.core.GridConstraints;
import com.intellij.uiDesigner.core.GridLayoutManager;
import com.intellij.uiDesigner.core.Spacer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;
import vn.edu.hau.exam.lite.common.Message;

/** Màn hình đăng nhập hỗ trợ tài khoản Giáo viên và Sinh viên (gắn với LoginPanel.form). */
public class LoginPanel extends JPanel {
    private final SwingClient app;
    private JPanel rootPanel;
    private JPanel cardPanel;
    private JLabel lblTitle;
    private JLabel lblSub;
    private JTextField username;
    private JPasswordField password;
    private JButton btnLogin;
    private JButton fillGv;
    private JButton fillSv;
    private JLabel lblHint;

    public LoginPanel(SwingClient app) {
        this.app = app;
        $$$setupUI$$$();
        setLayout(new BorderLayout());
        add(rootPanel, BorderLayout.CENTER);

        btnLogin.addActionListener(e -> submit());
        username.addActionListener(e -> submit());
        password.addActionListener(e -> submit());
        fillGv.addActionListener(e -> fillDemo("gv1"));
        fillSv.addActionListener(e -> fillDemo("sv1"));
    }

    public void reset() {
        password.setText("");
        btnLogin.setEnabled(true);
        username.requestFocusInWindow();
    }

    private void fillDemo(String user) {
        username.setText(user);
        password.setText("123456");
    }

    private void submit() {
        String u = username.getText().trim();
        String p = new String(password.getPassword());
        if (u.isEmpty() || p.isEmpty()) {
            app.showWarn("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.");
            return;
        }
        btnLogin.setEnabled(false);
        Message req = Message.request("LOGIN");
        req.username = u;
        req.password = p;
        app.send(req,
                r -> app.onLoginSuccess(r.user, r.token),
                () -> btnLogin.setEnabled(true));
    }

    // IntelliJ IDEA GUI Designer
    // >>> IMPORTANT!! <<<
    // DO NOT EDIT OR ADD ANY CODE HERE!
    private void $$$setupUI$$$() {
        rootPanel = new JPanel();
        rootPanel.setLayout(new GridLayoutManager(3, 3, new Insets(16, 16, 16, 16), -1, -1));
        rootPanel.setBackground(new Color(-722694));
        final Spacer spacer1 = new Spacer();
        rootPanel.add(spacer1, new GridConstraints(0, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer2 = new Spacer();
        rootPanel.add(spacer2, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer3 = new Spacer();
        rootPanel.add(spacer3, new GridConstraints(1, 0, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        final Spacer spacer4 = new Spacer();
        rootPanel.add(spacer4, new GridConstraints(1, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        cardPanel = new JPanel();
        cardPanel.setLayout(new GridLayoutManager(7, 2, new Insets(24, 28, 24, 28), 8, 10));
        cardPanel.setBackground(new Color(-1));
        cardPanel.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(-2630168)), null, TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION, null, null));
        rootPanel.add(cardPanel, new GridConstraints(1, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        lblTitle = new JLabel();
        lblTitle.setFont(new Font(lblTitle.getFont().getName(), Font.BOLD, 16));
        lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
        lblTitle.setText("ĐĂNG NHẬP HỆ THỐNG THI TRẮC NGHIỆM");
        cardPanel.add(lblTitle, new GridConstraints(0, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        lblSub = new JLabel();
        lblSub.setForeground(new Color(-10195331));
        lblSub.setHorizontalAlignment(SwingConstants.CENTER);
        lblSub.setText("Phân quyền Giáo viên & Sinh viên (Load Balancer TCP)");
        cardPanel.add(lblSub, new GridConstraints(1, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JLabel label1 = new JLabel();
        label1.setText("Tên đăng nhập:");
        cardPanel.add(label1, new GridConstraints(2, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        username = new JTextField();
        username.setColumns(20);
        cardPanel.add(username, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(220, -1), null, 0, false));
        final JLabel label2 = new JLabel();
        label2.setText("Mật khẩu:");
        cardPanel.add(label2, new GridConstraints(3, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        password = new JPasswordField();
        password.setColumns(20);
        cardPanel.add(password, new GridConstraints(3, 1, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(220, -1), null, 0, false));
        btnLogin = new JButton();
        btnLogin.setFont(new Font(btnLogin.getFont().getName(), Font.BOLD, btnLogin.getFont().getSize()));
        btnLogin.setText("Đăng nhập");
        cardPanel.add(btnLogin, new GridConstraints(4, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JPanel panel1 = new JPanel();
        panel1.setLayout(new FlowLayout(FlowLayout.CENTER, 8, 2));
        panel1.setOpaque(false);
        cardPanel.add(panel1, new GridConstraints(5, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        fillGv = new JButton();
        fillGv.setText("Điền nhanh GV (gv1)");
        panel1.add(fillGv);
        fillSv = new JButton();
        fillSv.setText("Điền nhanh SV (sv1)");
        panel1.add(fillSv);
        lblHint = new JLabel();
        lblHint.setForeground(new Color(-11182226));
        lblHint.setHorizontalAlignment(SwingConstants.CENTER);
        lblHint.setText("<html><center>Tài khoản mẫu (mật khẩu <b>123456</b>):<br>Giáo viên: <b>gv1</b> &nbsp;|&nbsp; Sinh viên: <b>sv1</b>, <b>sv2</b></center></html>");
        cardPanel.add(lblHint, new GridConstraints(6, 0, 1, 2, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
    }

    public JComponent $$$getRootComponent$$$() {
        return rootPanel;
    }
}
