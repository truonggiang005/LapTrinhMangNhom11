package vn.edu.hau.exam.client.service;

import vn.edu.hau.exam.common.enums.ErrorCode;

/**
 * Exception thrown when the Exam Server or Load Balancer returns an error status code.
 */
public class ExamClientException extends RuntimeException {

    private final int errorCode;

    public ExamClientException(int errorCode, String message) {
        super(message + " (code " + errorCode + ")");
        this.errorCode = errorCode;
    }

    public ExamClientException(ErrorCode errorCode) {
        this(errorCode.getCode(), errorCode.getDefaultMessage());
    }

    public int getErrorCode() {
        return errorCode;
    }
}
