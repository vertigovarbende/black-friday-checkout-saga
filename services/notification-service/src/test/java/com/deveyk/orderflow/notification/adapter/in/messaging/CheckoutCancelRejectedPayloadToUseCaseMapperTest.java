package com.deveyk.orderflow.notification.adapter.in.messaging;

import com.deveyk.orderflow.notification.application.notification.usecase.NotifyCancelRejectedUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRejectedPayload;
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

class CheckoutCancelRejectedPayloadToUseCaseMapperTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @ParameterizedTest
    @EnumSource(CancelRejectionReason.class)
    @DisplayName("checkout.cancel.rejected'ın her sebebi aynı adlı CancelRejectionReason'a çevrilir")
    void givenKnownReason_whenToUseCase_thenReasonMapped(final CancelRejectionReason reason) {
        // When
        final NotifyCancelRejectedUseCase useCase = CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(rejected(ORDER_ID, CUSTOMER_ID, reason.name()));

        // Then
        assertThat(useCase.orderId()).isEqualTo(new OrderId(ORDER_ID));
        assertThat(useCase.customerId()).isEqualTo(new CustomerId(CUSTOMER_ID));
        assertThat(useCase.reason()).isEqualTo(reason);
    }

    @Test
    @DisplayName("Bilinmeyen ret sebebi MSG_003 olur")
    void givenUnknownReason_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(rejected(ORDER_ID, CUSTOMER_ID, "TOO_LATE")),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.reason");
    }

    @Test
    @DisplayName("orderId'si, customerId'si ya da sebebi olmayan checkout.cancel.rejected MSG_002 olur")
    void givenRejectedWithoutField_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(rejected(null, CUSTOMER_ID, "ALREADY_CAPTURED")),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        assertInvalid(() -> CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(rejected(ORDER_ID, null, "ALREADY_CAPTURED")),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        assertInvalid(() -> CheckoutCancelRejectedPayloadToUseCaseMapper.toUseCase(rejected(ORDER_ID, CUSTOMER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
    }

    private static CheckoutCancelRejectedPayload rejected(final UUID orderId, final UUID customerId, final String reason) {
        return CheckoutCancelRejectedPayload.builder().orderId(orderId).customerId(customerId).reason(reason).build();
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
