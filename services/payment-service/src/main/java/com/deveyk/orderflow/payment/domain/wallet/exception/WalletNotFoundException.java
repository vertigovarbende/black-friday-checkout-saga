package com.deveyk.orderflow.payment.domain.wallet.exception;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.shared.domain.exception.OrderflowResourceNotFoundException;

import java.io.Serial;

// REST'te 404; capture / void'de bloke edilmiş ödemenin cüzdanı yoksa kısa retry → DLT. Authorize'da exception değil,
// WALLET_NOT_FOUND ile reddedilmiş ödemedir.
public final class WalletNotFoundException extends OrderflowResourceNotFoundException {

    @Serial
    private static final long serialVersionUID = 1L;

    public WalletNotFoundException(final CustomerId customerId) {
        super(WalletErrorCode.WALLET_NOT_FOUND, customerId.value().toString());
    }
}
