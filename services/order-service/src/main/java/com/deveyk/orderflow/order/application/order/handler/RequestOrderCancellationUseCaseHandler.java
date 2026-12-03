package com.deveyk.orderflow.order.application.order.handler;

import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSagaCommandPort;
import com.deveyk.orderflow.order.application.order.usecase.RequestOrderCancellationUseCase;
import com.deveyk.orderflow.order.domain.order.exception.OrderNotFoundException;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class RequestOrderCancellationUseCaseHandler implements UseCaseHandler<Order, RequestOrderCancellationUseCase> {

    private final OrderReadPort orderReadPort;
    private final OrderSagaCommandPort orderSagaCommandPort;
    private final Clock clock;

    // Sipariş değişmez (semantic lock); outbox'a checkout.cancel.requested yazılır, kararı saga verir
    // (checkout-saga.md §4). Başka müşterinin siparişi yokmuş gibi (404), son durumdaki sipariş yerel durumdan 409.
    // Yazma transaction'ı: okuma primary'den, güncel durumla.
    @Override
    @Transactional
    public Order handle(final RequestOrderCancellationUseCase useCase) {

        final Order order = orderReadPort.findById(useCase.orderId())
                .filter(found -> found.getCustomerId().equals(useCase.customerId()))
                .orElseThrow(() -> new OrderNotFoundException(useCase.orderId()));

        order.requireCancellable();

        orderSagaCommandPort.requestCheckoutCancel(order, clock.instant());
        log.info("Order cancellation requested orderId={}", order.getId().value());
        return order;
    }
}
