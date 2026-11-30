package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartCheckoutSagaUseCaseHandler implements UseCaseHandler<CheckoutSaga, StartCheckoutSagaUseCase> {

    private final CheckoutSagaReadPort checkoutSagaReadPort;
    private final CheckoutSagaSavePort checkoutSagaSavePort;
    private final CheckoutSagaCommandPort checkoutSagaCommandPort;
    private final SagaTimeoutPolicy sagaTimeoutPolicy;
    private final Clock clock;

    // Listener'dan inbox'ın transaction'ı içinde çağrılır: inbox kaydı, saga, geçmişi ve T2'nin outbox kaydı birlikte
    // commit edilir (checkout-saga.md §1).
    @Override
    @Transactional
    public CheckoutSaga handle(final StartCheckoutSagaUseCase useCase) {

        final Optional<CheckoutSaga> existing = checkoutSagaReadPort.findById(useCase.orderId());

        // Aynı sipariş için yeni eventId'li order.created (connector'ın yeniden gönderimi): saga zaten yürüyor.
        if (existing.isPresent()) {
            log.info("Checkout saga already started, order created ignored orderId={} status={}", useCase.orderId().value(), existing.get().getStatus());
            return existing.get();
        }

        final CheckoutSaga saga = CheckoutSaga.start(useCase.orderId(), useCase.customerId(), useCase.totalAmount(), useCase.messageId(), clock.instant(), sagaTimeoutPolicy);
        checkoutSagaSavePort.create(saga);
        checkoutSagaCommandPort.send(new SagaCommand.ReserveStock(saga.getId(), useCase.lines()));

        log.info("Checkout saga started orderId={} lines={}", saga.getId().value(), useCase.lines().size());
        return saga;
    }
}
