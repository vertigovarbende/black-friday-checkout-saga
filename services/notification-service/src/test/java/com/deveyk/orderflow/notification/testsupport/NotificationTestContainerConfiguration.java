package com.deveyk.orderflow.notification.testsupport;

import com.deveyk.orderflow.shared.testsupport.LogTrackerConfiguration;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;

// Adım 7a: sadece Postgres. Listener'lar gelince (7b) Kafka da açılır.
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTracing
@Import(NotificationDatabaseCleaner.class)
public abstract class NotificationTestContainerConfiguration extends LogTrackerConfiguration {

    protected static final PostgreSQLContainer POSTGRES = OrderflowContainers.postgres("notification_service");

    static {
        POSTGRES.start();
    }

    // Primary ve replica aynı container'a bağlanır; gerçek yönlendirme shared-datasource-routing'in IT'lerinde test edilir.
    @DynamicPropertySource
    static void overrideProperties(final DynamicPropertyRegistry registry) {

        for (final String pool : List.of("primary", "replica")) {
            registry.add("orderflow.datasource." + pool + ".jdbc-url", POSTGRES::getJdbcUrl);
            registry.add("orderflow.datasource." + pool + ".username", POSTGRES::getUsername);
            registry.add("orderflow.datasource." + pool + ".password", POSTGRES::getPassword);
        }

        registry.add("management.tracing.export.otlp.enabled", () -> "false");
    }

    @Autowired
    private NotificationDatabaseCleaner databaseCleaner;

    protected OrderflowMockMvc orderflowMockMvc;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @BeforeEach
    void setUpOrderflowMockMvc(@Autowired final MockMvc mockMvc) {
        orderflowMockMvc = new OrderflowMockMvc(mockMvc);
    }
}
