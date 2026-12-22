package com.deveyk.orderflow.experiments.redis.rate;

// Bir isteğin sonucu. retryAfterMs sadece retlerde: istemciye "ne zaman tekrar dene" (Retry-After) diyebileceğimiz süre.
public record RateDecision(boolean allowed, long retryAfterMs) {

    static RateDecision allow() {
        return new RateDecision(true, 0);
    }

    static RateDecision deny(final long retryAfterMs) {
        return new RateDecision(false, retryAfterMs);
    }
}
