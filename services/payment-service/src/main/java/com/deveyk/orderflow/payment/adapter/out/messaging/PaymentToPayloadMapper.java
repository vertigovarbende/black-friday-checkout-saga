package com.deveyk.orderflow.payment.adapter.out.messaging;

import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;

// authorizedAt = ödemenin oluştuğu an; capturedAt / voidedAt = son durum değişikliği (product'taki reservedAt /
// releasedAt ile aynı kural).
final class PaymentToPayloadMapper {

    private PaymentToPayloadMapper() {
    }

    static PaymentAuthorizedPayload toAuthorizedPayload(final Payment payment) {
        return PaymentAuthorizedPayload.builder()
                .orderId(payment.getId().value())
                .amount(toMoneyAmount(payment.getAmount()))
                .authorizedAt(payment.getCreatedAt())
                .build();
    }

    static PaymentAuthorizeFailedPayload toAuthorizeFailedPayload(final OrderId orderId, final DeclineReason reason) {
        return PaymentAuthorizeFailedPayload.builder()
                .orderId(orderId.value())
                .reason(reason.name())
                .build();
    }

    static PaymentCapturedPayload toCapturedPayload(final Payment payment) {
        return PaymentCapturedPayload.builder()
                .orderId(payment.getId().value())
                .amount(toMoneyAmount(payment.getAmount()))
                .capturedAt(payment.getLastModifiedAt())
                .build();
    }

    static PaymentVoidedPayload toVoidedPayload(final Payment payment) {
        return PaymentVoidedPayload.builder()
                .orderId(payment.getId().value())
                .voidedAt(payment.getLastModifiedAt())
                .build();
    }

    private static MoneyAmount toMoneyAmount(final Money money) {
        return MoneyAmount.of(money.amount(), money.currency());
    }
}
