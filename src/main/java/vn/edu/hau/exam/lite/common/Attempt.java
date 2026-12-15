package vn.edu.hau.exam.lite.common;

import java.util.List;

/** Kết quả một lần làm bài thi của sinh viên (được lưu & nhân bản ở cả 4 DB). */
public class Attempt {
    public String id;
    public String username;
    public String fullName;
    public double score;                 // thang điểm 10
    public int correctCount;
    public int totalCount;
    public int durationSec;              // thời gian làm bài thực tế (giây)
    public long submittedAt;             // thời điểm nộp (ms)
    public List<AttemptDetail> details;  // chi tiết từng câu đã làm

    public Attempt() { }
}
