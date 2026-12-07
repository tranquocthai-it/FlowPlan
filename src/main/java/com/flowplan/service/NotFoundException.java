package com.flowplan.service;

/**
 * Ngoại lệ nghiệp vụ khi không tìm thấy bản ghi yêu cầu (HTTP 404).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
