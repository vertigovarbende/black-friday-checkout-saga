package com.deveyk.orderflow.orchestrator.testsupport.builder;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// Rehydrate yolu: DB'den okunan saga'nın kuralları. Geçişler için CheckoutSagaScenarios.
public class CheckoutSagaBuilder implements TestDataBuilder<CheckoutSaga> {

    private OrderId id;
    private CustomerId customerId;
    private Money totalAmount;
    private SagaStatus status;
    private CheckoutSagaStep currentStep;
    private CancellationReason cancellationReason;
    private Instant stepDeadline;
    private int stepAttempts;
    private boolean cancelRequested;
    private List<SagaStepRecord> history;
    private Instant startedAt;
    private Instant lastModifiedAt;
    private long version;

    // RUNNING · T2: order.created geldi, stock.reserve.requested'ın cevabı bekleniyor
    public CheckoutSagaBuilder withValidValues() {
        final Instant now = OrchestratorValidTestData.NOW;
        this.id = OrchestratorValidTestData.Order.ORDER_ID;
        this.customerId = OrchestratorValidTestData.Customer.CUSTOMER_ID;
        this.totalAmount = OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY;
        this.status = SagaStatus.RUNNING;
        this.currentStep = CheckoutSagaStep.STOCK_RESERVE;
        this.cancellationReason = null;
        this.stepDeadline = OrchestratorValidTestData.POLICY.deadlineFrom(now);
        this.stepAttempts = 1;
        this.cancelRequested = false;
        this.history = List.of(SagaStepRecord.succeeded(CheckoutSagaStep.ORDER_CREATED, UUID.randomUUID(), now),
                SagaStepRecord.started(CheckoutSagaStep.STOCK_RESERVE, now));
        this.startedAt = now;
        this.lastModifiedAt = now;
        this.version = 0L;
        return this;
    }

    public CheckoutSagaBuilder withId(final OrderId id) {
        this.id = id;
        return this;
    }

    public CheckoutSagaBuilder withTotalAmount(final Money totalAmount) {
        this.totalAmount = totalAmount;
        return this;
    }

    public CheckoutSagaBuilder withStatus(final SagaStatus status) {
        this.status = status;
        return this;
    }

    public CheckoutSagaBuilder withCurrentStep(final CheckoutSagaStep currentStep) {
        this.currentStep = currentStep;
        return this;
    }

    public CheckoutSagaBuilder withCancellationReason(final CancellationReason cancellationReason) {
        this.cancellationReason = cancellationReason;
        return this;
    }

    public CheckoutSagaBuilder withStepDeadline(final Instant stepDeadline) {
        this.stepDeadline = stepDeadline;
        return this;
    }

    public CheckoutSagaBuilder withStepAttempts(final int stepAttempts) {
        this.stepAttempts = stepAttempts;
        return this;
    }

    public CheckoutSagaBuilder withHistory(final List<SagaStepRecord> history) {
        this.history = history;
        return this;
    }

    public CheckoutSagaBuilder withCancelRequested(final boolean cancelRequested) {
        this.cancelRequested = cancelRequested;
        return this;
    }

    public CheckoutSagaBuilder withVersion(final long version) {
        this.version = version;
        return this;
    }

    @Override
    public CheckoutSaga build() {
        return CheckoutSaga.rehydrate()
                .id(this.id)
                .customerId(this.customerId)
                .totalAmount(this.totalAmount)
                .status(this.status)
                .currentStep(this.currentStep)
                .cancellationReason(this.cancellationReason)
                .stepDeadline(this.stepDeadline)
                .stepAttempts(this.stepAttempts)
                .cancelRequested(this.cancelRequested)
                .history(this.history)
                .startedAt(this.startedAt)
                .lastModifiedAt(this.lastModifiedAt)
                .version(this.version)
                .build();
    }
}
