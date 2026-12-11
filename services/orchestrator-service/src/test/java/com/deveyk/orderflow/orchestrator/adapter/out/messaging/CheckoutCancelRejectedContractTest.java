package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.builder.CheckoutSagaBuilder;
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

// Üretici tarafı: iptal isteğinin reddi golden JSON sözleşmesiyle birebir aynı (STRICT). Tüketici tarafı
// notification-service'te (adım 9c).
class CheckoutCancelRejectedContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final Instant OCCURRED_AT = Instant.parse("2026-11-27T10:06:00Z");

    @Test
    @DisplayName("checkout.cancel.rejected zarfı golden JSON sözleşmesiyle (contracts/checkout.cancel.rejected.v1.json) birebir aynıdır")
    void givenRejectedCancelRequest_whenSerializeCheckoutCancelRejected_thenMatchesGoldenContract() {
        // Given
        final CheckoutSaga saga = new CheckoutSagaBuilder()
                .withValidValues()
                .withId(ORDER_ID)
                .build();

        // When
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.fromString("0198a1b2-0000-7000-8000-00000000e007"))
                .eventType(EventDefinitions.CHECKOUT_CANCEL_REJECTED.eventType())
                .aggregateType(EventDefinitions.CHECKOUT_CANCEL_REJECTED.aggregateType())
                .aggregateId(ORDER_ID.value().toString())
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(OCCURRED_AT)
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .correlationId("black-friday-checkout-1")
                .build();

        final String json = JsonMapper.builder()
                .build()
                .writeValueAsString(new OrderflowEvent<>(metadata,CheckoutSagaToCheckoutCancelRejectedPayloadMapper.toPayload(saga, CancelRejectionReason.ALREADY_CAPTURED)));

        // Then
        GoldenJson.assertMatches("checkout.cancel.rejected.v1", json);
    }
}
