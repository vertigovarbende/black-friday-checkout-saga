package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// shared-web'in hata gövdesi (06): testler sadece kodu kullanır.
@JsonIgnoreProperties(ignoreUnknown = true)
public record ErrorResponse(String code) {
}
