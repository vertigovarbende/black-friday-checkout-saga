package com.deveyk.orderflow.orchestrator.delivery;

import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorDeliveryTestConfiguration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class DebeziumHeartbeatDeliveryIT extends OrchestratorDeliveryTestConfiguration {

    // Heartbeat 1 s, Connect'in offset commit'i 1 s (OrderflowContainers.debeziumConnect); pay bırakılır.
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Outbox'a yazılmadan WAL üretilse de slot ilerler: heartbeat satırı publication'dan gelir, LSN onaylanır")
    void givenWalWithoutOutboxEvents_whenHeartbeatRuns_thenSlotConfirmsCurrentLsn() {
        // Given: publication'da olmayan tabloya (inbox_event) yazmak WAL üretir ama Debezium'a hiçbir değişiklik göndermez.
        for (int i = 0; i < 20; i++) {
            jdbcTemplate.update("""
                    INSERT INTO inbox_event (consumer, event_id, event_type, aggregate_id, processed_at)
                    VALUES ('heartbeat-test', gen_random_uuid(), 'Test', 'heartbeat-test', now())
                    """);
        }
        final String walPosition = jdbcTemplate.queryForObject("SELECT pg_current_wal_lsn()::text", String.class);

        // When / Then
        Awaitility.await("slot %s confirms %s".formatted(SLOT_NAME, walPosition))
                .atMost(TIMEOUT)
                .pollInterval(Duration.ofMillis(500))
                .until(() -> jdbcTemplate.queryForObject(
                        "SELECT confirmed_flush_lsn >= ?::pg_lsn FROM pg_replication_slots WHERE slot_name = ?",
                        Boolean.class, walPosition, SLOT_NAME));

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_event", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM debezium_heartbeat", Integer.class))
                .as("heartbeat.action.query çalıştı").isEqualTo(1);
    }
}
