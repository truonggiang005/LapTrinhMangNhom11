package vn.edu.hau.exam.lite.client;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import vn.edu.hau.exam.lite.common.Attempt;
import vn.edu.hau.exam.lite.common.AttemptDetail;

/** Hàm dùng chung để định dạng và hiển thị chi tiết bài thi cho cả Sinh viên và Giáo viên. */
public final class AttemptViewHelper {
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    private AttemptViewHelper() { }

    public static String formatDuration(int sec) {
        int m = Math.max(0, sec) / 60;
        int s = Math.max(0, sec) % 60;
        return String.format("%02d:%02d", m, s);
    }

    public static String formatTime(long epochMs) {
        return TIME_FMT.format(Instant.ofEpochMilli(epochMs));
    }

    public static DefaultTableModel buildDetailTableModel(Attempt attempt) {
        DefaultTableModel m = new DefaultTableModel(
                new String[]{"STT", "Nội dung câu hỏi", "Đã chọn", "Đáp án đúng", "Kết quả"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        if (attempt != null && attempt.details != null) {
            int i = 1;
            for (AttemptDetail d : attempt.details) {
                String chosen = (d.chosen == null || d.chosen.isBlank()) ? "(Bỏ trống)" : d.chosen;
                String res = d.right ? "Đúng" : "Sai";
                m.addRow(new Object[]{i++, d.content, chosen, d.correct, res});
            }
        }
        return m;
    }

    public static void showDetailDialog(Component parent, Attempt attempt) {
        if (attempt == null) {
            return;
        }
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(parent),
                "Chi tiết bài làm - " + attempt.fullName, JDialog.ModalityType.APPLICATION_MODAL);
        dlg.setLayout(new BorderLayout(8, 8));

        JLabel summary = new JLabel(String.format(
                "Thí sinh: %s (%s)  |  Điểm: %.2f / 10  |  Đúng: %d/%d  |  Thời gian: %s  |  Nộp lúc: %s",
                attempt.fullName, attempt.username, attempt.score, attempt.correctCount,
                attempt.totalCount, formatDuration(attempt.durationSec), formatTime(attempt.submittedAt)));
        summary.setBorder(new EmptyBorder(10, 12, 4, 12));

        JTable tbl = new JTable(buildDetailTableModel(attempt));
        tbl.setRowHeight(24);
        tbl.getColumnModel().getColumn(0).setMaxWidth(50);
        tbl.getColumnModel().getColumn(2).setMaxWidth(95);
        tbl.getColumnModel().getColumn(3).setMaxWidth(95);
        tbl.getColumnModel().getColumn(4).setMaxWidth(80);

        JButton close = new JButton("Đóng");
        close.addActionListener(e -> dlg.dispose());
        JPanel foot = new JPanel();
        foot.add(close);

        dlg.add(summary, BorderLayout.NORTH);
        dlg.add(new JScrollPane(tbl), BorderLayout.CENTER);
        dlg.add(foot, BorderLayout.SOUTH);
        dlg.setSize(new Dimension(860, 440));
        dlg.setLocationRelativeTo(parent);
        dlg.setVisible(true);
    }
}
