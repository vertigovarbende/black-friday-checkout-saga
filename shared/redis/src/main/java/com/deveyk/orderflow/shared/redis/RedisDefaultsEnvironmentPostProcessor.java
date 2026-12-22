package com.deveyk.orderflow.shared.redis;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

// Servislerin ortak spring.data.redis.* ayarları. En düşük öncelikle eklenir: servisin application.yml'i, profil
// dosyaları, env var'lar ve testlerin @DynamicPropertySource'u hepsini ezebilir. host / port ortama bağlı, serviste kalır.
public class RedisDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "orderflowRedisDefaults";

    static final Map<String, Object> DEFAULTS = Map.ofEntries(
            // Lettuce'un varsayılanı 60 sn: donmuş Redis'te thread'ler ve probe'lar bir dakika takıldı (deney 8.2, 8.6).
            Map.entry("spring.data.redis.timeout", "200ms"),
            // Lettuce'un varsayılanı 10 sn.
            Map.entry("spring.data.redis.connect-timeout", "1s")
    );

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, DEFAULTS));
    }

    // application.yml'i yükleyen ConfigDataEnvironmentPostProcessor'dan sonra çalışsın: addLast'ın eklediği kaynak
    // ancak o zaman gerçekten en sondadır.
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
