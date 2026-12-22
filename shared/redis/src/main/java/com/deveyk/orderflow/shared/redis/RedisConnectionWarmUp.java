package com.deveyk.orderflow.shared.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

// Bağlantı ilk komutta kurulur; ilk istek ~300 ms öderdi (deney 8.1, 8.4). Uygulama hazır olunca bir PING.
// Redis yoksa servis yine açılır: Redis kritik yolun dışında (09 §1). Eager initialization bunu yapmaz, açılışı düşürür.
@Slf4j
public class RedisConnectionWarmUp {

    static final String USE = "warm-up";

    private final RedisGuard redisGuard;
    private final RedisConnectionFactory connectionFactory;

    public RedisConnectionWarmUp(final RedisGuard redisGuard, final RedisConnectionFactory connectionFactory) {
        this.redisGuard = redisGuard;
        this.connectionFactory = connectionFactory;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        final boolean connected = redisGuard.call(USE, this::ping, () -> false);
        if (connected) {
            log.info("Redis connection ready");
            return;
        }
        log.warn("Redis not reachable at startup; the service runs, Redis uses fall back until it is");
    }

    private boolean ping() {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            connection.ping();
            return true;
        }
    }
}
