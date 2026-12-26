package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductResponse(UUID productId, int onHand, int reserved, int available, FlashSaleResponse flashSale) {
}
