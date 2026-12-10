package com.flowplan.shared.error;

/**
 * Ngoại lệ nghiệp vụ khi dữ liệu đầu vào vi phạm quy tắc kiểm tra hợp lệ (HTTP 400).
 */
public class ValidationException extends RuntimeException {

    private final String field;

    public ValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
