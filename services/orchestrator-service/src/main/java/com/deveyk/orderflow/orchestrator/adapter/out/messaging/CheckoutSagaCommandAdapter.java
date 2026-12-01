package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.shared.messaging.EventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.outbox.port.OutboxEventPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Saga'nın komutları (event-catalog.md §2): komut → topic ve payload. key = aggregateId = orderId (§1); aggregate tipi
// komutu alan servisinki (stock, payment, order). Her gönderim yeni bir eventId alır.
@Component
@RequiredArgsConstructor
class CheckoutSagaCommandAdapter implements CheckoutSagaCommandPort {

    private final EventBuilder eventBuilder;
    private final OutboxEventPort outboxEventPort;

    // sealed SagaCommand: yeni bir komut eklenince bu switch derlenmez.
    @Override
    public void send(final SagaCommand command) {
        switch (command) {
            case SagaCommand.ReserveStock reserveStock -> append(EventDefinitions.STOCK_RESERVE_REQUESTED, reserveStock.orderId(),
                    SagaCommandToPayloadMapper.toStockReserveRequestedPayload(reserveStock));
            case SagaCommand.AuthorizePayment authorizePayment -> append(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED, authorizePayment.orderId(),
                    SagaCommandToPayloadMapper.toPaymentAuthorizeRequestedPayload(authorizePayment));
            case SagaCommand.CapturePayment capturePayment -> append(EventDefinitions.PAYMENT_CAPTURE_REQUESTED, capturePayment.orderId(),
                    SagaCommandToPayloadMapper.toPaymentCaptureRequestedPayload(capturePayment));
            case SagaCommand.CompleteOrder completeOrder -> append(EventDefinitions.ORDER_COMPLETE_REQUESTED, completeOrder.orderId(),
                    SagaCommandToPayloadMapper.toOrderCompleteRequestedPayload(completeOrder));
            case SagaCommand.CancelOrder cancelOrder -> append(EventDefinitions.ORDER_CANCEL_REQUESTED, cancelOrder.orderId(),
                    SagaCommandToPayloadMapper.toOrderCancelRequestedPayload(cancelOrder));
            case SagaCommand.ReleaseStock releaseStock -> append(EventDefinitions.STOCK_RELEASE_REQUESTED, releaseStock.orderId(),
                    SagaCommandToPayloadMapper.toStockReleaseRequestedPayload(releaseStock));
            case SagaCommand.VoidPayment voidPayment -> append(EventDefinitions.PAYMENT_VOID_REQUESTED, voidPayment.orderId(),
                    SagaCommandToPayloadMapper.toPaymentVoidRequestedPayload(voidPayment));
        }
    }

    private void append(final EventDefinition definition, final OrderId orderId, final Object payload) {
        outboxEventPort.append(definition.topic(), eventBuilder
                .newEvent(definition, orderId.value().toString(), payload)
                .withSource(EventSourceNames.ORCHESTRATOR_SERVICE)
                .build());
    }
}
