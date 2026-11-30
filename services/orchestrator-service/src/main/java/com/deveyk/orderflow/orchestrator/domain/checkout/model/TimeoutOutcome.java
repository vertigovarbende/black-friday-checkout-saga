package com.deveyk.orderflow.orchestrator.domain.checkout.model;

// CheckoutSaga.onTimeout'un sonucu. COMPENSATION_STARTED ve RETRIED'da şimdiki adımın komutu gönderilir.
public enum TimeoutOutcome {

    NOT_DUE,                 // süre dolmamış, saga bitmiş ya da takılmış
    COMPENSATION_STARTED,    // T2 → C2, T3 → C3
    RETRIED,                 // aynı komut yeniden
    STUCK                    // deneme sınırı aşıldı; saga artık seçilmez
}
