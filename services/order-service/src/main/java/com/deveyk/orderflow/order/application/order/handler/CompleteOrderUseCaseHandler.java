package com.deveyk.orderflow.order.application.order.handler;

import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSagaEventPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.application.order.usecase.CompleteOrderUseCase;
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
public class CompleteOrderUseCaseHandler implements UseCaseHandler<Order, CompleteOrderUseCase> {

    private final OrderReadPort orderReadPort;
    private final OrderSavePort orderSavePort;
    private final OrderSagaEventPort orderSagaEventPort;
    private final Clock clock;

    // Sipariş yoksa not-found → kısa retry → DLT; CANCELLED ise InvalidOrderStateException → DLT. Zaten COMPLETED
    // ise cevap yeniden yayınlanır (checkout-saga.md §5).
    @Override
    @Transactional
    public Order handle(final CompleteOrderUseCase useCase) {

        final Order order = orderReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new OrderNotFoundException(useCase.orderId()));

        if (order.complete(clock.instant())) {
            orderSavePort.update(order);
            log.info("Order completed orderId={}", order.getId().value());
        } else {
            log.info("Order completion repeated, reply published again orderId={}", order.getId().value());
        }

        orderSagaEventPort.publishOrderCompleted(order);
        return order;
    }
}
