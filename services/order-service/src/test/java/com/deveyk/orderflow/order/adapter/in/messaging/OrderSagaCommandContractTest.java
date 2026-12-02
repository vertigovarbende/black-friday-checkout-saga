package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
import com.deveyk.orderflow.order.application.order.usecase.CompleteOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: orchestrator'ın sipariş komutlarını okuyabiliyor muyuz? Üretici tarafı orchestrator'da (SagaCommandContractTest).
class OrderSagaCommandContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("order.complete.requested golden JSON sözleşmesi (contracts/order.complete.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCompleteRequested_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCompleteRequestedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.complete.requested.v1"),
                OrderCompleteRequestedPayload.class);
        final CompleteOrderUseCase useCase = OrderCompleteRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_COMPLETE_REQUESTED.eventType());
        assertThat(event.metadata().aggregateType()).isEqualTo(EventDefinitions.ORDER_COMPLETE_REQUESTED.aggregateType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(event.metadata().aggregateId()).isEqualTo(ORDER_ID.value().toString());
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
    }

    @Test
    @DisplayName("order.cancel.requested golden JSON sözleşmesi (contracts/order.cancel.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCancelRequested_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCancelRequestedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.cancel.requested.v1"),
                OrderCancelRequestedPayload.class);
        final CancelOrderUseCase useCase = OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_CANCEL_REQUESTED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.reason()).isEqualTo(CancellationReason.INSUFFICIENT_STOCK);
    }
}
