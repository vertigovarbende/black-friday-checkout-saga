package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.shared.testsupport.container.DebeziumConnectors;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.GenericContainer;

import java.nio.file.Path;
import java.util.Map;

// Teslim garantisi testleri (07 §4.5): + Debezium Connect. Connect ağır olduğu için sadece bu tabandan türeyen testler
// açar. Spring context'i diğer IT'lerle aynıdır: listener grubu ikinci kez kurulmaz.
public abstract class OrchestratorDeliveryTestConfiguration extends OrchestratorTestContainerConfiguration {

    protected static final String SLOT_NAME = "orchestrator_outbox_slot";

    private static final Path CONNECTOR_CONFIG = Path.of("../../infra/debezium/orchestrator-outbox.json");
    private static final GenericContainer<?> CONNECT = OrderflowContainers.debeziumConnect(KAFKA);

    private static boolean connectorRegistered;

    static {
        CONNECT.start();
    }

    @BeforeEach
    void registerConnector() {
        if (connectorRegistered) {
            return;
        }
        DebeziumConnectors.register(CONNECT, CONNECTOR_CONFIG, Map.of(
                "database.hostname", OrderflowContainers.POSTGRES_ALIAS,
                "database.port", String.valueOf(OrderflowContainers.POSTGRES_INTERNAL_PORT),
                "database.user", POSTGRES.getUsername(),
                "database.password", POSTGRES.getPassword(),
                "heartbeat.interval.ms", "1000"));
        connectorRegistered = true;
    }

    protected MessageProbe messageProbe(final String topic) {
        return MessageProbe.on(KAFKA.getBootstrapServers(), topic);
    }
}
