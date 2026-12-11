package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.builder.OrderLineBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// Üretici tarafı: sipariş cevapları golden JSON sözleşmeleriyle birebir aynı (STRICT). Tüketici tarafı orchestrator'da
// (SagaReplyContractTest).
class OrderSagaEventContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final Instant CLOSED_AT = Instant.parse("2026-11-27T10:10:00Z");

    @Test
    @DisplayName("order.completed zarfı golden JSON sözleşmesiyle (contracts/order.completed.v1.json) birebir aynıdır")
    void givenCompletedOrder_whenSerializeOrderCompleted_thenMatchesGoldenContract() {
        // Given
        final Order order = order(OrderStatus.COMPLETED, null);

        // When
        final String json = serialize(EventDefinitions.ORDER_COMPLETED, "0198a1b2-0000-7000-8000-00000000e002", OrderToOrderCompletedPayloadMapper.toPayload(order));

        // Then
        GoldenJson.assertMatches("order.completed.v1", json);
    }

    @Test
    @DisplayName("order.cancelled zarfı golden JSON sözleşmesiyle (contracts/order.cancelled.v1.json) birebir aynıdır")
    void givenCancelledOrder_whenSerializeOrderCancelled_thenMatchesGoldenContract() {
        // Given
        final Order order = order(OrderStatus.CANCELLED, CancellationReason.INSUFFICIENT_STOCK);

        // When
        final String json = serialize(EventDefinitions.ORDER_CANCELLED, "0198a1b2-0000-7000-8000-00000000e005", OrderToOrderCancelledPayloadMapper.toPayload(order));

        // Then
        GoldenJson.assertMatches("order.cancelled.v1", json);
    }

    // order.created sözleşmesindeki sipariş: 2 × 249.90 + 15.00 = 514.80 TRY.
    private static Order order(final OrderStatus status, final CancellationReason reason) {
        return new OrderBuilder()
                .withValidValues()
                .withId(ORDER_ID)
                .withLines(List.of(
                        new OrderLineBuilder().withValidValues().withQuantity(new Quantity(2)).build(),
                        new OrderLineBuilder().withValidValues().withSecondProduct().build()))
                .withStatus(status)
                .withCancellationReason(reason)
                .withLastModifiedAt(CLOSED_AT)
                .build();
    }

    private static String serialize(final EventDefinition definition, final String eventId, final Object payload) {

        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.fromString(eventId))
                .eventType(definition.eventType())
                .aggregateType(definition.aggregateType())
                .aggregateId(ORDER_ID.value().toString())
                .source(EventSourceNames.ORDER_SERVICE)
                .version("1")
                .occurredAt(CLOSED_AT)
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .correlationId("black-friday-checkout-1")
                .build();

        return JsonMapper.builder()
                .build()
                .writeValueAsString(new OrderflowEvent<>(metadata, payload));
    }
}
