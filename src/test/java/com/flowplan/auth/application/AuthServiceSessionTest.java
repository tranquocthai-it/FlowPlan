package com.flowplan.auth.application;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import com.flowplan.auth.infrastructure.JsonUserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** Unit test cho gia hạn phiên đăng nhập (SEC-06). */
public class AuthServiceSessionTest {

    private static final Instant LOGIN_AT = Instant.parse("2026-12-01T08:00:00Z");
    private static final byte[] SECRET = "test-secret-0123456789abcdef-0123".getBytes(StandardCharsets.UTF_8);

    private MutableClock clock;
    private AuthService auth;

    @BeforeMethod
    public void setUp() {
        clock = new MutableClock(LOGIN_AT);
        auth = new AuthService(JsonUserRepository.inMemory(), SECRET, clock);
    }

    @Test(description = "SEC-06: phiên không 'Ghi nhớ' gia hạn vẫn là phiên ngắn, không thành 90 ngày")
    public void renewingShortSessionKeepsItShort() {
        String token = auth.createSignedToken("usr-1", false);

        clock.advance(Duration.ofHours(1));
        AuthService.SessionClaims renewed =
                auth.verifyToken(auth.renewToken(token).orElseThrow()).orElseThrow();

        assertFalse(renewed.rememberMe());
        assertEquals(
                renewed.expiresAt(),
                clock.instant().plusSeconds(AuthService.SHORT_SESSION_SECONDS).getEpochSecond());
    }

    @Test(description = "SEC-06: gia hạn liên tục cũng không vượt hạn tối đa kể từ lúc đăng nhập")
    public void renewalStopsAtAbsoluteLimit() {
        String token = auth.createSignedToken("usr-1", true);
        for (int day = 0; day < 40; day++) {
            clock.advance(Duration.ofDays(1));
            token = auth.renewToken(token).orElse(token);
        }
        assertFalse(auth.verifyToken(token).isPresent(), "phiên phải hết hạn sau hạn tối đa");
    }

    @Test(description = "SEC-06: gia hạn giữ nguyên lựa chọn 'Ghi nhớ' và thời điểm đăng nhập")
    public void renewalKeepsRememberChoiceAndIssuedAt() {
        String token = auth.createSignedToken("usr-1", true);

        clock.advance(Duration.ofDays(3));
        AuthService.SessionClaims renewed =
                auth.verifyToken(auth.renewToken(token).orElseThrow()).orElseThrow();

        assertTrue(renewed.rememberMe());
        assertEquals(renewed.issuedAt(), LOGIN_AT.getEpochSecond());
        assertEquals(renewed.userId(), "usr-1");
    }

    @Test(description = "Token bị sửa chữ ký thì không hợp lệ")
    public void tamperedTokenIsRejected() {
        String token = auth.createSignedToken("usr-1", true);
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertFalse(auth.verifyToken(tampered).isPresent());
    }

    /** Đồng hồ chỉnh được để test thời gian. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
