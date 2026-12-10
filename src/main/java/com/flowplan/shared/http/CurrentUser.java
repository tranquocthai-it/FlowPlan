package com.flowplan.shared.http;

import com.flowplan.shared.time.UserTime;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Mã người dùng đã xác thực của request, do filter xác thực đặt vào (ARCH-10). Servlet và route đọc ở đây thay vì tự
 * kiểm tra token; tính năng không cần biết gói {@code auth}.
 */
public final class CurrentUser {

    static final String ATTRIBUTE = CurrentUser.class.getName() + ".id";
    static final String ZONE_ATTRIBUTE = CurrentUser.class.getName() + ".zone";

    private CurrentUser() {}

    public static void set(HttpServletRequest req, String userId) {
        req.setAttribute(ATTRIBUTE, userId);
    }

    /** Đặt mã và múi giờ (null nếu người dùng chưa chọn) của người đã xác thực. */
    public static void set(HttpServletRequest req, String userId, ZoneId zone) {
        set(req, userId);
        req.setAttribute(ZONE_ATTRIBUTE, zone);
    }

    /** Múi giờ của người dùng; trống khi chưa đăng nhập hoặc chưa chọn (dùng mặc định máy chủ, ARCH-08). */
    public static Optional<ZoneId> zone(HttpServletRequest req) {
        return Optional.ofNullable((ZoneId) req.getAttribute(ZONE_ATTRIBUTE));
    }

    /** "Hôm nay" của người gửi request theo múi giờ của họ. */
    public static LocalDate today(HttpServletRequest req, UserTime userTime) {
        return userTime.today(zone(req).orElse(null));
    }

    public static Optional<String> id(HttpServletRequest req) {
        return Optional.ofNullable((String) req.getAttribute(ATTRIBUTE));
    }
}
