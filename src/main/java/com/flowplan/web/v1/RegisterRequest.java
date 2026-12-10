package com.flowplan.web.v1;

/** Đăng ký tài khoản; {@code baseDate} là "hôm nay" của client để đặt lịch chào mừng. */
public record RegisterRequest(String fullName, String email, String password, Boolean rememberMe, String baseDate) {

    static final RegisterRequest EMPTY = new RegisterRequest(null, null, null, null, null);
}
