package com.flowplan.model;

/**
 * Cấu trúc phản hồi lỗi chuẩn hóa của REST Servlet API.
 */
public class ApiError {

    private int status;
    private String field;
    private String message;

    public ApiError() {
    }

    public ApiError(int status, String field, String message) {
        this.status = status;
        this.field = field;
        this.message = message;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getField() {
        return field;
    }

    public void setField(String field) {
        this.field = field;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
