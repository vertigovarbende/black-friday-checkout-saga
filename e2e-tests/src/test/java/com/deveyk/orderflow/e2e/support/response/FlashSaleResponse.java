package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FlashSaleResponse(int quantity, Instant startsAt, Instant endsAt) {
}
