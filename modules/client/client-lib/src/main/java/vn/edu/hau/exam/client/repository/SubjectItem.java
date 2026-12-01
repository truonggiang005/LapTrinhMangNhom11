package vn.edu.hau.exam.client.repository;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Client-side subject catalog entry persisted in {@code data/subjects.json}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SubjectItem {

    private String code;
    private String name;
    private String description;
    private int questionCount;

    public SubjectItem() {
    }

    public SubjectItem(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.questionCount = 0;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }

    @Override
    public String toString() {
        return name;
    }
}
