package com.intellicore.exception;

import lombok.Getter;

@Getter
public class RateLimitExceededException extends RuntimeException {

    private final long limit;
    private final long resetEpochSeconds;

    public RateLimitExceededException(String message) {
        this(message, 0L, 0L);
    }

    public RateLimitExceededException(String message, long limit, long resetEpochSeconds) {
        super(message);
        this.limit = limit;
        this.resetEpochSeconds = resetEpochSeconds;
    }
}
