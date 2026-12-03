package com.deveyk.orderflow.e2e.support.request;

import java.util.List;

// POST /api/v1/orders
public record PlaceOrderRequest(List<OrderLineRequest> lines) {
}
