package com.deveyk.orderflow.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

// orderflow.rate-limit.* (09 §5). Müşteri başına token bucket: capacity kadar ani istek, sonra her refillPeriod'da
// capacity kadar jeton (varsayılan 10 / dk: 6 sn'de bir). Redis yokken instance'ın yerel kovası aynı ayarla çalışır.
// Geçersiz değerle uygulama açılmaz.
@ConfigurationProperties("orderflow.rate-limit")
public record RateLimitProperties(@DefaultValue("true") boolean enabled,
                                  @DefaultValue("10") int capacity,
                                  @DefaultValue("1m") Duration refillPeriod) {

    public RateLimitProperties {
        if (capacity < 1) {
            throw new IllegalArgumentException("orderflow.rate-limit.capacity must be at least 1, was " + capacity);
        }
        if (refillPeriod.toMillis() < 1) {
            throw new IllegalArgumentException("orderflow.rate-limit.refill-period must be at least 1 ms, was " + refillPeriod);
        }
    }
}
