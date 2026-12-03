package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckoutCancelRequestedPayloadToUseCaseMapperTest {

    @Test
    @DisplayName("İptal isteği siparişin id'si ve mesajın eventId'siyle use case'e çevrilir")
    void givenCancelRequested_whenToUseCase_thenOrderAndMessageIdMapped() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<CheckoutCancelRequestedPayload> event = SagaEvents.checkoutCancelRequested(orderId);

        // When
        final ApplyCheckoutCancelRequestedUseCase useCase = CheckoutCancelRequestedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(useCase).isEqualTo(new ApplyCheckoutCancelRequestedUseCase(new OrderId(orderId), event.metadata().eventId()));
    }

    @Test
    @DisplayName("orderId'si olmayan istek MSG_002 olur")
    void givenNoOrderId_whenToUseCase_thenFieldMissing() {
        // Given
        final OrderflowEvent<CheckoutCancelRequestedPayload> event = SagaEvents.withPayload(EventDefinitions.CHECKOUT_CANCEL_REQUESTED,
                new CheckoutCancelRequestedPayload(null, UUID.randomUUID(), null));

        // When / Then
        assertThatThrownBy(() -> CheckoutCancelRequestedPayloadToUseCaseMapper.toUseCase(event))
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.EVENT_FIELD_MISSING))
                .hasMessageContaining("payload.orderId");
    }
}
