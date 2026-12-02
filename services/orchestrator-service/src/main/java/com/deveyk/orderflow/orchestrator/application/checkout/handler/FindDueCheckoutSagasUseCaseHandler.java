package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.FindDueCheckoutSagasUseCase;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FindDueCheckoutSagasUseCaseHandler implements UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> {

    private final CheckoutSagaReadPort checkoutSagaReadPort;
    private final Clock clock;

    // Read-only: replica'dan okunur (ADR-0011). Replica geride kalıp işlenmiş bir saga'yı döndürse de zararı yok:
    // ApplySagaTimeoutUseCaseHandler saga'yı primary'den yeniden okur, süresi dolmamışsa NOT_DUE.
    @Override
    @Transactional(readOnly = true)
    public List<DueCheckoutSaga> handle(final FindDueCheckoutSagasUseCase useCase) {
        return checkoutSagaReadPort.findDue(clock.instant(), useCase.limit());
    }
}
