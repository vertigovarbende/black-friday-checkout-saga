package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: order-service'in sipariş sonuçlarını okuyabiliyor muyuz? Üretici tarafı order-service'te
// (OrderSagaEventContractTest).
class OrderEventContractTest {

    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("order.completed golden JSON sözleşmesi (contracts/order.completed.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCompleted_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCompletedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.completed.v1"), OrderCompletedPayload.class);
        final NotifyOrderCompletedUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_COMPLETED.eventType());
        assertThat(event.metadata().aggregateType()).isEqualTo(EventDefinitions.ORDER_COMPLETED.aggregateType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(NotificationValidTestData.Order.ORDER_ID);
        assertThat(useCase.customerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
    }

    @Test
    @DisplayName("order.cancelled golden JSON sözleşmesi (contracts/order.cancelled.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCancelled_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCancelledPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.cancelled.v1"), OrderCancelledPayload.class);
        final NotifyOrderCancelledUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_CANCELLED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(NotificationValidTestData.Order.ORDER_ID);
        assertThat(useCase.customerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
        assertThat(useCase.reason()).isEqualTo(CancellationReason.INSUFFICIENT_STOCK);
    }
}
