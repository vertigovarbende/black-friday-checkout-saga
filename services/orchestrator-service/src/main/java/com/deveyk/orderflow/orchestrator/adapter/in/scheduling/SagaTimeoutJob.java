package com.deveyk.orderflow.orchestrator.adapter.in.scheduling;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.model.SagaTimeoutResult;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplySagaTimeoutUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.FindDueCheckoutSagasUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

// Saga timeout'u (checkout-saga.md §6): süresi geçmiş saga'ları bulur, her birini kendi transaction'ında handler'a
// verir. İş yapmaz; sınır işleri burada: MDC'ye saga'nın korelasyonu, takılan saga'nın metriği. Kilit yok: iki replika
// aynı saga'yı seçerse biri optimistic lock hatası alır ya da saga'yı süresi dolmamış görür (ROADMAP Faz 7).
@Slf4j
@Component
public class SagaTimeoutJob {

    static final String STUCK_COUNTER = "orderflow.saga.stuck";

    private final UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> findDueCheckoutSagasUseCaseHandler;
    private final UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> applySagaTimeoutUseCaseHandler;
    private final MeterRegistry meterRegistry;
    private final int batchSize;

    public SagaTimeoutJob(final UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> findDueCheckoutSagasUseCaseHandler,
                          final UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> applySagaTimeoutUseCaseHandler,
                          final MeterRegistry meterRegistry,
                          @Value("${orderflow.saga.timeout-job.batch-size:100}") final int batchSize) {

        this.findDueCheckoutSagasUseCaseHandler = findDueCheckoutSagasUseCaseHandler;
        this.applySagaTimeoutUseCaseHandler = applySagaTimeoutUseCaseHandler;
        this.meterRegistry = meterRegistry;
        this.batchSize = batchSize;
    }

    // Batch dolarsa kalanlar bir sonraki taramada. Bir saga'nın hatası diğerlerini durdurmaz.
    @Scheduled(
            fixedDelayString = "${orderflow.saga.timeout-job.interval:5s}",
            initialDelayString = "${orderflow.saga.timeout-job.initial-delay:5s}"
    )
    public int run() {

        final List<DueCheckoutSaga> dueSagas = findDueCheckoutSagasUseCaseHandler.handle(new FindDueCheckoutSagasUseCase(batchSize));
        dueSagas.forEach(this::applyTimeout);

        if (!dueSagas.isEmpty()) {
            log.info("Saga timeout sweep expired={}", dueSagas.size());
        }

        return dueSagas.size();
    }

    private void applyTimeout(final DueCheckoutSaga dueSaga) {

        final String orderId = dueSaga.orderId().value().toString();
        MDC.put(MdcKeys.AGGREGATE_ID, orderId);

        if (dueSaga.correlationId() != null) {
            MDC.put(MdcKeys.CORRELATION_ID, dueSaga.correlationId());
        }

        try {
            final SagaTimeoutResult result = applySagaTimeoutUseCaseHandler.handle(new ApplySagaTimeoutUseCase(dueSaga.orderId()));

            if (result.outcome() == TimeoutOutcome.STUCK) {
                final String step = result.saga().getCurrentStep().map(Enum::name).orElse("-");
                meterRegistry.counter(STUCK_COUNTER, "step", step).increment();
            }

        } catch (final OptimisticLockingFailureException e) {
            // Taramayla handler arasında cevap geldi; saga bir sonraki taramada yeniden değerlendirilir.
            log.info("Checkout saga changed while timing out, will be checked again orderId={}", orderId);
        } catch (final RuntimeException e) {
            log.error("Checkout saga timeout failed orderId={}", orderId, e);
        } finally {
            MDC.remove(MdcKeys.AGGREGATE_ID);
            MDC.remove(MdcKeys.CORRELATION_ID);
        }
    }
}
