package com.deveyk.orderflow.shared.redis;

import com.deveyk.orderflow.shared.redis.testsupport.MutableClock;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Instant;

// Sadece testte var. SharedRedisAutoConfiguration component scan ile değil AutoConfiguration.imports ile, ortak
// timeout'lar spring.factories'teki post processor ile gelir; IT ikisini de doğrulamış olur.
@SpringBootApplication
class SharedRedisTestApplication {

    static final Instant NOW = Instant.parse("2026-11-27T10:00:00Z");   // Black Friday

    @Bean
    MutableClock clock() {
        return MutableClock.at(NOW);
    }
}
