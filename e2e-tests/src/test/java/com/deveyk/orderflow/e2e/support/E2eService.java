package com.deveyk.orderflow.e2e.support;

public enum E2eService {

    ORDER("order-service", 8081),
    PRODUCT("product-service", 8082),
    PAYMENT("payment-service", 8084),
    ORCHESTRATOR("orchestrator-service", 8087),
    NOTIFICATION("notification-service", 8085),
    FEED("feed-service", 8086);

    private final String serviceName;
    private final int defaultPort;

    E2eService(final String serviceName, final int defaultPort) {
        this.serviceName = serviceName;
        this.defaultPort = defaultPort;
    }

    public String serviceName() {
        return serviceName;
    }

    public String url() {
        return System.getProperty("orderflow.e2e." + serviceName + "-url", "http://localhost:" + defaultPort);
    }
}
