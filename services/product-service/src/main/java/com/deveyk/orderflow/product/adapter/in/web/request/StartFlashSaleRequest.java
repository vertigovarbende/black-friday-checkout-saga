package com.deveyk.orderflow.product.adapter.in.web.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

// Satış şimdi başlar. endsAt'in şimdiden sonra olması ve miktarın stoğu aşmaması domain'in kuralı (PRD_013, PRD_014).
public record StartFlashSaleRequest(

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        Integer quantity,

        @NotNull(message = "End time is required")
        Instant endsAt

) {

}
