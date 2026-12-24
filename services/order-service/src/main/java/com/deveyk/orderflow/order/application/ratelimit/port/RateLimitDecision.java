package com.deveyk.orderflow.order.application.ratelimit.port;

import java.time.Duration;

public record RateLimitDecision(boolean allowed, Duration retryAfter) {

    private static final RateLimitDecision ALLOWED = new RateLimitDecision(true, Duration.ZERO);

    public static RateLimitDecision allow() {
        return ALLOWED;
    }

    public static RateLimitDecision deny(final Duration retryAfter) {
        return new RateLimitDecision(false, retryAfter);
    }
}
