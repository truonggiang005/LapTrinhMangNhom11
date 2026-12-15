package vn.edu.hau.exam.lite.common;

/** Một câu hỏi trắc nghiệm 4 đáp án. Đây là đối tượng duy nhất được CRUD trong hệ thống. */
public class Question {
    public String id;        // UUID do server nhận lệnh ADD sinh ra -> 4 DB không bị trùng ID
    public String content;   // nội dung câu hỏi
    public String optionA;
    public String optionB;
    public String optionC;
    public String optionD;
    public String correct;   // "A" | "B" | "C" | "D"
    public long createdAt;   // thời điểm tạo (ms), dùng để sắp xếp giống nhau ở cả 4 server

    public Question() { }
}
