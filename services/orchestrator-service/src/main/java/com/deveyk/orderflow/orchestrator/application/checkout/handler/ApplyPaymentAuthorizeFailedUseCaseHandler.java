package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizeFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Component
@RequiredArgsConstructor
public class ApplyPaymentAuthorizeFailedUseCaseHandler implements UseCaseHandler<CheckoutSaga, ApplyPaymentAuthorizeFailedUseCase> {

    private final SagaReplyProcessor sagaReplyProcessor;
    private final SagaTimeoutPolicy sagaTimeoutPolicy;
    private final Clock clock;

    // Listener'dan inbox'ın transaction'ı içinde: inbox kaydı, saga, geçmiş ve sonraki komutun outbox kaydı birlikte.
    @Override
    @Transactional
    public CheckoutSaga handle(final ApplyPaymentAuthorizeFailedUseCase useCase) {
        return sagaReplyProcessor.process(useCase.orderId(), "payment.authorize.failed " + useCase.reason(),
                saga -> saga.onPaymentAuthorizeFailed(useCase.reason(), useCase.messageId(), clock.instant(), sagaTimeoutPolicy));
    }
}
