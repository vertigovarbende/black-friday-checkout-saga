package com.deveyk.orderflow.payment.domain.wallet.exception;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.shared.domain.exception.OrderflowBusinessRuleException;

import java.io.Serial;

// Wallet.hold'un değişmezi. Saga'daki yetersiz bakiye bu exception değildir, DECLINED ödemedir (06 §2.2):
// Payment.request önce canHold'a bakar, doğru kullanımda bu hiç fırlamaz.
public final class InsufficientFundsException extends OrderflowBusinessRuleException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InsufficientFundsException(final CustomerId customerId, final Money available, final Money requested) {
        super(WalletErrorCode.INSUFFICIENT_FUNDS, customerId.value().toString(), available.amount().toPlainString(), requested.amount().toPlainString());
    }
}
