package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import java.util.Optional;

// stock.reserve.failed'in sebepleri (event-catalog.md §3). Stok ret sebepleri iptal sebebine aynen geçer;
// RESERVATION_CLOSED sadece telafide gelebilir ve iptal sebebi olmaz (checkout-saga.md §6).
public enum StockRejectionReason {

    INSUFFICIENT_STOCK(CancellationReason.INSUFFICIENT_STOCK),
    PRICE_CHANGED(CancellationReason.PRICE_CHANGED),
    UNKNOWN_PRODUCT(CancellationReason.UNKNOWN_PRODUCT),
    RESERVATION_CLOSED(null);

    private final CancellationReason cancellationReason;

    StockRejectionReason(final CancellationReason cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Optional<CancellationReason> asCancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }
}
