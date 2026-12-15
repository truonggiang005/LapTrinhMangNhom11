package vn.edu.hau.exam.lite.client;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.Message;
import vn.edu.hau.exam.lite.common.Question;

/** Giao diện Giáo viên (gắn với TeacherPanel.form): Tab 1 CRUD câu hỏi, Tab 2 xem điểm sinh viên. */
public class TeacherPanel extends JPanel {
    private final SwingClient app;
    private JPanel rootPanel;
    private JTabbedPane tabs;
    private JTable qTable;
    private JButton btnAdd;
    private JButton btnEdit;
    private JButton btnDel;
    private JButton btnRefreshQ;
    private JTable aTable;
    private JButton btnViewAttempt;
    private JButton btnRefreshA;

    private final DefaultTableModel qModel = new DefaultTableModel(
            new String[]{"STT", "Nội dung câu hỏi", "A", "B", "C", "D", "Đúng"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private List<Question> questions = new ArrayList<>();

    private final DefaultTableModel aModel = new DefaultTableModel(
            new String[]{"STT", "Tài khoản", "Họ tên sinh viên", "Điểm (10)", "Đúng", "Thời gian", "Thời điểm nộp"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private List<Attempt> attempts = new ArrayList<>();

    public TeacherPanel(SwingClient app) {
        this.app = app;
        $$$setupUI$$$();
        setLayout(new BorderLayout());
        add(rootPanel, BorderLayout.CENTER);

        qTable.setModel(qModel);
        qTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        qTable.setRowHeight(24);
        qTable.getColumnModel().getColumn(0).setMaxWidth(50);
        qTable.getColumnModel().getColumn(6).setMaxWidth(60);
        qTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    edit();
                }
            }
        });

        aTable.setModel(aModel);
        aTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        aTable.setRowHeight(24);
        aTable.getColumnModel().getColumn(0).setMaxWidth(50);
        aTable.getColumnModel().getColumn(3).setMaxWidth(85);
        aTable.getColumnModel().getColumn(4).setMaxWidth(80);
        aTable.getColumnModel().getColumn(5).setMaxWidth(90);
        aTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewAttemptDetail();
                }
            }
        });

        btnAdd.addActionListener(e -> add());
        btnEdit.addActionListener(e -> edit());
        btnDel.addActionListener(e -> delete());
        btnRefreshQ.addActionListener(e -> reloadQuestions());
        btnViewAttempt.addActionListener(e -> viewAttemptDetail());
        btnRefreshA.addActionListener(e -> reloadAttempts());
        tabs.addChangeListener(e -> reloadCurrent());
    }

    public void loadInitial() {
        tabs.setSelectedIndex(0);
        reloadQuestions();
    }

    public void reloadCurrent() {
        if (tabs.getSelectedIndex() == 1) {
            reloadAttempts();
        } else {
            reloadQuestions();
        }
    }

    private void reloadQuestions() {
        app.send(Message.request("LIST"), r -> {
            questions = r.questions == null ? new ArrayList<>() : r.questions;
            qModel.setRowCount(0);
            int i = 1;
            for (Question q : questions) {
                qModel.addRow(new Object[]{i++, q.content, q.optionA, q.optionB, q.optionC, q.optionD, q.correct});
            }
        });
    }

    private void reloadAttempts() {
        app.send(Message.request("ALL_ATTEMPTS"), r -> {
            attempts = r.attempts == null ? new ArrayList<>() : r.attempts;
            aModel.setRowCount(0);
            int i = 1;
            for (Attempt a : attempts) {
                aModel.addRow(new Object[]{
                        i++,
                        a.username,
                        a.fullName,
                        String.format("%.2f", a.score),
                        a.correctCount + "/" + a.totalCount,
                        AttemptViewHelper.formatDuration(a.durationSec),
                        AttemptViewHelper.formatTime(a.submittedAt)
                });
            }
        });
    }

    private void viewAttemptDetail() {
        int row = aTable.getSelectedRow();
        if (row < 0) {
            app.showWarn("Hãy chọn 1 bài nộp trong bảng trước.");
            return;
        }
        AttemptViewHelper.showDetailDialog(this, attempts.get(row));
    }

    private void add() {
        Question q = showForm("Thêm câu hỏi", null);
        if (q != null) {
            Message m = Message.request("ADD");
            m.question = q;
            app.send(m, r -> reloadQuestions());
        }
    }

    private void edit() {
        Question old = selectedQuestion();
        if (old == null) {
            return;
        }
        Question q = showForm("Sửa câu hỏi", old);
        if (q != null) {
            q.id = old.id;
            Message m = Message.request("UPDATE");
            m.question = q;
            app.send(m, r -> reloadQuestions());
        }
    }

    private void delete() {
        Question q = selectedQuestion();
        if (q == null) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Xóa câu hỏi này?\n" + q.content, "Xác nhận",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            Message m = Message.request("DELETE");
            m.id = q.id;
            app.send(m, r -> reloadQuestions());
        }
    }

    private Question selectedQuestion() {
        int i = qTable.getSelectedRow();
        if (i < 0) {
            app.showWarn("Hãy chọn 1 câu hỏi trong bảng trước.");
            return null;
        }
        return questions.get(i);
    }

    private Question showForm(String title, Question old) {
        JTextArea content = new JTextArea(old == null ? "" : old.content, 3, 30);
        content.setLineWrap(true);
        content.setWrapStyleWord(true);
        JTextField a = new JTextField(old == null ? "" : old.optionA);
        JTextField b = new JTextField(old == null ? "" : old.optionB);
        JTextField c = new JTextField(old == null ? "" : old.optionC);
        JTextField d = new JTextField(old == null ? "" : old.optionD);
        JComboBox<String> correct = new JComboBox<>(new String[]{"A", "B", "C", "D"});
        if (old != null) {
            correct.setSelectedItem(old.correct);
        }
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.add(new JLabel("Nội dung câu hỏi:"));
        p.add(new JScrollPane(content));
        p.add(new JLabel("Đáp án A:")); p.add(a);
        p.add(new JLabel("Đáp án B:")); p.add(b);
        p.add(new JLabel("Đáp án C:")); p.add(c);
        p.add(new JLabel("Đáp án D:")); p.add(d);
        p.add(new JLabel("Đáp án đúng:")); p.add(correct);

        if (JOptionPane.showConfirmDialog(this, p, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        Question q = new Question();
        q.content = content.getText().trim();
        q.optionA = a.getText().trim();
        q.optionB = b.getText().trim();
        q.optionC = c.getText().trim();
        q.optionD = d.getText().trim();
        q.correct = (String) correct.getSelectedItem();
        return q;
    }

    // IntelliJ IDEA GUI Designer
    // >>> IMPORTANT!! <<<
    // DO NOT EDIT OR ADD ANY CODE HERE!
    private void $$$setupUI$$$() {
        rootPanel = new JPanel();
        rootPanel.setLayout(new BorderLayout(0, 0));
        tabs = new JTabbedPane();
        rootPanel.add(tabs, BorderLayout.CENTER);
        final JPanel panel1 = new JPanel();
        panel1.setLayout(new BorderLayout(0, 0));
        tabs.addTab("Quản lý câu hỏi", panel1);
        final JScrollPane scrollPane1 = new JScrollPane();
        panel1.add(scrollPane1, BorderLayout.CENTER);
        qTable = new JTable();
        scrollPane1.setViewportView(qTable);
        final JPanel panel2 = new JPanel();
        panel2.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        panel1.add(panel2, BorderLayout.SOUTH);
        btnAdd = new JButton();
        btnAdd.setText("Thêm");
        panel2.add(btnAdd);
        btnEdit = new JButton();
        btnEdit.setText("Sửa");
        panel2.add(btnEdit);
        btnDel = new JButton();
        btnDel.setText("Xóa");
        panel2.add(btnDel);
        btnRefreshQ = new JButton();
        btnRefreshQ.setText("Làm mới");
        panel2.add(btnRefreshQ);
        final JPanel panel3 = new JPanel();
        panel3.setLayout(new BorderLayout(0, 0));
        tabs.addTab("Kết quả làm bài của sinh viên", panel3);
        final JScrollPane scrollPane2 = new JScrollPane();
        panel3.add(scrollPane2, BorderLayout.CENTER);
        aTable = new JTable();
        scrollPane2.setViewportView(aTable);
        final JPanel panel4 = new JPanel();
        panel4.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 6));
        panel3.add(panel4, BorderLayout.SOUTH);
        btnViewAttempt = new JButton();
        btnViewAttempt.setText("Xem chi tiết bài làm");
        panel4.add(btnViewAttempt);
        btnRefreshA = new JButton();
        btnRefreshA.setText("Làm mới");
        panel4.add(btnRefreshA);
    }

    public JComponent $$$getRootComponent$$$() {
        return rootPanel;
    }
}
