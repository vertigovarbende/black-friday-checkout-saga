package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaEventPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyCheckoutCancelRequestedUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancelRequestOutcome;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

// SagaReplyProcessor'ı kullanmaz: istek bir cevap değil, komut da göndermez. Kabulde saga yoldaki cevabı bekler
// (telafiyi o başlatır); retten sonra checkout.cancel.rejected yayınlanır.
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplyCheckoutCancelRequestedUseCaseHandler implements UseCaseHandler<CheckoutSaga, ApplyCheckoutCancelRequestedUseCase> {

    private final CheckoutSagaReadPort checkoutSagaReadPort;
    private final CheckoutSagaSavePort checkoutSagaSavePort;
    private final CheckoutSagaEventPort checkoutSagaEventPort;
    private final Clock clock;

    // İstek order.created'dan önce gelebilir (farklı topic'ler): saga yoksa not-found → kısa retry (§4, ADR-0010).
    // Listener'dan inbox'ın transaction'ı içinde.
    @Override
    @Transactional
    public CheckoutSaga handle(final ApplyCheckoutCancelRequestedUseCase useCase) {

        final CheckoutSaga saga = checkoutSagaReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new CheckoutSagaNotFoundException(useCase.orderId()));

        final CancelRequestOutcome outcome = saga.onCancelRequested(useCase.messageId(), clock.instant());

        if (outcome == CancelRequestOutcome.IGNORED) {
            log.info("Checkout cancel request ignored orderId={} status={} step={}", useCase.orderId().value(), saga.getStatus(), stepOf(saga));
            return saga;
        }

        checkoutSagaSavePort.update(saga);

        if (outcome == CancelRequestOutcome.ACCEPTED) {
            log.info("Checkout cancel request accepted orderId={} step={}", useCase.orderId().value(), stepOf(saga));
            return saga;
        }

        // Geriye ret kalır: sebebiyle duyurulur.
        final CancelRejectionReason reason = outcome.rejectionReason().orElseThrow();
        checkoutSagaEventPort.publishCancelRejected(saga, reason);
        log.info("Checkout cancel request rejected orderId={} reason={} status={} step={}", useCase.orderId().value(), reason, saga.getStatus(), stepOf(saga));
        return saga;
    }

    private static String stepOf(final CheckoutSaga saga) {
        return saga.getCurrentStep().map(Enum::name).orElse("-");
    }
}
