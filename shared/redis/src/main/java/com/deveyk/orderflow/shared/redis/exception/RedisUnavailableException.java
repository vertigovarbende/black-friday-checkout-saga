package com.deveyk.orderflow.shared.redis.exception;

import com.deveyk.orderflow.shared.domain.exception.OrderflowTechnicalException;

import java.io.Serial;

// Fail-closed bir kullanımda Redis yok (stok kapısı, kilit). Technical ailesinden: HTTP'de 503 + Retry-After,
// Kafka'da geçici hata gibi retry (06 §2, §8). Argüman kullanımın adı (stock-gate …).
public final class RedisUnavailableException extends OrderflowTechnicalException {

    @Serial
    private static final long serialVersionUID = 1L;

    public RedisUnavailableException(final String use) {
        super(RedisErrorCode.REDIS_UNAVAILABLE, use);
    }

    public RedisUnavailableException(final String use, final Throwable cause) {
        super(RedisErrorCode.REDIS_UNAVAILABLE, cause, use);
    }
}
