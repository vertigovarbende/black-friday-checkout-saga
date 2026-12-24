package com.deveyk.orderflow.shared.web.error;

import java.io.Serial;
import java.time.Duration;

// Rate limit reddi (09 §5). Domain hatası değil, HTTP katmanının bir cevabı: OrderflowException ailelerine girmez,
// GlobalExceptionHandler 429 + Retry-After'a çevirir.
public final class TooManyRequestsException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Duration retryAfter;

    public TooManyRequestsException(final Duration retryAfter) {
        super("Rate limit exceeded, retry after " + retryAfter.toMillis() + " ms");
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    // Retry-After tam saniye ister: yukarı yuvarlanır, en az 1 (0 "hemen dene" olur, istemci yine reddedilir).
    public long retryAfterSeconds() {
        final long seconds = (retryAfter.toMillis() + 999) / 1000;
        return Math.max(1, seconds);
    }
}
