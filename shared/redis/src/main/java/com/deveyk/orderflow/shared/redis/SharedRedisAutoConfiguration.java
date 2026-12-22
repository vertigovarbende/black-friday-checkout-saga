package com.deveyk.orderflow.shared.redis;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.resource.Delay;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.redis.autoconfigure.ClientResourcesBuilderCustomizer;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

@AutoConfiguration(after = DataRedisAutoConfiguration.class)
@ConditionalOnClass(RedisConnectionFactory.class)
@EnableConfigurationProperties(RedisCircuitBreakerProperties.class)
public class SharedRedisAutoConfiguration {

    static final String CIRCUIT_GAUGE = "orderflow.redis.circuit";

    // Yeniden bağlanma denemeleri arası: 100 ms'den başlar, en fazla 2 sn. Lettuce'un varsayılanı 30 sn'ye kadar
    // çıkar; Redis döndükten sonra uygulama bir sonraki denemeye kadar hata alıyordu (deney 8.3, 8.4).
    static final Duration RECONNECT_DELAY_MIN = Duration.ofMillis(100);
    static final Duration RECONNECT_DELAY_MAX = Duration.ofSeconds(2);

    // Bağlantı kopukken komutlar kuyruğa alınmaz, hemen reddedilir: bekleme yok, komut birikmez, Redis dönünce eski
    // komutlar gitmez (deney 8.3, 8.5).
    @Bean
    public LettuceClientOptionsBuilderCustomizer rejectCommandsWhenDisconnected() {
        return builder -> builder.disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
    }

    @Bean
    public ClientResourcesBuilderCustomizer shortReconnectDelay() {
        return builder -> builder.reconnectDelay(
                Delay.exponential(RECONNECT_DELAY_MIN, RECONNECT_DELAY_MAX, 2, TimeUnit.MILLISECONDS));
    }

    @Bean
    @ConditionalOnMissingBean
    public RedisCircuitBreaker redisCircuitBreaker(final RedisCircuitBreakerProperties properties,
                                                   final ObjectProvider<Clock> clockProvider,
                                                   final ObjectProvider<MeterRegistry> meterRegistryProvider) {

        final RedisCircuitBreaker circuitBreaker = new RedisCircuitBreaker(
                properties.failureThreshold(),
                properties.openDuration(),
                clockProvider.getIfAvailable(Clock::systemUTC));

        // 0 CLOSED, 1 OPEN, 2 HALF_OPEN
        Gauge.builder(CIRCUIT_GAUGE, circuitBreaker, breaker -> breaker.state().ordinal())
                .register(meterRegistry(meterRegistryProvider));

        return circuitBreaker;
    }

    @Bean
    @ConditionalOnMissingBean
    public RedisGuard redisGuard(final RedisCircuitBreaker circuitBreaker,
                                 final ObjectProvider<MeterRegistry> meterRegistryProvider) {

        return new RedisGuard(circuitBreaker, meterRegistry(meterRegistryProvider));
    }

    @Bean
    @ConditionalOnBean(RedisConnectionFactory.class)
    public RedisConnectionWarmUp redisConnectionWarmUp(final RedisGuard redisGuard,
                                                       final RedisConnectionFactory connectionFactory) {

        return new RedisConnectionWarmUp(redisGuard, connectionFactory);
    }

    private static MeterRegistry meterRegistry(final ObjectProvider<MeterRegistry> meterRegistryProvider) {
        return meterRegistryProvider.getIfAvailable(() -> Metrics.globalRegistry);
    }
}
