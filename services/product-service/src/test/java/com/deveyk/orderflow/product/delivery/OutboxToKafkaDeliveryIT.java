package com.deveyk.orderflow.product.delivery;

import com.deveyk.orderflow.product.adapter.in.web.request.ChangeProductDetailsRequest;
import com.deveyk.orderflow.product.adapter.in.web.request.MoneyRequest;
import com.deveyk.orderflow.product.testsupport.ProductDeliveryTestConfiguration;
import com.deveyk.orderflow.product.testsupport.ProductValidTestData;
import com.deveyk.orderflow.product.testsupport.builder.StockReserveRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxToKafkaDeliveryIT extends ProductDeliveryTestConfiguration {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Fiyat değişikliğinin product.changed'i Debezium ile Kafka'ya ulaşır: key productId, id ve eventType header'da")
    void givenPriceChange_whenDebeziumRelaysOutbox_thenProductChangedOnTopic() throws Exception {
        // Given
        final String productId = ProductValidTestData.Product.ID.toString();
        final ChangeProductDetailsRequest request = new ChangeProductDetailsRequest(null, new MoneyRequest(new BigDecimal("279.90"), "TRY"));

        try (MessageProbe probe = messageProbe(TopicNames.PRODUCT_CHANGED)) {

            // When
            orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.patch("/api/v1/products/" + productId, request))
                    .andExpect(OrderflowMockResultMatchersBuilders.status().isOk());

            // Then
            final ConsumerRecord<String, String> message = probe.awaitMessage(productId);
            final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(productId, EventDefinitions.PRODUCT_CHANGED.eventType());

            assertThat(MessageProbe.header(message, "id")).isEqualTo(row.id().toString());
            assertThat(MessageProbe.header(message, "eventType")).isEqualTo(EventDefinitions.PRODUCT_CHANGED.eventType());
            assertThat(JsonPath.<Integer>read(message.value(), "$.payload.productVersion")).isEqualTo(2);
            assertThat(JsonPath.<String>read(message.value(), "$.payload.unitPrice.amount")).isEqualTo("279.90");
        }
    }

    @Test
    @DisplayName("Kafka'dan gelen reserve komutunun cevabı (stock.reserved) Debezium ile Kafka'ya döner: key orderId")
    void givenReserveCommand_whenProcessedAndRelayed_thenStockReservedOnTopic() {
        // Given
        final OrderflowEvent<StockReserveRequestedPayload> command = new StockReserveRequestedEventBuilder()
                .withValidValues()
                .build();

        final String orderId = command.payload().orderId().toString();

        try (MessageProbe probe = messageProbe(TopicNames.STOCK_RESERVED)) {

            // When
            messagePublisher.publishEvent(TopicNames.STOCK_RESERVE_REQUESTED, command);

            // Then
            final ConsumerRecord<String, String> message = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(message, "eventType")).isEqualTo(EventDefinitions.STOCK_RESERVED.eventType());
            assertThat(JsonPath.<String>read(message.value(), "$.metadata.source")).isEqualTo("product-service");
            assertThat(JsonPath.<String>read(message.value(), "$.payload.orderId")).isEqualTo(orderId);
        }
    }
}
