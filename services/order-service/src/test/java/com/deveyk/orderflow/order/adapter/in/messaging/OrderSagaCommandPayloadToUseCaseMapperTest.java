package com.deveyk.orderflow.order.adapter.in.messaging;

import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// order.complete.requested ve order.cancel.requested'ın use case'e çevrilmesi.
class OrderSagaCommandPayloadToUseCaseMapperTest {

    private static final UUID ORDER_ID = UUID.randomUUID();

    @Test
    @DisplayName("order.complete.requested siparişin id'siyle CompleteOrderUseCase'e çevrilir")
    void givenCompleteRequested_whenToUseCase_thenOrderIdMapped() {
        // When / Then
        assertThat(OrderCompleteRequestedPayloadToUseCaseMapper.toUseCase(new OrderCompleteRequestedPayload(ORDER_ID)).orderId())
                .isEqualTo(new OrderId(ORDER_ID));
    }

    @Test
    @DisplayName("orderId'si olmayan order.complete.requested MSG_002 olur")
    void givenCompleteRequestedWithoutOrderId_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> OrderCompleteRequestedPayloadToUseCaseMapper.toUseCase(new OrderCompleteRequestedPayload(null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
    }

    @ParameterizedTest
    @EnumSource(CancellationReason.class)
    @DisplayName("order.cancel.requested'ın her sebebi aynı adlı CancellationReason'a çevrilir")
    void givenKnownReason_whenToUseCase_thenReasonMapped(final CancellationReason reason) {
        // When
        final CancelOrderUseCase useCase = OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(new OrderCancelRequestedPayload(ORDER_ID, reason.name()));

        // Then
        assertThat(useCase.orderId()).isEqualTo(new OrderId(ORDER_ID));
        assertThat(useCase.reason()).isEqualTo(reason);
    }

    @Test
    @DisplayName("Bilinmeyen iptal sebebi MSG_003 olur")
    void givenUnknownReason_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(new OrderCancelRequestedPayload(ORDER_ID, "CHANGED_MIND")),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.reason");
    }

    @Test
    @DisplayName("orderId'si ya da sebebi olmayan order.cancel.requested MSG_002 olur")
    void givenCancelRequestedWithoutField_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(new OrderCancelRequestedPayload(null, "SAGA_TIMEOUT")),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        assertInvalid(() -> OrderCancelRequestedPayloadToUseCaseMapper.toUseCase(new OrderCancelRequestedPayload(ORDER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
