package com.flowplan.shared.error;

/** Bị giới hạn tần suất (HTTP 429); {@code retryAfterSeconds} là số giây nên chờ trước khi thử lại. */
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
