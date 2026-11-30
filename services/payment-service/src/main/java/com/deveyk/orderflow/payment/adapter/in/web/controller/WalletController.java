package com.deveyk.orderflow.payment.adapter.in.web.controller;

import com.deveyk.orderflow.payment.adapter.in.web.facade.WalletFacade;
import com.deveyk.orderflow.payment.adapter.in.web.response.WalletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Admin endpoint'i: X-User-Id istenmez (02 §4.1). Cüzdan açma ve bakiye yükleme yok; cüzdanlar seed'den gelir.
@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
class WalletController {

    static final String WALLET_PATH = "/{customerId}";

    private final WalletFacade walletFacade;

    @GetMapping(WALLET_PATH)
    ResponseEntity<WalletResponse> getWallet(@PathVariable final UUID customerId) {
        return ResponseEntity.ok(walletFacade.getWallet(customerId));
    }
}
