package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentCaptureAndVoidRequestedPayloadToUseCaseMapperTest {

    @Test
    @DisplayName("orderId'si olmayan capture komutu MSG_002 olur")
    void givenNoOrderId_whenCaptureToUseCase_thenFieldMissing() {
        // When / Then
        assertThatThrownBy(() -> PaymentCaptureRequestedPayloadToUseCaseMapper.toUseCase(new PaymentCaptureRequestedPayload(null)))
                .isInstanceOfSatisfying(InvalidEventException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.EVENT_FIELD_MISSING))
                .hasMessageContaining("payload.orderId");
    }

    @Test
    @DisplayName("orderId'si olmayan void komutu MSG_002 olur")
    void givenNoOrderId_whenVoidToUseCase_thenFieldMissing() {
        // When / Then
        assertThatThrownBy(() -> PaymentVoidRequestedPayloadToUseCaseMapper.toUseCase(new PaymentVoidRequestedPayload(null)))
                .isInstanceOfSatisfying(InvalidEventException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MessagingErrorCode.EVENT_FIELD_MISSING))
                .hasMessageContaining("payload.orderId");
    }
}
