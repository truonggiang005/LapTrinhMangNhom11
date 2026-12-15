package vn.edu.hau.exam.lite.common;

/** Chi tiết đúng/sai của từng câu trong một lần làm bài. */
public class AttemptDetail {
    public String questionId;
    public String content;
    public String chosen;
    public String correct;
    public boolean right;

    public AttemptDetail() { }

    public AttemptDetail(String questionId, String content, String chosen, String correct, boolean right) {
        this.questionId = questionId;
        this.content = content;
        this.chosen = chosen;
        this.correct = correct;
        this.right = right;
    }
}
