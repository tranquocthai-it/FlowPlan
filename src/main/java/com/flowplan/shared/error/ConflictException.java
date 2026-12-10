package com.flowplan.shared.error;

/**
 * Dữ liệu đã bị người khác (hoặc tab khác) sửa trước: bản client gửi lên dựa trên {@code version} cũ (ARCH-09, khóa
 * lạc quan). API trả 409.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
