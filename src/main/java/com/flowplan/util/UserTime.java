package com.flowplan.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * "Hôm nay" theo múi giờ của người dùng (BUG-05).
 *
 * <p>Container trên hosting thường chạy UTC, nên {@code LocalDate.now()} lệch một ngày với người dùng Việt Nam từ 0h
 * đến 7h sáng. Mọi chỗ server tự lấy "hôm nay" dùng lớp này. Múi giờ và đồng hồ được đặt một lần lúc khởi động từ
 * {@code AppConfig} (ARCH-01). Khi client gửi ngày của nó (vd {@code baseDate}) thì ưu tiên ngày đó.
 *
 * <p>Đây là trạng thái tĩnh tạm thời; ARCH-02 sẽ truyền {@link Clock} và múi giờ qua constructor.
 */
public final class UserTime {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static volatile ZoneId zone = DEFAULT_ZONE;
    private static volatile Clock clock = Clock.systemUTC();

    private UserTime() {}

    public static void configure(ZoneId userZone, Clock serverClock) {
        zone = userZone;
        clock = serverClock;
    }

    public static ZoneId zone() {
        return zone;
    }

    public static LocalDate today() {
        return today(clock);
    }

    public static LocalDate today(Clock source) {
        return LocalDate.now(source.withZone(zone));
    }
}
