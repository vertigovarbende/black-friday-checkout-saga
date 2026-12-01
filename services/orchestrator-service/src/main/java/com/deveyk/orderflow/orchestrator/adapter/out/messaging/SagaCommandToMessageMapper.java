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

import java.util.UUID;

import static com.deveyk.orderflow.shared.messaging.EventDefinitions.ORDER_CANCEL_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.ORDER_COMPLETE_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.PAYMENT_CAPTURE_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.PAYMENT_VOID_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.STOCK_RELEASE_REQUESTED;
import static com.deveyk.orderflow.shared.messaging.EventDefinitions.STOCK_RESERVE_REQUESTED;

final class SagaCommandToMessageMapper {

    private SagaCommandToMessageMapper() {
    }

    static SagaCommandMessage toMessage(final SagaCommand command) {
        final UUID orderId = command.orderId().value();
        // ??????????????????
        return switch (command) {

            case SagaCommand.ReserveStock reserve -> new SagaCommandMessage(STOCK_RESERVE_REQUESTED, toStockReserveRequestedPayload(reserve));
            case SagaCommand.AuthorizePayment authorize -> new SagaCommandMessage(PAYMENT_AUTHORIZE_REQUESTED, toPaymentAuthorizeRequestedPayload(authorize));
            case SagaCommand.CapturePayment ignored -> new SagaCommandMessage(PAYMENT_CAPTURE_REQUESTED, new PaymentCaptureRequestedPayload(orderId));
            case SagaCommand.CompleteOrder ignored -> new SagaCommandMessage(ORDER_COMPLETE_REQUESTED, new OrderCompleteRequestedPayload(orderId));
            case SagaCommand.CancelOrder cancel -> new SagaCommandMessage(ORDER_CANCEL_REQUESTED, new OrderCancelRequestedPayload(orderId, cancel.reason().name()));
            case SagaCommand.ReleaseStock ignored -> new SagaCommandMessage(STOCK_RELEASE_REQUESTED, new StockReleaseRequestedPayload(orderId));
            case SagaCommand.VoidPayment ignored -> new SagaCommandMessage(PAYMENT_VOID_REQUESTED, new PaymentVoidRequestedPayload(orderId));

        };
    }

    private static StockReserveRequestedPayload toStockReserveRequestedPayload(final SagaCommand.ReserveStock command) {
        return StockReserveRequestedPayload.builder()
                .orderId(command.orderId().value())
                .lines(command.lines().stream().map(SagaCommandToMessageMapper::toLine).toList())
                .build();
    }

    private static PaymentAuthorizeRequestedPayload toPaymentAuthorizeRequestedPayload(final SagaCommand.AuthorizePayment command) {
        return PaymentAuthorizeRequestedPayload.builder()
                .orderId(command.orderId().value())
                .customerId(command.customerId().value())
                .amount(toMoneyAmount(command.amount()))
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
