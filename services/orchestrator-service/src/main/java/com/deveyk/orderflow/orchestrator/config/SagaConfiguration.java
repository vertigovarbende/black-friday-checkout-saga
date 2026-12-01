package com.deveyk.orderflow.orchestrator.config;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SagaProperties.class)
public class SagaConfiguration {

    @Bean
    public SagaTimeoutPolicy sagaTimeoutPolicy(final SagaProperties properties) {
        return new SagaTimeoutPolicy(properties.stepTimeout(), properties.maxStepAttempts());
    }
}
