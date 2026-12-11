package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Connector'ın ya da bir task'ının durumu; trace sadece FAILED'da dolu.
@JsonIgnoreProperties(ignoreUnknown = true)
public record ConnectorStateResponse(String state, String trace) {

    // Stack trace'in sadece ilk satırı: exception ve mesajı.
    public String describe() {
        return trace == null ? state : state + ": " + trace.lines().findFirst().orElse("");
    }
}
