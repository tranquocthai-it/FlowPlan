package com.flowplan.auth.application;

import com.flowplan.shared.error.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn đăng nhập sai (SEC-03): cùng email từ cùng địa chỉ sai {@value #MAX_FAILURES} lần trong 15 phút thì bị khóa
 * 15 phút.
 *
 * <p>Đếm theo cặp email + địa chỉ để kẻ dò mật khẩu không khóa được tài khoản của người khác từ máy mình. Trạng thái
 * nằm trong bộ nhớ, mất khi khởi động lại, đủ cho một instance. Khi chạy sau proxy mà mọi request cùng một địa chỉ,
 * giới hạn trở thành theo email.
 */
public final class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final Duration LOCKOUT = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Attempts(int failures, Instant firstFailure, Instant lockedUntil) {}

    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Ném {@link TooManyRequestsException} nếu cặp email + địa chỉ đang bị khóa. */
    public void checkAllowed(String email, String clientAddress) {
        Attempts current = attempts.get(key(email, clientAddress));
        Instant now = clock.instant();
        if (current != null && current.lockedUntil() != null && now.isBefore(current.lockedUntil())) {
            long seconds =
                    Math.max(1, Duration.between(now, current.lockedUntil()).toSeconds());
            throw new TooManyRequestsException(
                    "Đăng nhập sai quá nhiều lần. Vui lòng thử lại sau " + ((seconds + 59) / 60) + " phút.", seconds);
        }
    }

    public void recordFailure(String email, String clientAddress) {
        Instant now = clock.instant();
        if (attempts.size() > CLEANUP_THRESHOLD) {
            attempts.values().removeIf(a -> isStale(a, now));
        }
        attempts.compute(key(email, clientAddress), (k, previous) -> {
            Attempts base = previous == null || isStale(previous, now) ? new Attempts(0, now, null) : previous;
            int failures = base.failures() + 1;
            Instant lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCKOUT) : base.lockedUntil();
            return new Attempts(failures, base.firstFailure(), lockedUntil);
        });
    }

    public void recordSuccess(String email, String clientAddress) {
        attempts.remove(key(email, clientAddress));
    }

    private static boolean isStale(Attempts a, Instant now) {
        boolean windowOver = !now.isBefore(a.firstFailure().plus(WINDOW));
        boolean lockOver = a.lockedUntil() == null || !now.isBefore(a.lockedUntil());
        return windowOver && lockOver;
    }

    private static String key(String email, String clientAddress) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return normalized + "|" + (clientAddress == null ? "" : clientAddress);
    }
}
