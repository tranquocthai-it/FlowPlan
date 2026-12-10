package com.flowplan.shared.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * "Hôm nay" theo múi giờ của người dùng (BUG-05).
 *
 * <p>Container trên hosting thường chạy UTC, nên {@code LocalDate.now()} lệch một ngày với người dùng Việt Nam từ 0h
 * đến 7h sáng. Mọi chỗ server tự lấy "hôm nay" dùng lớp này. Một instance được dựng ở composition root từ
 * {@code AppConfig.zone()} và {@link Clock} rồi truyền qua constructor (ARCH-02). Khi client gửi ngày của nó (vd
 * {@code baseDate}) thì ưu tiên ngày đó.
 */
public final class UserTime {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ZoneId zone;
    private final Clock clock;

    public UserTime(ZoneId zone, Clock clock) {
        this.zone = Objects.requireNonNull(zone, "zone");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Múi giờ mặc định và đồng hồ hệ thống; dùng khi tạo kho dữ liệu lẻ trong test. */
    public static UserTime systemDefault() {
        return new UserTime(DEFAULT_ZONE, Clock.systemUTC());
    }

    public ZoneId zone() {
        return zone;
    }

    public Clock clock() {
        return clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    /** "Hôm nay" theo múi giờ của một người dùng; {@code null} thì dùng múi giờ mặc định của máy chủ (ARCH-08). */
    public LocalDate today(ZoneId userZone) {
        return LocalDate.now(clock.withZone(userZone == null ? zone : userZone));
    }
}
