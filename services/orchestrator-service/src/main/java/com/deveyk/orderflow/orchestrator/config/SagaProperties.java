package com.deveyk.orderflow.orchestrator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

// orderflow.saga.* (checkout-saga.md §6). Değerlerin kuralı SagaTimeoutPolicy'de: geçersizse uygulama açılmaz.
@ConfigurationProperties("orderflow.saga")
public record SagaProperties(@DefaultValue("30s") Duration stepTimeout,
                             @DefaultValue("5") int maxStepAttempts) {
}
