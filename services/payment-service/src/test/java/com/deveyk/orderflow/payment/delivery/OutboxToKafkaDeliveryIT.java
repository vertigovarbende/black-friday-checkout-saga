package com.deveyk.orderflow.payment.delivery;

import com.deveyk.orderflow.payment.testsupport.PaymentDeliveryTestConfiguration;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentAuthorizeRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxToKafkaDeliveryIT extends PaymentDeliveryTestConfiguration {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Kafka'dan gelen authorize komutunun cevabı (payment.authorized) Debezium ile Kafka'ya döner: key orderId")
    void givenAuthorizeCommand_whenProcessedAndRelayed_thenPaymentAuthorizedOnTopic() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> command = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .build();

        final String orderId = command.payload().orderId().toString();

        try (MessageProbe probe = messageProbe(TopicNames.PAYMENT_AUTHORIZED)) {

            // When
            messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, command);

            // Then
            final ConsumerRecord<String, String> message = probe.awaitMessage(orderId);
            final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(orderId, EventDefinitions.PAYMENT_AUTHORIZED.eventType());

            assertThat(MessageProbe.header(message, "id")).isEqualTo(row.id().toString());
            assertThat(MessageProbe.header(message, "eventType")).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZED.eventType());
            assertThat(JsonPath.<String>read(message.value(), "$.metadata.source")).isEqualTo("payment-service");
            assertThat(JsonPath.<String>read(message.value(), "$.payload.orderId")).isEqualTo(orderId);
            assertThat(JsonPath.<String>read(message.value(), "$.payload.amount.amount")).isEqualTo("514.80");
        }
    }
}
