package com.flowplan.auth.application;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.expectThrows;

import com.flowplan.shared.error.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** SEC-03: khóa tạm đăng nhập sau 5 lần sai liên tiếp của cùng email từ cùng địa chỉ. */
public class LoginThrottleTest {

    private MutableClock clock;
    private LoginThrottle throttle;

    @BeforeMethod
    public void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-10T03:00:00Z"));
        throttle = new LoginThrottle(clock);
    }

    @Test(description = "SEC-03: lần sai thứ 5 khóa 15 phút; báo số giây còn phải chờ")
    public void locksAfterFiveFailures() {
        for (int i = 0; i < 5; i++) {
            throttle.checkAllowed("an@example.com", "10.0.0.1");
            throttle.recordFailure("an@example.com", "10.0.0.1");
        }
        clock.advance(Duration.ofMinutes(5));
        TooManyRequestsException ex =
                expectThrows(TooManyRequestsException.class, () -> throttle.checkAllowed("an@example.com", "10.0.0.1"));
        assertEquals(ex.retryAfterSeconds(), 10 * 60);
    }

    @Test(description = "SEC-03: hết thời gian khóa thì đăng nhập lại được")
    public void unlocksAfterLockout() {
        failTimes(5, "an@example.com", "10.0.0.1");
        clock.advance(Duration.ofMinutes(15));
        throttle.checkAllowed("an@example.com", "10.0.0.1");
    }

    @Test(description = "SEC-03: đăng nhập đúng xóa bộ đếm; email viết hoa / thường là một")
    public void successResetsAndEmailIsCaseInsensitive() {
        failTimes(4, "An@Example.com", "10.0.0.1");
        throttle.recordSuccess("an@example.com", "10.0.0.1");
        failTimes(4, "an@example.com", "10.0.0.1");
        throttle.checkAllowed("AN@example.com", "10.0.0.1");
    }

    @Test(description = "SEC-03: lần sai cách nhau quá 15 phút không cộng dồn; địa chỉ khác không bị khóa")
    public void windowAndAddressAreSeparate() {
        failTimes(4, "an@example.com", "10.0.0.1");
        clock.advance(Duration.ofMinutes(16));
        failTimes(4, "an@example.com", "10.0.0.1");
        throttle.checkAllowed("an@example.com", "10.0.0.1");

        failTimes(1, "an@example.com", "10.0.0.1");
        expectThrows(TooManyRequestsException.class, () -> throttle.checkAllowed("an@example.com", "10.0.0.1"));
        throttle.checkAllowed("an@example.com", "10.0.0.2");
    }

    private void failTimes(int times, String email, String ip) {
        for (int i = 0; i < times; i++) {
            throttle.recordFailure(email, ip);
        }
    }

    /** Đồng hồ chỉnh được cho test. */
    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
