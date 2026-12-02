package com.deveyk.orderflow.orchestrator.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// SagaTimeoutJob için. shared-inbox'ın temizlik görevi de zamanlamayı açar, ama onun ayarı kapatılabilir.
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SchedulingConfiguration {
}
