package com.deveyk.orderflow.e2e.support;

// Servislerin HTTP header adları. shared-observability'deki OrderflowHeaders'ın kopyası: E2E o modüle bağlanmıyor.
// İkisi ayrışmaya başlarsa OrderflowHeaders'a geçilir.
public final class E2eHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String CORRELATION_ID = "X-Correlation-Id";

    private E2eHeaders() {
    }
}
