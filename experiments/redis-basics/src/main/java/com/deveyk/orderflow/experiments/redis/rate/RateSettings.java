package com.deveyk.orderflow.experiments.redis.rate;

import java.time.Duration;

// Bütün yollar aynı limiti uygular: window içinde limit istek. Token bucket'ta kapasite limit, dolum hızı limit / window.
// clock ve skewMs sadece token-bucket için (deney 9.4): clock=app ise zaman uygulamadan, skewMs kadar kaydırılmış.
public record RateSettings(int limit, Duration window, String clock, long skewMs) {

    static final String REDIS_CLOCK = "redis";
    static final String APP_CLOCK = "app";

    long windowMs() {
        return window.toMillis();
    }

    long appNowMs() {
        return System.currentTimeMillis() + skewMs;
    }
}
