package com.flowplan.shared.http;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Mã người dùng đã xác thực của request, do filter xác thực đặt vào (ARCH-10). Servlet và route đọc ở đây thay vì tự
 * kiểm tra token; tính năng không cần biết gói {@code auth}.
 */
public final class CurrentUser {

    static final String ATTRIBUTE = CurrentUser.class.getName() + ".id";

    private CurrentUser() {}

    public static void set(HttpServletRequest req, String userId) {
        req.setAttribute(ATTRIBUTE, userId);
    }

    public static Optional<String> id(HttpServletRequest req) {
        return Optional.ofNullable((String) req.getAttribute(ATTRIBUTE));
    }
}
