package com.deveyk.orderflow.orchestrator.adapter.in.scheduling;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.model.SagaTimeoutResult;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplySagaTimeoutUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.FindDueCheckoutSagasUseCase;
import com.deveyk.orderflow.orchestrator.testsupport.fake.InMemoryJobLockAdapter;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SagaTimeoutJobTest extends OrderflowUnitTest {

    private static final int BATCH_SIZE = 100;

    @Mock
    private UseCaseHandler<List<DueCheckoutSaga>, FindDueCheckoutSagasUseCase> findDueCheckoutSagasUseCaseHandler;

    @Mock
    private UseCaseHandler<SagaTimeoutResult, ApplySagaTimeoutUseCase> applySagaTimeoutUseCaseHandler;

    private final InMemoryJobLockAdapter jobLock = new InMemoryJobLockAdapter();

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    private SagaTimeoutJob job;

    @BeforeEach
    void setUpJob() {
        job = new SagaTimeoutJob(findDueCheckoutSagasUseCaseHandler, applySagaTimeoutUseCaseHandler, jobLock,
                meterRegistry, BATCH_SIZE, Duration.ofSeconds(30));
    }

    @Test
    @DisplayName("Kilit boşsa tarama çalışır; orderflow.job.lock{outcome=ran} bir artar")
    void givenFreeLock_whenRun_thenSweepRunsAndCounted() {
        // Given
        Mockito.when(findDueCheckoutSagasUseCaseHandler.handle(new FindDueCheckoutSagasUseCase(BATCH_SIZE)))
                .thenReturn(List.of());

        // When
        final int due = job.run();

        // Then
        assertThat(due).isZero();
        assertThat(lockCount("ran")).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Kilidi başka bir replika tutuyorsa tur atlanır: saga'lar aranmaz, orderflow.job.lock{outcome=skipped} bir artar")
    void givenLockHeldByAnotherReplica_whenRun_thenSweepSkippedAndCounted() {
        // Given
        jobLock.holdByAnotherReplica(SagaTimeoutJob.JOB);

        // When
        final int due = job.run();

        // Then
        assertThat(due).isZero();
        assertThat(lockCount("skipped")).isEqualTo(1.0);

        // Verify
        Mockito.verifyNoInteractions(findDueCheckoutSagasUseCaseHandler, applySagaTimeoutUseCaseHandler);
    }

    private double lockCount(final String outcome) {
        return meterRegistry.counter(SagaTimeoutJob.LOCK_COUNTER, "job", SagaTimeoutJob.JOB, "outcome", outcome).count();
    }
}
