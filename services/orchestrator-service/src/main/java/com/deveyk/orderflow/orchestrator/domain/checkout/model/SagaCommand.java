package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;

import java.util.List;

// Saga'nın gönderdiği komutlar (event-catalog.md §2). Hangi mesaja dönüştükleri komut adapter'ında.
public sealed interface SagaCommand {

    OrderId orderId();

    // T2
    record ReserveStock(OrderId orderId, List<CheckoutLine> lines) implements SagaCommand {

        public ReserveStock {
            lines = List.copyOf(lines);
        }

    }

    // T3
    record AuthorizePayment(OrderId orderId, CustomerId customerId, Money amount) implements SagaCommand {

    }

    // T4
    record CapturePayment(OrderId orderId) implements SagaCommand {
    }

    // T5
    record CompleteOrder(OrderId orderId) implements SagaCommand {
    }

    // C1
    record CancelOrder(OrderId orderId, CancellationReason reason) implements SagaCommand {
    }

    // C2
    record ReleaseStock(OrderId orderId) implements SagaCommand {
    }

    // C3
    record VoidPayment(OrderId orderId) implements SagaCommand {
    }

}
