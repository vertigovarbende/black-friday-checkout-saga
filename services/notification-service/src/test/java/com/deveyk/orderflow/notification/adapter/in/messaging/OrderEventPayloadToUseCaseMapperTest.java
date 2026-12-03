package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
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

// order.completed ve order.cancelled'ın use case'e çevrilmesi.
class OrderEventPayloadToUseCaseMapperTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Test
    @DisplayName("order.completed sipariş ve müşteriyle NotifyOrderCompletedUseCase'e çevrilir")
    void givenCompleted_whenToUseCase_thenOrderAndCustomerMapped() {
        // When
        final NotifyOrderCompletedUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(completed(ORDER_ID, CUSTOMER_ID));

        // Then
        assertThat(useCase.orderId()).isEqualTo(new OrderId(ORDER_ID));
        assertThat(useCase.customerId()).isEqualTo(new CustomerId(CUSTOMER_ID));
    }

    @Test
    @DisplayName("orderId'si ya da customerId'si olmayan order.completed MSG_002 olur")
    void givenCompletedWithoutField_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> OrderCompletedPayloadToUseCaseMapper.toUseCase(completed(null, CUSTOMER_ID)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        assertInvalid(() -> OrderCompletedPayloadToUseCaseMapper.toUseCase(completed(ORDER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
    }

    @ParameterizedTest
    @EnumSource(CancellationReason.class)
    @DisplayName("order.cancelled'ın her sebebi aynı adlı CancellationReason'a çevrilir")
    void givenKnownReason_whenToUseCase_thenReasonMapped(final CancellationReason reason) {
        // When
        final NotifyOrderCancelledUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(cancelled(ORDER_ID, CUSTOMER_ID, reason.name()));

        // Then
        assertThat(useCase.orderId()).isEqualTo(new OrderId(ORDER_ID));
        assertThat(useCase.customerId()).isEqualTo(new CustomerId(CUSTOMER_ID));
        assertThat(useCase.reason()).isEqualTo(reason);
    }

    @Test
    @DisplayName("Bilinmeyen iptal sebebi MSG_003 olur")
    void givenUnknownReason_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> OrderCancelledPayloadToUseCaseMapper.toUseCase(cancelled(ORDER_ID, CUSTOMER_ID, "CHANGED_MIND")),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.reason");
    }

    @Test
    @DisplayName("orderId'si, customerId'si ya da sebebi olmayan order.cancelled MSG_002 olur")
    void givenCancelledWithoutField_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> OrderCancelledPayloadToUseCaseMapper.toUseCase(cancelled(null, CUSTOMER_ID, "SAGA_TIMEOUT")),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        assertInvalid(() -> OrderCancelledPayloadToUseCaseMapper.toUseCase(cancelled(ORDER_ID, null, "SAGA_TIMEOUT")),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        assertInvalid(() -> OrderCancelledPayloadToUseCaseMapper.toUseCase(cancelled(ORDER_ID, CUSTOMER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
    }

    private static OrderCompletedPayload completed(final UUID orderId, final UUID customerId) {
        return OrderCompletedPayload.builder().orderId(orderId).customerId(customerId).build();
    }

    private static OrderCancelledPayload cancelled(final UUID orderId, final UUID customerId, final String reason) {
        return OrderCancelledPayload.builder().orderId(orderId).customerId(customerId).reason(reason).build();
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
