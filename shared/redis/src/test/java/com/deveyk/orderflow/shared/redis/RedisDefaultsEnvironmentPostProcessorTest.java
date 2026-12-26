package com.deveyk.orderflow.shared.redis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class RedisDefaultsEnvironmentPostProcessorTest {

    @Test
    @DisplayName("Servis timeout vermemişse ortak varsayılanlar gelir: komut 200 ms, bağlantı 1 sn")
    void givenServiceWithoutRedisTimeouts_whenPostProcess_thenDefaultsApplied() {
        // Given
        final StandardEnvironment environment = environmentWith(Map.of("spring.data.redis.host", "redis"));

        // When
        new RedisDefaultsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        // Then
        assertThat(environment.getProperty("spring.data.redis.timeout")).isEqualTo("200ms");
        assertThat(environment.getProperty("spring.data.redis.connect-timeout")).isEqualTo("1s");
        assertThat(environment.getProperty("spring.data.redis.host")).isEqualTo("redis");
    }

    @Test
    @DisplayName("Servisin kendi değeri varsayılanı ezer: varsayılanlar en düşük öncelikte")
    void givenServiceOverride_whenPostProcess_thenServiceValueWins() {
        // Given
        final StandardEnvironment environment = environmentWith(Map.of("spring.data.redis.timeout", "500ms"));

        // When
        new RedisDefaultsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        // Then
        assertThat(environment.getProperty("spring.data.redis.timeout")).isEqualTo("500ms");
        assertThat(environment.getPropertySources().stream().reduce((first, second) -> second).orElseThrow().getName())
                .isEqualTo(RedisDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    }

    @Test
    @DisplayName("Post processor spring.factories'te kayıtlı: Spring Boot onu kendiliğinden çalıştırır")
    void givenSpringFactories_whenRead_thenPostProcessorRegistered() throws IOException {
        // When
        final Properties factories = PropertiesLoaderUtils.loadProperties(new ClassPathResource("META-INF/spring.factories"));

        // Then
        assertThat(factories.getProperty("org.springframework.boot.EnvironmentPostProcessor"))
                .contains(RedisDefaultsEnvironmentPostProcessor.class.getName());
    }

    private static StandardEnvironment environmentWith(final Map<String, Object> serviceProperties) {
        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("service", serviceProperties));
        return environment;
    }
}
