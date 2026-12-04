package com.deveyk.orderflow.orchestrator.adapter.in.web.mapper;

import com.deveyk.orderflow.orchestrator.adapter.in.web.response.CheckoutSagaResponse;
import com.deveyk.orderflow.orchestrator.adapter.in.web.response.MoneyResponse;
import com.deveyk.orderflow.orchestrator.adapter.in.web.response.SagaStepResponse;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;

public final class CheckoutSagaToResponseMapper {

    private CheckoutSagaToResponseMapper() {
    }

    public static CheckoutSagaResponse toCheckoutSagaResponse(final CheckoutSaga saga) {
        return CheckoutSagaResponse.builder()
                .orderId(saga.getId().value())
                .customerId(saga.getCustomerId().value())
                .totalAmount(toMoneyResponse(saga.getTotalAmount()))
                .status(saga.getStatus().name())
                .currentStep(saga.getCurrentStep().map(Enum::name).orElse(null))
                .cancelRequested(saga.isCancelRequested())
                .cancellationReason(saga.getCancellationReason().map(Enum::name).orElse(null))
                .stepDeadline(saga.getStepDeadline().orElse(null))
                .stepAttempts(saga.getStepAttempts())
                .startedAt(saga.getStartedAt())
                .lastModifiedAt(saga.getLastModifiedAt())
                .history(saga.getHistory().stream().map(CheckoutSagaToResponseMapper::toStepResponse).toList())
                .build();
    }

    private static SagaStepResponse toStepResponse(final SagaStepRecord stepRecord) {
        return SagaStepResponse.builder()
                .step(stepRecord.step().name())
                .label(stepRecord.step().label())
                .status(stepRecord.status().name())
                .messageId(stepRecord.messageId())
                .failureCode(stepRecord.failureCode())
                .occurredAt(stepRecord.occurredAt())
                .build();
    }

    private static MoneyResponse toMoneyResponse(final Money money) {
        return MoneyResponse.builder()
                .amount(money.amount().toPlainString())
                .currency(money.currency().getCurrencyCode())
                .build();
    }
}
