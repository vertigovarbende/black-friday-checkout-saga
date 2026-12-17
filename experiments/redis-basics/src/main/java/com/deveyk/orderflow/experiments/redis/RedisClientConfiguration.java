package com.deveyk.orderflow.experiments.redis;

import io.lettuce.core.ClientOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

// Deney 8'in ayarları. Açılışta etkin timeout'lar loglanır: hangi ayarla koştuğun logda görünsün.
@Configuration
public class RedisClientConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RedisClientConfiguration.class);

    private final DataRedisProperties redisProperties;
    private final boolean rejectWhenDisconnected;

    public RedisClientConfiguration(final DataRedisProperties redisProperties,
                                    @Value("${experiments.redis.reject-when-disconnected}") final boolean rejectWhenDisconnected) {
        this.redisProperties = redisProperties;
        this.rejectWhenDisconnected = rejectWhenDisconnected;
    }

    @Bean
    LettuceClientOptionsBuilderCustomizer disconnectedBehaviorCustomizer() {
        return builder -> builder.disconnectedBehavior(disconnectedBehavior());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logSettings() {
        log.info("Redis client timeout={} connectTimeout={} disconnectedBehavior={}",
                describe(redisProperties.getTimeout(), "Lettuce default 60s"),
                describe(redisProperties.getConnectTimeout(), "Lettuce default 10s"),
                disconnectedBehavior());
    }

    private ClientOptions.DisconnectedBehavior disconnectedBehavior() {
        if (rejectWhenDisconnected) {
            return ClientOptions.DisconnectedBehavior.REJECT_COMMANDS;
        }
        return ClientOptions.DisconnectedBehavior.DEFAULT;
    }

    private static String describe(final Object value, final String fallback) {
        if (value == null) {
            return "unset (" + fallback + ")";
        }
        return value.toString();
    }
}
