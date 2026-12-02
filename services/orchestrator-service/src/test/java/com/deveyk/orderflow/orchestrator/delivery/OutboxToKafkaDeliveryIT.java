package com.deveyk.orderflow.orchestrator.delivery;

import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorDeliveryTestConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxToKafkaDeliveryIT extends OrchestratorDeliveryTestConfiguration {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Kafka'dan gelen order.created saga'yı başlatır; T2'nin komutu (stock.reserve.requested) Debezium ile Kafka'ya gider: key orderId")
    void givenOrderCreated_whenSagaStartedAndRelayed_thenStockReserveRequestedOnTopic() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<OrderCreatedPayload> orderCreated = SagaEvents.orderCreated(orderId);

        try (MessageProbe probe = messageProbe(TopicNames.STOCK_RESERVE_REQUESTED)) {

            // When
            messagePublisher.publishEvent(TopicNames.ORDER_CREATED, orderCreated);

            // Then
            final ConsumerRecord<String, String> message = probe.awaitMessage(orderId.toString());
            final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(),
                    EventDefinitions.STOCK_RESERVE_REQUESTED.eventType());

            assertThat(MessageProbe.header(message, "id")).isEqualTo(row.id().toString());
            assertThat(MessageProbe.header(message, "eventType")).isEqualTo(EventDefinitions.STOCK_RESERVE_REQUESTED.eventType());
            assertThat(JsonPath.<String>read(message.value(), "$.metadata.source")).isEqualTo("orchestrator-service");
            assertThat(JsonPath.<String>read(message.value(), "$.payload.orderId")).isEqualTo(orderId.toString());
            assertThat(JsonPath.<String>read(message.value(), "$.payload.lines[0].productId"))
                    .isEqualTo(OrchestratorValidTestData.Product.ID.toString());
        }
    }
}
