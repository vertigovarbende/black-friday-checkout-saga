package com.deveyk.orderflow.orchestrator.adapter.in.scheduling;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.model.SagaTimeoutResult;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplySagaTimeoutUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.FindDueCheckoutSagasUseCase;
import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockOutcome;
import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;
import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;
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

import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
public class SagaTimeoutJob {

    static final String STUCK_COUNTER = "orderflow.saga.stuck";
    static final String LOCK_COUNTER = "orderflow.job.lock";
    static final String JOB = "saga-timeout-job";

    private final UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> findDueCheckoutSagasUseCaseHandler;
    private final UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> applySagaTimeoutUseCaseHandler;
    private final JobLockPort jobLockPort;
    private final MeterRegistry meterRegistry;
    private final int batchSize;
    private final Duration lockTtl;

    public SagaTimeoutJob(final UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> findDueCheckoutSagasUseCaseHandler,
                          final UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> applySagaTimeoutUseCaseHandler,
                          final JobLockPort jobLockPort,
                          final MeterRegistry meterRegistry,
                          @Value("${orderflow.saga.timeout-job.batch-size:100}") final int batchSize,
                          @Value("${orderflow.saga.timeout-job.lock-ttl:30s}") final Duration lockTtl) {

        this.findDueCheckoutSagasUseCaseHandler = findDueCheckoutSagasUseCaseHandler;
        this.applySagaTimeoutUseCaseHandler = applySagaTimeoutUseCaseHandler;
        this.jobLockPort = jobLockPort;
        this.meterRegistry = meterRegistry;
        this.batchSize = batchSize;
        this.lockTtl = lockTtl;
    }

    // Batch dolarsa kalanlar bir sonraki taramada. Bir saga'nın hatası diğerlerini durdurmaz.
    @Scheduled(
            fixedDelayString = "${orderflow.saga.timeout-job.interval:5s}",
            initialDelayString = "${orderflow.saga.timeout-job.initial-delay:5s}"
    )
    public int run() {

        final JobLockResult<Integer> result = jobLockPort.runExclusively(JOB, lockTtl, this::sweep);
        meterRegistry.counter(LOCK_COUNTER, "job", JOB, "outcome", result.outcome().name().toLowerCase(Locale.ROOT)).increment();

        if (result.outcome() == JobLockOutcome.SKIPPED) {
            log.debug("Saga timeout sweep skipped: another replica holds the lock");
            return 0;
        }

        return result.value();
    }

    private int sweep() {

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
            log.info("Checkout saga changed while timing out, will be checked again orderId={}", orderId);
        } catch (final RuntimeException e) {
            log.error("Checkout saga timeout failed orderId={}", orderId, e);
        } finally {
            MDC.remove(MdcKeys.AGGREGATE_ID);
            MDC.remove(MdcKeys.CORRELATION_ID);
        }
    }
}
