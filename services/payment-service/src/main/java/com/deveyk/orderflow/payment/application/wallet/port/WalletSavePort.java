package com.deveyk.orderflow.payment.application.wallet.port;

import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;

public interface WalletSavePort {

    // Daha önce okunmuş cüzdan. Okunduğu sürüm artık güncel değilse OptimisticLockingFailureException (aynı müşterinin
    // iki siparişi aynı anda); çağıran bir transaction içinde olmalıdır. Değişmemiş cüzdan için bir şey yazılmaz.
    void update(Wallet wallet);
}
