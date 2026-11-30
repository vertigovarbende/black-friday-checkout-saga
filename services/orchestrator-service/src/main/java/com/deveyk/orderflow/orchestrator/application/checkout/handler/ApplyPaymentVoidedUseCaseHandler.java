package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentVoidedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Component
@RequiredArgsConstructor
public class ApplyPaymentVoidedUseCaseHandler implements UseCaseHandler<CheckoutSaga, ApplyPaymentVoidedUseCase> {

    private final SagaReplyProcessor sagaReplyProcessor;
    private final SagaTimeoutPolicy sagaTimeoutPolicy;
    private final Clock clock;

    // Listener'dan inbox'ın transaction'ı içinde: inbox kaydı, saga, geçmiş ve sonraki komutun outbox kaydı birlikte.
    @Override
    @Transactional
    public CheckoutSaga handle(final ApplyPaymentVoidedUseCase useCase) {
        return sagaReplyProcessor.process(useCase.orderId(), "payment.voided",
                saga -> saga.onPaymentVoided(useCase.messageId(), clock.instant(), sagaTimeoutPolicy));
    }
}
