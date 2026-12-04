package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.shared.testsupport.LogTrackerConfiguration;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import com.deveyk.orderflow.shared.testsupport.messaging.MessagePublisher;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvc;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

// DB, Kafka ve saga'nın okuma endpoint'i (adım 9b-2) için MockMvc. messagePublisher dinlenen topic'lere mesaj gönderir.
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTracing
@Import({OrchestratorDatabaseCleaner.class, OrchestratorTestTopicConfiguration.class})
public abstract class OrchestratorTestContainerConfiguration extends LogTrackerConfiguration {

    // Soğuk broker'da on listener'ın (30 consumer) gruba girmesi dakikalar sürebilir; sadece ilk test bekler.
    private static final Duration LISTENER_ASSIGNMENT_TIMEOUT = Duration.ofMinutes(5);

    protected static final PostgreSQLContainer POSTGRES = OrderflowContainers.postgres("orchestrator_service");
    protected static final KafkaContainer KAFKA = OrderflowContainers.kafka();

    static {
        Startables.deepStart(POSTGRES, KAFKA).join();
    }

    @DynamicPropertySource
    static void overrideProperties(final DynamicPropertyRegistry registry) {
        for (final String pool : List.of("primary", "replica")) {
            registry.add("orderflow.datasource." + pool + ".jdbc-url", POSTGRES::getJdbcUrl);
            registry.add("orderflow.datasource." + pool + ".username", POSTGRES::getUsername);
            registry.add("orderflow.datasource." + pool + ".password", POSTGRES::getPassword);
        }
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("orderflow.kafka.topics.replication-factor", () -> "1");   // Tek broker: topic'ler RF 1 ile açılır.
        registry.add("orderflow.kafka.topics.min-insync-replicas", () -> "1");
        registry.add("management.tracing.export.otlp.enabled", () -> "false");
        // Test verisindeki saga'ların süresi gerçek saate göre çoktan dolmuş: görev kendiliğinden çalışmaz, IT çağırır.
        registry.add("orderflow.saga.timeout-job.initial-delay", () -> "24h");
    }

    @Autowired
    private OrchestratorDatabaseCleaner databaseCleaner;

    protected MessagePublisher messagePublisher;

    protected OrderflowMockMvc orderflowMockMvc;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @BeforeEach
    void awaitListenerAssignment(@Autowired final KafkaListenerEndpointRegistry registry) {
        Awaitility.await("all Kafka listeners have partitions assigned")
                .atMost(LISTENER_ASSIGNMENT_TIMEOUT)
                .until(() -> registry.getListenerContainers().stream()
                        .allMatch(container -> container.getAssignedPartitions() != null && !container.getAssignedPartitions().isEmpty()));
    }

    @BeforeEach
    void setUpOrderflowMockMvc(@Autowired final MockMvc mockMvc) {
        orderflowMockMvc = new OrderflowMockMvc(mockMvc);
    }

    @BeforeEach
    void setUpMessagePublisher(@Autowired final JsonMapper jsonMapper) {
        messagePublisher = MessagePublisher.on(KAFKA.getBootstrapServers(), jsonMapper);
    }

    @AfterEach
    void closeMessagePublisher() {
        messagePublisher.close();
    }
}
