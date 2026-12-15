package vn.edu.hau.exam.lite.common;

/** Một câu trả lời sinh viên gửi lên khi nộp bài thi. */
public class ExamAnswer {
    public String questionId;
    public String chosen;    // "A" | "B" | "C" | "D" | ""

    public ExamAnswer() { }

    public ExamAnswer(String questionId, String chosen) {
        this.questionId = questionId;
        this.chosen = chosen;
    }
}
