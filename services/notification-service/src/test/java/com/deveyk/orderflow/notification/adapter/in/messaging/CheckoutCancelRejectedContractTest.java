package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyCancelRejectedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: orchestrator-service'in iptal reddini okuyabiliyor muyuz? Üretici tarafı orchestrator-service'te
// (CheckoutCancelRejectedContractTest).
class CheckoutCancelRejectedContractTest {

    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("checkout.cancel.rejected golden JSON sözleşmesi (contracts/checkout.cancel.rejected.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenRejected_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<CheckoutCancelRejectedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("checkout.cancel.rejected.v1"),
                CheckoutCancelRejectedPayload.class);
        final NotifyCancelRejectedUseCase useCase = CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.CHECKOUT_CANCEL_REJECTED.eventType());
        assertThat(event.metadata().aggregateType()).isEqualTo(EventDefinitions.CHECKOUT_CANCEL_REJECTED.aggregateType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(NotificationValidTestData.Order.ORDER_ID);
        assertThat(useCase.customerId()).isEqualTo(NotificationValidTestData.Customer.CUSTOMER_ID);
        assertThat(useCase.reason()).isEqualTo(CancelRejectionReason.ALREADY_CAPTURED);
    }
}
