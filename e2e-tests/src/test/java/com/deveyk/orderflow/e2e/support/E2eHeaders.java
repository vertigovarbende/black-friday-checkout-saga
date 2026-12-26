package com.deveyk.orderflow.e2e.support;

// Servislerin HTTP header adları. USER_ID ve CORRELATION_ID shared-observability'deki OrderflowHeaders'ın kopyası: E2E o
// modüle bağlanmıyor; ikisi ayrışmaya başlarsa OrderflowHeaders'a geçilir.
public final class E2eHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String LAST_EVENT_ID = "Last-Event-ID";

    private E2eHeaders() {
    }
}
