package com.deveyk.orderflow.order.application.order.handler;

import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSagaEventPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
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
public class CancelOrderUseCaseHandler implements UseCaseHandler<Order, CancelOrderUseCase> {

    private final OrderReadPort orderReadPort;
    private final OrderSavePort orderSavePort;
    private final OrderSagaEventPort orderSagaEventPort;
    private final Clock clock;

    // Sipariş yoksa not-found → kısa retry → DLT; COMPLETED ise InvalidOrderStateException → DLT. Zaten CANCELLED
    // ise ilk sebep kalır ve cevap o sebeple yeniden yayınlanır (checkout-saga.md §5).
    @Override
    @Transactional
    public Order handle(final CancelOrderUseCase useCase) {

        final Order order = orderReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new OrderNotFoundException(useCase.orderId()));

        if (order.cancel(useCase.reason(), clock.instant())) {
            orderSavePort.update(order);
            log.info("Order cancelled orderId={} reason={}", order.getId().value(), useCase.reason());
        } else {
            log.info("Order cancellation repeated, reply published again orderId={} reason={}", order.getId().value(), order.getCancellationReason().orElseThrow());
        }

        orderSagaEventPort.publishOrderCancelled(order);
        return order;
    }
}
