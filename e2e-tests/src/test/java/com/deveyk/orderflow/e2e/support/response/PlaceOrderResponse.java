package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PlaceOrderResponse(UUID orderId) {
}
