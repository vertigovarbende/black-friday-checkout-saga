package com.deveyk.orderflow.shared.redis;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.resource.ClientResources;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

// Context açılır ama Redis'e bağlanılmaz: Lettuce bağlantıyı ilk komutta kurar, açılıştaki PING ApplicationReadyEvent'te.
class SharedRedisAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class, SharedRedisAutoConfiguration.class));

    @Test
    @DisplayName("Redis varsa guard, devre kesici (varsayılanlarla) ve açılıştaki bağlantı kurulur")
    void givenRedisConnectionFactory_whenContextStarts_thenGuardCircuitBreakerAndWarmUp() {
        contextRunner.run(context -> {
            // Then
            assertThat(context).hasSingleBean(RedisGuard.class);
            assertThat(context).hasSingleBean(RedisConnectionWarmUp.class);
            assertThat(context.getBean(RedisCircuitBreaker.class).state()).isEqualTo(RedisCircuitBreaker.State.CLOSED);
            assertThat(context.getBean(RedisCircuitBreakerProperties.class))
                    .isEqualTo(new RedisCircuitBreakerProperties(3, Duration.ofSeconds(5)));
        });
    }

    @Test
    @DisplayName("Servis devre kesicinin ayarlarını ezebilir")
    void givenCircuitBreakerProperties_whenContextStarts_thenServiceValues() {
        contextRunner
                .withPropertyValues(
                        "orderflow.redis.circuit-breaker.failure-threshold=5",
                        "orderflow.redis.circuit-breaker.open-duration=10s")
                .run(context -> {
                    // Then
                    assertThat(context.getBean(RedisCircuitBreakerProperties.class))
                            .isEqualTo(new RedisCircuitBreakerProperties(5, Duration.ofSeconds(10)));
                });
    }

    @Test
    @DisplayName("Lettuce bağlantı kopukken komutları reddeder (deney 8.5)")
    void givenSharedRedis_whenContextStarts_thenCommandsRejectedWhenDisconnected() {
        contextRunner.run(context -> {
            // When
            final ClientOptions clientOptions = context.getBean(LettuceConnectionFactory.class)
                    .getClientConfiguration()
                    .getClientOptions()
                    .orElseThrow();

            // Then
            assertThat(clientOptions.getDisconnectedBehavior()).isEqualTo(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
        });
    }

    @Test
    @DisplayName("Yeniden bağlanma beklemesi en fazla 2 sn (Lettuce'un varsayılanı 30 sn, deney 8.3)")
    void givenSharedRedis_whenContextStarts_thenReconnectDelayCapped() {
        contextRunner.run(context -> {
            // When
            final ClientResources clientResources = context.getBean(ClientResources.class);

            // Then
            assertThat(clientResources.reconnectDelay().createDelay(1)).isEqualTo(Duration.ofMillis(100));
            assertThat(clientResources.reconnectDelay().createDelay(20)).isEqualTo(Duration.ofSeconds(2));
        });
    }

    @Test
    @DisplayName("Auto-configuration doğru klasördeki imports dosyasında kayıtlı (Faz 2'deki src/main/java/resources hatası)")
    void givenImportsFile_whenRead_thenAutoConfigurationRegistered() throws IOException {
        // When
        final String imports = new ClassPathResource("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports")
                .getContentAsString(StandardCharsets.UTF_8);

        // Then
        assertThat(imports).contains(SharedRedisAutoConfiguration.class.getName());
    }
}
