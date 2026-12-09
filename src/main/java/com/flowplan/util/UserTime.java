package com.flowplan.util;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Ngày giờ theo múi giờ của người dùng (BUG-05).
 *
 * <p>Container trên Render chạy UTC, nên {@code LocalDate.now()} lệch một ngày với người dùng Việt Nam từ 0h đến 7h
 * sáng. Mọi chỗ server tự lấy "hôm nay" dùng lớp này. Múi giờ đặt qua biến môi trường {@code APP_TIMEZONE}, mặc định
 * {@code Asia/Ho_Chi_Minh}. Khi client gửi ngày của nó (vd {@code baseDate}) thì ưu tiên ngày đó.
 */
public final class UserTime {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final ZoneId ZONE = zoneFrom(System.getenv("APP_TIMEZONE"));

    private UserTime() {}

    public static ZoneId zone() {
        return ZONE;
    }

    public static LocalDate today() {
        return today(Clock.systemUTC());
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }

    static ZoneId zoneFrom(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(value.trim());
        } catch (DateTimeException ex) {
            return DEFAULT_ZONE;
        }
    }
}
