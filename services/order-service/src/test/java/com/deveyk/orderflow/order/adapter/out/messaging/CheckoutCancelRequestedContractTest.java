package com.deveyk.orderflow.order.adapter.out.messaging;

import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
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
import java.util.UUID;

// Üretici tarafı: müşterinin iptal isteği golden JSON sözleşmesiyle birebir aynı (STRICT). Tüketici tarafı
// orchestrator'da (adım 9b).
class CheckoutCancelRequestedContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final Instant REQUESTED_AT = Instant.parse("2026-11-27T10:06:00Z");

    @Test
    @DisplayName("checkout.cancel.requested zarfı golden JSON sözleşmesiyle (contracts/checkout.cancel.requested.v1.json) birebir aynıdır")
    void givenPendingOrder_whenSerializeCheckoutCancelRequested_thenMatchesGoldenContract() {
        // Given
        final Order order = new OrderBuilder()
                .withValidValues()
                .withId(ORDER_ID)
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .build();

        // When
        final String json = serialize(EventDefinitions.CHECKOUT_CANCEL_REQUESTED,
                OrderToCheckoutCancelRequestedPayloadMapper.toPayload(order, REQUESTED_AT));

        // Then
        GoldenJson.assertMatches("checkout.cancel.requested.v1", json);
    }

    private static String serialize(final EventDefinition definition, final Object payload) {
        final EventMetadata metadata = new EventMetadata(UUID.fromString("0198a1b2-0000-7000-8000-00000000e006"), definition.eventType(),
                definition.aggregateType(), ORDER_ID.value().toString(), EventSourceNames.ORDER_SERVICE, "1", REQUESTED_AT,
                "4bf92f3577b34da6a3ce929d0e0e4736", "black-friday-checkout-1");
        return JsonMapper.builder().build().writeValueAsString(new OrderflowEvent<>(metadata, payload));
    }
}
