package vn.edu.hau.exam.ui.view;

import com.formdev.flatlaf.FlatClientProperties;
import vn.edu.hau.exam.ui.common.UITheme;
import vn.edu.hau.exam.ui.viewmodel.LoginViewModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.beans.PropertyChangeEvent;
import java.util.function.Consumer;

/**
 * Giao diện Đăng nhập (View thuần túy theo mẫu MVVM).
 * Chỉ dựng UI Swing, lắng nghe thay đổi trạng thái từ {@link LoginViewModel}
 * và chuyển thao tác người dùng sang ViewModel.
 */
public class LoginFrame extends JFrame {

    private final LoginViewModel viewModel;
    private final Consumer<String> onAuthenticated;

    private JTextField hostField;
    private JTextField portField;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JLabel statusLabel;
    private JButton loginButton;
    private JProgressBar progressBar;

    public LoginFrame(LoginViewModel viewModel, Consumer<String> onAuthenticated) {
        this.viewModel = viewModel;
        this.onAuthenticated = onAuthenticated;
        initUI();
        bindViewModel();
    }

    private void initUI() {
        setTitle("Hệ Thống Thi Trắc Nghiệm Trực Tuyến Đa Máy Chủ");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 570);
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(UITheme.BG_COLOR);

        JPanel mainPanel = new JPanel(new BorderLayout(0, 16));
        mainPanel.setBackground(UITheme.BG_COLOR);
        mainPanel.setBorder(new EmptyBorder(28, 36, 28, 36));

        // Header Panel
        JPanel headerPanel = new JPanel(new GridLayout(2, 1, 0, 4));
        headerPanel.setBackground(UITheme.BG_COLOR);

        JLabel titleLabel = new JLabel("ĐĂNG NHẬP HỆ THỐNG", SwingConstants.CENTER);
        titleLabel.setFont(UITheme.FONT_TITLE);
        titleLabel.setForeground(UITheme.PRIMARY_COLOR);

        JLabel subTitleLabel = new JLabel("Hệ Thống Phân Tán Đa Máy Chủ - Nhóm 11", SwingConstants.CENTER);
        subTitleLabel.setFont(UITheme.FONT_BODY);
        subTitleLabel.setForeground(UITheme.TEXT_SECONDARY);

        headerPanel.add(titleLabel);
        headerPanel.add(subTitleLabel);
        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // Center Form Card
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        int row = 0;

        // Server Host & Port
        gbc.gridx = 0; gbc.gridy = row++;
        JLabel serverLabel = new JLabel("Địa chỉ máy chủ & Cổng:");
        serverLabel.setFont(UITheme.FONT_BOLD);
        card.add(serverLabel, gbc);

        JPanel serverPanel = new JPanel(new BorderLayout(8, 0));
        serverPanel.setBackground(Color.WHITE);
        hostField = new JTextField("localhost");
        hostField.setFont(UITheme.FONT_BODY);
        hostField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Địa chỉ máy chủ");

        portField = new JTextField("9000", 5);
        portField.setFont(UITheme.FONT_BODY);
        portField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Cổng");
        portField.setToolTipText("9000: Load Balancer | 9001-9004: Kết nối trực tiếp Server 1-4");

        serverPanel.add(hostField, BorderLayout.CENTER);
        serverPanel.add(portField, BorderLayout.EAST);

        gbc.gridy = row++;
        card.add(serverPanel, gbc);

        // Username
        gbc.gridy = row++;
        JLabel userLabel = new JLabel("Tên đăng nhập / Mã tài khoản:");
        userLabel.setFont(UITheme.FONT_BOLD);
        card.add(userLabel, gbc);

        gbc.gridy = row++;
        usernameField = new JTextField("sv_01");
        usernameField.setFont(UITheme.FONT_BODY);
        usernameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nhập tên đăng nhập...");
        card.add(usernameField, gbc);

        // Password
        gbc.gridy = row++;
        JLabel passLabel = new JLabel("Mật khẩu:");
        passLabel.setFont(UITheme.FONT_BOLD);
        card.add(passLabel, gbc);

