package com.deveyk.orderflow.product.adapter.in.web.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record FlashSaleResponse(int quantity, Instant startsAt, Instant endsAt) {

}
