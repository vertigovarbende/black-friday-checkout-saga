package com.deveyk.orderflow.e2e.support;

import com.deveyk.orderflow.e2e.support.response.ConnectorStatusResponse;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionTimeoutException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

// Kafka Connect'in REST API'si. Timeout senaryosu bir servisin cevaplarını outbox'ta tutmak için connector'ını durdurur.
public final class KafkaConnectControl {

    private static final String RUNNING = "RUNNING";
    private static final String PAUSED = "PAUSED";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final RestClient connect;

    public KafkaConnectControl(final String connectUrl) {
        this.connect = RestClient.create(connectUrl);
    }

    // RUNNING olmayanları bekler (Connect yeni açıldıysa task'lar geç atanır). FAILED kendiliğinden düzelmez:
    // görülünce beklemeden düşer.
    public void requireRunning(final List<String> connectors, final Duration timeout) {
        try {
            Awaitility.await("connectors running")
                    .atMost(timeout)
                    .pollInterval(Duration.ofSeconds(2))
                    .until(() -> notRunningConnectors(connectors).isEmpty());
        } catch (final ConditionTimeoutException e) {
            throw new AssertionError("connectors are not RUNNING: %s. Register them after the services are ready (docs/setup/local-development.md §6)"
                    .formatted(String.join("; ", notRunningConnectors(connectors))), e);
        }
    }

    private List<String> notRunningConnectors(final List<String> connectors) {
        final List<String> notRunning = new ArrayList<>();

        for (final String connector : connectors) {
            final ConnectorStatusResponse status;
            try {
                status = status(connector);
            } catch (final RestClientException e) {
                notRunning.add("%s (no status, not registered?)".formatted(connector));
                continue;
            }

            if (status.isFailed()) {
                throw new AssertionError("connector %s FAILED (%s). Restart it: curl -X POST \"http://localhost:8083/connectors/%s/restart?includeTasks=true&onlyFailed=true\" (docs/setup/local-development.md §7)"
                        .formatted(connector, status.describe(), connector));
            }

            if (!status.isIn(RUNNING)) {
                notRunning.add("%s (%s)".formatted(connector, status.describe()));
            }
        }

        return notRunning;
    }

    // Task'lar PAUSED olana kadar bekler: ondan sonra outbox'a yazılan satır Kafka'ya gitmez.
    public void pause(final String connector) {
        connect.put().uri("/connectors/{name}/pause", connector).retrieve().toBodilessEntity();
        awaitState(connector, PAUSED);
    }

    // Connector kaldığı offset'ten devam eder; durdurulmuşken yazılan satırlar gönderilir.
    public void resume(final String connector) {
        connect.put().uri("/connectors/{name}/resume", connector).retrieve().toBodilessEntity();
        awaitState(connector, RUNNING);
    }

    private void awaitState(final String connector, final String state) {
        Awaitility.await("connector %s %s".formatted(connector, state))
                .atMost(TIMEOUT)
                .until(() -> status(connector).isIn(state));
    }

    private ConnectorStatusResponse status(final String connector) {
        return connect.get().uri("/connectors/{name}/status", connector).retrieve().body(ConnectorStatusResponse.class);
    }
}
