package com.flowplan.auth.web;

/** Đăng nhập; {@code rememberMe} mặc định là {@code true}. */
public record LoginRequest(String email, String password, Boolean rememberMe) {

    static final LoginRequest EMPTY = new LoginRequest(null, null, null);
}
