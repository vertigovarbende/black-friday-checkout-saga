package com.deveyk.orderflow.orchestrator.testsupport.builder;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.List;
import java.util.UUID;

public class StartCheckoutSagaUseCaseBuilder implements TestDataBuilder<StartCheckoutSagaUseCase> {

    private OrderId orderId;
    private CustomerId customerId;
    private Money totalAmount;
    private List<CheckoutLine> lines;
    private UUID messageId;

    // Müşterinin siparişi: bir satır, 2 × 257.40 = 514.80 TRY
    public StartCheckoutSagaUseCaseBuilder withValidValues() {
        this.orderId = OrchestratorValidTestData.Order.ORDER_ID;
        this.customerId = OrchestratorValidTestData.Customer.CUSTOMER_ID;
        this.totalAmount = OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY;
        this.lines = List.of(OrchestratorValidTestData.Order.LINE);
        this.messageId = UUID.randomUUID();
        return this;
    }

    public StartCheckoutSagaUseCaseBuilder withLines(final List<CheckoutLine> lines) {
        this.lines = lines;
        return this;
    }

    public StartCheckoutSagaUseCaseBuilder withMessageId(final UUID messageId) {
        this.messageId = messageId;
        return this;
    }

    @Override
    public StartCheckoutSagaUseCase build() {
        return new StartCheckoutSagaUseCase(orderId, customerId, totalAmount, lines, messageId);
    }
}
