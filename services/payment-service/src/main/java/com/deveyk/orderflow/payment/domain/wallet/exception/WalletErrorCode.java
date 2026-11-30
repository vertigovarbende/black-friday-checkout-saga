package com.deveyk.orderflow.payment.domain.wallet.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum WalletErrorCode implements ErrorCode {

    WALLET_NOT_FOUND(
            "PAY_201",
            "WALLET_NOT_FOUND",
            "Wallet not found for customer {0}"
    ),
    WALLET_ID_REQUIRED(
            "PAY_202",
            "WALLET_ID_REQUIRED",
            "Customer id of the wallet is required"
    ),
    BALANCE_REQUIRED(
            "PAY_203",
            "BALANCE_REQUIRED",
            "Balance and held amount of the wallet are required"
    ),
    HELD_EXCEEDS_BALANCE(
            "PAY_204",
            "HELD_EXCEEDS_BALANCE",
            "Held amount {1} of wallet {0} exceeds its balance {2}"
    ),
    INSUFFICIENT_FUNDS(
            "PAY_205",
            "INSUFFICIENT_FUNDS",
            "Wallet {0} has {1} available, {2} requested"
    ),
    HELD_AMOUNT_INSUFFICIENT(
            "PAY_206",
            "HELD_AMOUNT_INSUFFICIENT",
            "Wallet {0} holds {1}, cannot release or capture {2}"
    ),
    HOLD_AMOUNT_MUST_BE_POSITIVE(
            "PAY_207",
            "HOLD_AMOUNT_MUST_BE_POSITIVE",
            "Amount to hold, release or capture must be greater than zero"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
