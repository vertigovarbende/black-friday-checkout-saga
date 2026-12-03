package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

// Tutar JSON'da metin ("89.90"); karşılaştırma compareTo ile (ölçekten bağımsız).
@JsonIgnoreProperties(ignoreUnknown = true)
public record MoneyResponse(String amount, String currency) {

    public BigDecimal value() {
        return new BigDecimal(amount);
    }
}
