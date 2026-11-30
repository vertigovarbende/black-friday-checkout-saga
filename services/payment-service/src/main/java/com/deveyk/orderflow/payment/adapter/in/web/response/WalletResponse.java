package com.deveyk.orderflow.payment.adapter.in.web.response;

import lombok.Builder;

import java.util.UUID;

// held da gösterilir: lab'da blokeler (authorize → capture / void) buradan izlenir.
@Builder
public record WalletResponse(UUID customerId,
                             MoneyResponse balance,
                             MoneyResponse held,
                             MoneyResponse available) {

}
