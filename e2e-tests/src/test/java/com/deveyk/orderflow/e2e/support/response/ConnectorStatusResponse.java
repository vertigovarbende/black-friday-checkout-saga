package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

// Kafka Connect: GET /connectors/{name}/status
@JsonIgnoreProperties(ignoreUnknown = true)
public record ConnectorStatusResponse(ConnectorStateResponse connector, List<ConnectorStateResponse> tasks) {

    private static final String FAILED = "FAILED";

    // Connector ve bütün task'ları aynı durumda mı (RUNNING, PAUSED …)?
    public boolean isIn(final String state) {
        return state.equals(connector.state())
                && !tasks.isEmpty()
                && tasks.stream().allMatch(task -> state.equals(task.state()));
    }

    // Connector ya da task'larından biri FAILED: kendiliğinden düzelmez, yeniden başlatılmalı.
    public boolean isFailed() {
        return FAILED.equals(connector.state()) || tasks.stream().anyMatch(task -> FAILED.equals(task.state()));
    }

    // connector=RUNNING, tasks=[FAILED: org.apache.kafka.connect.errors.ConnectException: …]
    public String describe() {
        return "connector=%s, tasks=%s".formatted(connector.describe(), tasks.stream().map(ConnectorStateResponse::describe).toList());
    }
}
