package com.deveyk.orderflow.experiments.redis.rate;

import java.util.List;

// Lua'dan dönen {izin (1/0), beklenecek ms} dizisi.
final class RateScripts {

    private RateScripts() {
    }

    static RateDecision decision(final List<?> result) {
        final long allowed = ((Number) result.get(0)).longValue();
        final long retryAfterMs = ((Number) result.get(1)).longValue();
        if (allowed == 1) {
            return RateDecision.allow();
        }
        return RateDecision.deny(retryAfterMs);
    }
}
