package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;

import java.util.ArrayList;
import java.util.List;

final class CheckoutSagaDomainToEntityMapper {

    private CheckoutSagaDomainToEntityMapper() {
    }

    static CheckoutSagaEntity toNewEntity(final CheckoutSaga saga, final String correlationId) {
        return CheckoutSagaEntity.builder()
                .id(saga.getId().value())
                .customerId(saga.getCustomerId().value())
                .totalAmount(saga.getTotalAmount().amount())
                .currency(saga.getTotalAmount().currency().getCurrencyCode())
                .status(saga.getStatus())
                .currentStep(saga.getCurrentStep().orElse(null))
                .cancellationReason(saga.getCancellationReason().orElse(null))
                .stepDeadline(saga.getStepDeadline().orElse(null))
                .stepAttempts(saga.getStepAttempts())
                .cancelRequested(saga.isCancelRequested())
                .correlationId(correlationId)
                .startedAt(saga.getStartedAt())
                .lastModifiedAt(saga.getLastModifiedAt())
                .build();
    }

    // records geçmişin sonundaki yeni kayıtlar; ilki firstSeq sırasını alır.
    static List<CheckoutSagaStepEntity> toStepEntities(final OrderId sagaId, final List<SagaStepRecord> records, final int firstSeq) {

        final List<CheckoutSagaStepEntity> entities = new ArrayList<>(records.size());

        for (int i = 0; i < records.size(); i++) {
            final SagaStepRecord stepRecord = records.get(i);
            entities.add(CheckoutSagaStepEntity.builder()
                    .id(new CheckoutSagaStepKey(sagaId.value(), firstSeq + i))
                    .step(stepRecord.step())
                    .status(stepRecord.status())
                    .messageId(stepRecord.messageId())
                    .failureCode(stepRecord.failureCode())
                    .occurredAt(stepRecord.occurredAt())
                    .build());
        }

        return entities;
    }
}
