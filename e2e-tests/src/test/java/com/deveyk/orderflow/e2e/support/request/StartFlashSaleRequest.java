package com.deveyk.orderflow.e2e.support.request;

import java.time.Instant;

public record StartFlashSaleRequest(int quantity, Instant endsAt) {

}
