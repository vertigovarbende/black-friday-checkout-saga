package com.deveyk.orderflow.feed.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

// orderflow.feed.stream.* (09 §8). Akış kayıp toleranslı bir tampon: MAXLEN ~ ile kırpılır (deney 12.5). Tekrar
// penceresi (XCFGSET, deney 12.7): Redis'in sınırları süre 1 sn – 24 sa, sayı 1 – 10 000. Geçersiz değerle uygulama
// açılmaz.
@ConfigurationProperties("orderflow.feed.stream")
public record FeedStreamProperties(@DefaultValue("orderflow:feed:events") String key,
                                   @DefaultValue("feed") String group,
                                   @DefaultValue("10000") long maxLength,
                                   @DefaultValue("15m") Duration idempotencyWindow,
                                   @DefaultValue("10000") long idempotencyMaxSize) {

    public FeedStreamProperties {
        if (maxLength < 1) {
            throw new IllegalArgumentException("orderflow.feed.stream.max-length must be at least 1, was " + maxLength);
        }
        if (idempotencyWindow.toSeconds() < 1 || idempotencyWindow.toSeconds() > 86_400) {
            throw new IllegalArgumentException("orderflow.feed.stream.idempotency-window must be 1s – 24h, was " + idempotencyWindow);
        }
        if (idempotencyMaxSize < 1 || idempotencyMaxSize > 10_000) {
            throw new IllegalArgumentException("orderflow.feed.stream.idempotency-max-size must be 1 – 10000, was " + idempotencyMaxSize);
        }
    }
}
