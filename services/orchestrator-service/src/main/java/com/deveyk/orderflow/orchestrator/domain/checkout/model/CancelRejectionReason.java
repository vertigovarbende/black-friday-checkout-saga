package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// checkout.cancel.rejected'in sebepleri (event-catalog.md §3).
public enum CancelRejectionReason {

    ALREADY_CAPTURED,   // capture komutu gönderildi (T4 / T5)
    ALREADY_COMPLETED   // saga tamamlandı
}
