package com.flowplan.auth.web;

/**
 * Đăng ký tài khoản; {@code baseDate} là "hôm nay" của client để đặt lịch chào mừng, {@code timeZone} là múi giờ IANA
 * của trình duyệt (ARCH-08).
 */
public record RegisterRequest(
        String fullName, String email, String password, Boolean rememberMe, String baseDate, String timeZone) {

    static final RegisterRequest EMPTY = new RegisterRequest(null, null, null, null, null, null);
}
