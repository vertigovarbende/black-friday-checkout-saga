package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;

import java.util.Currency;
import java.util.List;

final class CheckoutSagaEntityToDomainMapper {

    private CheckoutSagaEntityToDomainMapper() {
    }

    // steps seq sırasıyla gelir.
    static CheckoutSaga toDomain(final CheckoutSagaEntity entity, final List<CheckoutSagaStepEntity> steps) {
        return CheckoutSaga.rehydrate()
                .id(new OrderId(entity.getId()))
                .customerId(new CustomerId(entity.getCustomerId()))
                .totalAmount(new Money(entity.getTotalAmount(), Currency.getInstance(entity.getCurrency())))
                .status(entity.getStatus())
                .currentStep(entity.getCurrentStep())
                .cancellationReason(entity.getCancellationReason())
                .stepDeadline(entity.getStepDeadline())
                .stepAttempts(entity.getStepAttempts())
                .cancelRequested(entity.isCancelRequested())
                .history(steps.stream().map(CheckoutSagaEntityToDomainMapper::toRecord).toList())
                .startedAt(entity.getStartedAt())
                .lastModifiedAt(entity.getLastModifiedAt())
                .version(entity.getVersion())
                .build();
    }

    private static SagaStepRecord toRecord(final CheckoutSagaStepEntity step) {
        return new SagaStepRecord(step.getStep(), step.getStatus(), step.getMessageId(), step.getFailureCode(), step.getOccurredAt());
    }
}
