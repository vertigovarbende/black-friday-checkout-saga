package com.deveyk.orderflow.orchestrator.application.checkout.handler;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaCommandPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

// Saga'ya gelen her cevabın ortak işi (04 §4, Template / callback): saga'yı oku, cevabı uygula, değiştiyse kaydet ve
// yeni adımın komutunu gönder. Cevaba özgü kısım callback'tir: saga.onStockReserved(...) gibi; true ise saga değişti.
// Cevabın handler'ının transaction'ı içinde çağrılır.
@Slf4j
@Component
@RequiredArgsConstructor
public class SagaReplyProcessor {

    private final CheckoutSagaReadPort checkoutSagaReadPort;
    private final CheckoutSagaSavePort checkoutSagaSavePort;
    private final CheckoutSagaCommandPort checkoutSagaCommandPort;

    public CheckoutSaga process(final OrderId orderId, final String reply, final Predicate<CheckoutSaga> applyReply) {

        final CheckoutSaga saga = checkoutSagaReadPort.findById(orderId)
                .orElseThrow(() -> new CheckoutSagaNotFoundException(orderId));

        // Durum koruması (checkout-saga.md §5): geçilmiş adımın ya da telafide ileri adımın cevabı.
        if (!applyReply.test(saga)) {
            log.info("Checkout saga reply ignored orderId={} reply={} status={} step={}", orderId.value(), reply, saga.getStatus(), stepOf(saga));
            return saga;
        }

        checkoutSagaSavePort.update(saga);
        saga.pendingCommand().ifPresent(checkoutSagaCommandPort::send);

        log.info("Checkout saga moved orderId={} reply={} status={} step={}", orderId.value(), reply, saga.getStatus(), stepOf(saga));
        return saga;
    }

    private static String stepOf(final CheckoutSaga saga) {
        return saga.getCurrentStep().map(Enum::name).orElse("-");
    }
}