        gbc.gridy = row++;
        passwordField = new JPasswordField("123456");
        passwordField.setFont(UITheme.FONT_BODY);
        passwordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nhập mật khẩu...");
        card.add(passwordField, gbc);

        // Quick Role Hints
        gbc.gridy = row++;
        JLabel hintLabel = new JLabel("Gợi ý: sv_01 / gv_01 / admin (mật khẩu: 123456)");
        hintLabel.setFont(UITheme.FONT_SMALL);
        hintLabel.setForeground(UITheme.TEXT_SECONDARY);
        card.add(hintLabel, gbc);

        // Status Label & Progress Bar
        gbc.gridy = row++;
        statusLabel = new JLabel(viewModel.getStatusMessage(), SwingConstants.CENTER);
        statusLabel.setFont(UITheme.FONT_SMALL);
        statusLabel.setForeground(UITheme.TEXT_SECONDARY);
        card.add(statusLabel, gbc);

        gbc.gridy = row++;
        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        card.add(progressBar, gbc);

        // Login Button
        gbc.gridy = row++;
        gbc.insets = new Insets(12, 4, 4, 4);
        loginButton = UITheme.createPrimaryButton("ĐĂNG NHẬP");
        loginButton.setPreferredSize(new Dimension(0, 40));
        loginButton.addActionListener(e -> onLoginSubmitted());
        card.add(loginButton, gbc);

        // Enter key shortcut
        getRootPane().setDefaultButton(loginButton);

        mainPanel.add(card, BorderLayout.CENTER);

        // Footer note
        JLabel footerLabel = new JLabel("Mô hình phân tán 4 máy chủ - LB: 9000 | Trực tiếp: 9001-9004 - Nhóm 11", SwingConstants.CENTER);
        footerLabel.setFont(UITheme.FONT_SMALL);
        footerLabel.setForeground(UITheme.TEXT_SECONDARY);
        mainPanel.add(footerLabel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    private void bindViewModel() {
        viewModel.addPropertyChangeListener(evt -> SwingUtilities.invokeLater(() -> onViewModelChanged(evt)));
    }

    private void onLoginSubmitted() {
        viewModel.login(
                hostField.getText(),
                portField.getText(),
                usernameField.getText(),
                new String(passwordField.getPassword())
        );
    }

    private void onViewModelChanged(PropertyChangeEvent evt) {
        switch (evt.getPropertyName()) {
            case LoginViewModel.PROP_LOADING -> {
                boolean loading = Boolean.TRUE.equals(evt.getNewValue());
                applyLoadingState(loading);
            }
            case LoginViewModel.PROP_STATUS_MESSAGE ->
                    statusLabel.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LoginViewModel.PROP_PASSWORD ->
                    passwordField.setText(evt.getNewValue() != null ? evt.getNewValue().toString() : "");
            case LoginViewModel.PROP_VALIDATION_WARNING -> {
                if (evt.getNewValue() instanceof LoginViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.WARNING_MESSAGE);
                }
            }
            case LoginViewModel.PROP_LOGIN_ERROR -> {
                if (evt.getNewValue() instanceof LoginViewModel.DialogMessage msg) {
                    JOptionPane.showMessageDialog(this, msg.message(), msg.title(), JOptionPane.ERROR_MESSAGE);
                }
            }
            case LoginViewModel.PROP_AUTHENTICATED_ROLE -> {
                String role = (String) evt.getNewValue();
                this.setVisible(false);
                if (onAuthenticated != null) {
                    onAuthenticated.accept(role);
                }
            }
            default -> {
            }
        }
    }

    private void applyLoadingState(boolean loading) {
        progressBar.setVisible(loading);
        loginButton.setEnabled(!loading);
        hostField.setEnabled(!loading);
        portField.setEnabled(!loading);
        usernameField.setEnabled(!loading);
        passwordField.setEnabled(!loading);
        statusLabel.setForeground(loading ? UITheme.PRIMARY_COLOR : UITheme.TEXT_SECONDARY);
    }

    public void resetLoginForm() {
        viewModel.resetForm();
        setVisible(true);
    }
}
