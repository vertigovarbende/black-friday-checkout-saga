package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.model.SagaTimeoutResult;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplySagaTimeoutUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApplySagaTimeoutUseCaseHandler implements UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> {

    private final CheckoutSagaReadPort checkoutSagaReadPort;
    private final CheckoutSagaSavePort checkoutSagaSavePort;
    private final CheckoutSagaCommandPort checkoutSagaCommandPort;
    private final SagaTimeoutPolicy sagaTimeoutPolicy;
    private final Clock clock;

    // Her saga kendi transaction'ında: saga, geçmiş ve komutun outbox kaydı birlikte commit edilir.
    @Override
    @Transactional
    public SagaTimeoutResult handle(final ApplySagaTimeoutUseCase useCase) {

        final CheckoutSaga saga = checkoutSagaReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new CheckoutSagaNotFoundException(useCase.orderId()));

        final String timedOutStep = saga.getCurrentStep().map(Enum::name).orElse("-");
        final int attempts = saga.getStepAttempts();
        final TimeoutOutcome outcome = saga.onTimeout(clock.instant(), sagaTimeoutPolicy);

        // Zamanlayıcı seçtikten sonra cevap geldi ya da saga bitti
        if (outcome == TimeoutOutcome.NOT_DUE) {
            return new SagaTimeoutResult(saga, outcome);
        }

        checkoutSagaSavePort.update(saga);

        if (outcome == TimeoutOutcome.STUCK) {
            log.error("Checkout saga stuck, step will not be sent again orderId={} step={} attempts={}", saga.getId().value(), timedOutStep, attempts);
            return new SagaTimeoutResult(saga, outcome);
        }

        saga.pendingCommand().ifPresent(checkoutSagaCommandPort::send);
        log.warn("Checkout saga step timed out orderId={} step={} attempts={} outcome={} nextStep={}", saga.getId().value(),
                timedOutStep, attempts, outcome, saga.getCurrentStep().map(Enum::name).orElse("-"));
        return new SagaTimeoutResult(saga, outcome);
    }
}
