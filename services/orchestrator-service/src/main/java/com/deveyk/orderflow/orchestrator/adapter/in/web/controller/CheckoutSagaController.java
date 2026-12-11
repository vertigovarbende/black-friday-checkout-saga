package com.deveyk.orderflow.orchestrator.adapter.in.web.controller;

import com.deveyk.orderflow.orchestrator.adapter.in.web.facade.CheckoutSagaFacade;
import com.deveyk.orderflow.orchestrator.adapter.in.web.response.CheckoutSagaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Saga'nın durumu ve adım geçmişi, salt okunur (checkout-saga.md §4): E2E'ler saga'nın adımını buradan bekler, Faz 6'daki
// admin endpoint'i bunun üstüne kurulur. Müşteriye değil operasyona açık: X-User-Id istemez.
@RestController
@RequestMapping("/api/v1/checkout-sagas")
@RequiredArgsConstructor
class CheckoutSagaController {

    private final CheckoutSagaFacade checkoutSagaFacade;

    @GetMapping("/{orderId}")
    ResponseEntity<CheckoutSagaResponse> getCheckoutSaga(@PathVariable final UUID orderId) {
        return ResponseEntity.ok(checkoutSagaFacade.getCheckoutSaga(orderId));
    }
}
