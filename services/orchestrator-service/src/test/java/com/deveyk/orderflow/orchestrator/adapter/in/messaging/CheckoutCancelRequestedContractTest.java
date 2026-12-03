package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: müşterinin iptal isteği okunur ve use case'e çevrilir. Üretici tarafı order-service'te
// (CheckoutCancelRequestedContractTest, adım 9a).
class CheckoutCancelRequestedContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("checkout.cancel.requested golden JSON sözleşmesi (contracts/checkout.cancel.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCancelRequested_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<CheckoutCancelRequestedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("checkout.cancel.requested.v1"),
                CheckoutCancelRequestedPayload.class);
        final ApplyCheckoutCancelRequestedUseCase useCase = CheckoutCancelRequestedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.CHECKOUT_CANCEL_REQUESTED.eventType());
        assertThat(event.metadata().aggregateType()).isEqualTo(EventDefinitions.CHECKOUT_CANCEL_REQUESTED.aggregateType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e006"));
    }
}
