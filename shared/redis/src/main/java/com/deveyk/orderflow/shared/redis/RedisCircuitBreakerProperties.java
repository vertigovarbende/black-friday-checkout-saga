package com.deveyk.orderflow.shared.redis;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

// failureThreshold art arda erişilebilirlik hatası devreyi açar; devre openDuration boyunca açık kalır, sonra tek bir
// deneme çağrısına izin verir (09 §2).
@ConfigurationProperties("orderflow.redis.circuit-breaker")
public record RedisCircuitBreakerProperties(@DefaultValue("3") int failureThreshold,
                                            @DefaultValue("5s") Duration openDuration) {
}
