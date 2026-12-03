package com.deveyk.orderflow.e2e.support.request;

import java.util.UUID;

public record OrderLineRequest(UUID productId, int quantity) {
}
