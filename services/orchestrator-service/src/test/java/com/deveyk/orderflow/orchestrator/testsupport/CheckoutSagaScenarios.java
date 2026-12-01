package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;

import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;

// Saga'yı gerçek geçişlerle bir adıma getirir; geçmiş ve sebep tutarlı olur. Cevaplar NOW'da gelir.
// C1 stok reddiyle (INSUFFICIENT_STOCK), C2 ödeme reddiyle (PAYMENT_DECLINED), C3 T3'teki timeout'la (SAGA_TIMEOUT).
public final class CheckoutSagaScenarios {

    private CheckoutSagaScenarios() {
    }

    public static CheckoutSaga started() {
        return CheckoutSaga.start(OrchestratorValidTestData.Order.ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY, UUID.randomUUID(), NOW, POLICY);
    }

    public static CheckoutSaga at(final CheckoutSagaStep step) {

        final CheckoutSaga saga = started();
        if (step == CheckoutSagaStep.STOCK_RESERVE) {
            return saga;
        }

        if (step == CheckoutSagaStep.ORDER_CANCEL) {
            saga.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, UUID.randomUUID(), NOW, POLICY);
            return saga;
        }

        saga.onStockReserved(UUID.randomUUID(), NOW, POLICY);
        if (step == CheckoutSagaStep.PAYMENT_AUTHORIZE) {
            return saga;
        }

        if (step == CheckoutSagaStep.STOCK_RELEASE) {
            saga.onPaymentAuthorizeFailed(PaymentDeclineReason.INSUFFICIENT_FUNDS, UUID.randomUUID(), NOW, POLICY);
            return saga;
        }

        if (step == CheckoutSagaStep.PAYMENT_VOID) {
            saga.onTimeout(NOW.plus(STEP_TIMEOUT), POLICY);
            return saga;
        }

        saga.onPaymentAuthorized(UUID.randomUUID(), NOW, POLICY);
        if (step == CheckoutSagaStep.PAYMENT_CAPTURE) {
            return saga;
        }

        saga.onPaymentCaptured(UUID.randomUUID(), NOW, POLICY);
        if (step == CheckoutSagaStep.ORDER_COMPLETE) {
            return saga;
        }

        throw new IllegalArgumentException("A saga never waits at " + step);
    }

    public static CheckoutSaga completed() {
        final CheckoutSaga saga = at(CheckoutSagaStep.ORDER_COMPLETE);
        saga.onOrderCompleted(UUID.randomUUID(), NOW, POLICY);
        return saga;
    }

    public static CheckoutSaga cancelled() {
        final CheckoutSaga saga = at(CheckoutSagaStep.ORDER_CANCEL);
        saga.onOrderCancelled(UUID.randomUUID(), NOW, POLICY);
        return saga;
    }
}
