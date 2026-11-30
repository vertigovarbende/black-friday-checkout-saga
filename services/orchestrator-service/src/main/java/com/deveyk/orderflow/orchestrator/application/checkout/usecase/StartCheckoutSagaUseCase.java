package com.deveyk.orderflow.orchestrator.application.checkout.usecase;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.shared.application.UseCase;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

// order.created (saga T1). Satırlar saklanmaz, sadece T2'nin komutuna geçer; müşteri, tutar ve mesaj kimliğinin
// kuralları domain'de (CheckoutSaga.start).
public record StartCheckoutSagaUseCase(OrderId orderId,
                                       CustomerId customerId,
                                       Money totalAmount,
                                       List<CheckoutLine> lines,
                                       UUID messageId) implements UseCase {

    public StartCheckoutSagaUseCase {

        if (orderId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

        if (lines == null || lines.isEmpty() || lines.stream().anyMatch(Objects::isNull)) {
            throw new DomainValidationException(CheckoutSagaErrorCode.CHECKOUT_LINES_REQUIRED);
        }

        lines = List.copyOf(lines);
    }
}
