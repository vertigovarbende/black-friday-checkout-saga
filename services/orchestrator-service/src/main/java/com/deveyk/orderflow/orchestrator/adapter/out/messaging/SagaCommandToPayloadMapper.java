package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompleteRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReleaseRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveRequestedPayload;

final class SagaCommandToPayloadMapper {

    private SagaCommandToPayloadMapper() {
    }

    static StockReserveRequestedPayload toStockReserveRequestedPayload(final SagaCommand.ReserveStock command) {
        return StockReserveRequestedPayload.builder()
                .orderId(command.orderId().value())
                .lines(command.lines().stream().map(SagaCommandToPayloadMapper::toLine).toList())
                .build();
    }

    static PaymentAuthorizeRequestedPayload toPaymentAuthorizeRequestedPayload(final SagaCommand.AuthorizePayment command) {
        return PaymentAuthorizeRequestedPayload.builder()
                .orderId(command.orderId().value())
                .customerId(command.customerId().value())
                .amount(toMoneyAmount(command.amount()))
                .build();
    }

    static PaymentCaptureRequestedPayload toPaymentCaptureRequestedPayload(final SagaCommand.CapturePayment command) {
        return PaymentCaptureRequestedPayload.builder()
                .orderId(command.orderId().value())
                .build();
    }

    static OrderCompleteRequestedPayload toOrderCompleteRequestedPayload(final SagaCommand.CompleteOrder command) {
        return OrderCompleteRequestedPayload.builder()
                .orderId(command.orderId().value())
                .build();
    }

    static OrderCancelRequestedPayload toOrderCancelRequestedPayload(final SagaCommand.CancelOrder command) {
        return OrderCancelRequestedPayload.builder()
                .orderId(command.orderId().value())
                .reason(command.reason().name())
                .build();
    }

    static StockReleaseRequestedPayload toStockReleaseRequestedPayload(final SagaCommand.ReleaseStock command) {
        return StockReleaseRequestedPayload.builder()
                .orderId(command.orderId().value())
                .build();
    }

    static PaymentVoidRequestedPayload toPaymentVoidRequestedPayload(final SagaCommand.VoidPayment command) {
        return PaymentVoidRequestedPayload.builder()
                .orderId(command.orderId().value())
                .build();
    }

    private static StockReserveRequestedPayload.Line toLine(final CheckoutLine line) {
        return StockReserveRequestedPayload.Line.builder()
                .productId(line.productId().value())
                .quantity(line.quantity())
                .unitPrice(toMoneyAmount(line.unitPrice()))
                .build();
    }

    private static MoneyAmount toMoneyAmount(final Money money) {
        return MoneyAmount.of(money.amount(), money.currency());
    }
}
