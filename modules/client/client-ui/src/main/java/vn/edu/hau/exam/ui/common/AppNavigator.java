package vn.edu.hau.exam.ui.common;

import vn.edu.hau.exam.client.service.ExamClient;
import vn.edu.hau.exam.client.repository.FileSubjectRepository;
import vn.edu.hau.exam.client.repository.SubjectRepository;
import vn.edu.hau.exam.common.dto.StartExamResponse;
import vn.edu.hau.exam.ui.view.LoginFrame;
import vn.edu.hau.exam.ui.view.AdminMainFrame;
import vn.edu.hau.exam.ui.view.LecturerMainFrame;
import vn.edu.hau.exam.ui.view.ExamTakingFrame;
import vn.edu.hau.exam.ui.view.StudentMainFrame;
import vn.edu.hau.exam.ui.viewmodel.AdminMainViewModel;
import vn.edu.hau.exam.ui.viewmodel.ExamTakingViewModel;
import vn.edu.hau.exam.ui.viewmodel.LecturerMainViewModel;
import vn.edu.hau.exam.ui.viewmodel.LoginViewModel;
import vn.edu.hau.exam.ui.viewmodel.StudentMainViewModel;

import javax.swing.*;

/**
 * Composition root and navigation coordinator for Swing frames and ViewModels.
 * Keeps Views decoupled from service construction and cross-screen routing.
 */
public class AppNavigator {

    private final ExamClient examClient;
    private LoginFrame loginFrame;
    private StudentMainFrame studentMainFrame;

    public AppNavigator(ExamClient examClient) {
        this.examClient = examClient;
    }

    public LoginFrame createAndShowLogin() {
        LoginViewModel loginViewModel = new LoginViewModel(examClient);
        loginFrame = new LoginFrame(loginViewModel, this::navigateAfterLogin);
        loginFrame.setVisible(true);
        return loginFrame;
    }

    public void navigateAfterLogin(String role) {
        if (role == null) {
            return;
        }
        switch (role.toUpperCase()) {
            case "STUDENT" -> openStudentPortal();
            case "LECTURER" -> openLecturerPortal();
            case "ADMIN" -> openAdminPortal();
            default -> {
                JOptionPane.showMessageDialog(loginFrame, "Vai trò không xác định: " + role, "Lỗi", JOptionPane.ERROR_MESSAGE);
                if (loginFrame != null) {
                    loginFrame.setVisible(true);
                }
            }
        }
    }

    private void openStudentPortal() {
        StudentMainViewModel studentViewModel = new StudentMainViewModel(examClient);
        studentMainFrame = new StudentMainFrame(
                studentViewModel,
                this::openExamTaking,
                this::showLoginAfterLogout
        );
        studentMainFrame.setVisible(true);
    }

    private void openExamTaking(StartExamResponse startResp) {
        ExamTakingViewModel takingViewModel = new ExamTakingViewModel(examClient, startResp);
        ExamTakingFrame takingFrame = new ExamTakingFrame(takingViewModel, this::returnToStudentPortal);
        takingFrame.setVisible(true);
        if (studentMainFrame != null) {
            studentMainFrame.setVisible(false);
        }
    }

    private void returnToStudentPortal() {
        if (studentMainFrame != null) {
            studentMainFrame.loadExams();
            studentMainFrame.setVisible(true);
        }
    }

    private void openLecturerPortal() {
        SubjectRepository subjectRepository = new FileSubjectRepository();
        LecturerMainViewModel lecturerViewModel = new LecturerMainViewModel(examClient, subjectRepository);
        LecturerMainFrame lecturerFrame = new LecturerMainFrame(lecturerViewModel, this::showLoginAfterLogout);
        lecturerFrame.setVisible(true);
    }

    private void openAdminPortal() {
        AdminMainViewModel adminViewModel = new AdminMainViewModel(examClient);
        AdminMainFrame adminFrame = new AdminMainFrame(adminViewModel, this::showLoginAfterLogout);
        adminFrame.setVisible(true);
    }

    private void showLoginAfterLogout() {
        studentMainFrame = null;
        if (loginFrame != null) {
            loginFrame.resetLoginForm();
        }
    }
}
