package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReserveFailedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaTimeoutPolicy;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Component
@RequiredArgsConstructor
public class ApplyStockReserveFailedUseCaseHandler implements UseCaseHandler<CheckoutSaga, ApplyStockReserveFailedUseCase> {

    private final SagaReplyProcessor sagaReplyProcessor;
    private final SagaTimeoutPolicy sagaTimeoutPolicy;
    private final Clock clock;

    // Listener'dan inbox'ın transaction'ı içinde: inbox kaydı, saga, geçmiş ve sonraki komutun outbox kaydı birlikte.
    @Override
    @Transactional
    public CheckoutSaga handle(final ApplyStockReserveFailedUseCase useCase) {
        return sagaReplyProcessor.process(useCase.orderId(), "stock.reserve.failed " + useCase.reason(),
                saga -> saga.onStockReserveFailed(useCase.reason(), useCase.messageId(), clock.instant(), sagaTimeoutPolicy));
    }
}
