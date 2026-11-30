package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.CapturePaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentNotFoundException;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class CapturePaymentUseCaseHandler implements UseCaseHandler<Payment, CapturePaymentUseCase> {

    private final PaymentReadPort paymentReadPort;
    private final PaymentSavePort paymentSavePort;
    private final WalletReadPort walletReadPort;
    private final WalletSavePort walletSavePort;
    private final PaymentSagaEventPort paymentSagaEventPort;
    private final Clock clock;

    // Ödeme yoksa not-found → kısa retry → DLT; VOIDED / DECLINED InvalidPaymentStateException → DLT. Zaten CAPTURED
    // ise cevap yeniden yayınlanır (checkout-saga.md §5).
    @Override
    @Transactional
    public Payment handle(final CapturePaymentUseCase useCase) {

        final Payment payment = paymentReadPort.findById(useCase.orderId())
                .orElseThrow(() -> new PaymentNotFoundException(useCase.orderId()));

        final Wallet wallet = payment.holdsFunds() ? loadWallet(payment) : null;

        if (payment.capture(wallet, clock.instant())) {
            paymentSavePort.update(payment);
            walletSavePort.update(wallet);
            log.info("Payment captured orderId={} amount={}", payment.getId().value(), payment.getAmount().amount().toPlainString());
        } else {
            log.info("Payment capture repeated, reply published again orderId={}", payment.getId().value());
        }

        paymentSagaEventPort.publishPaymentCaptured(payment);
        return payment;
    }

    private Wallet loadWallet(final Payment payment) {
        return walletReadPort.findById(payment.getCustomerId())
                .orElseThrow(() -> new WalletNotFoundException(payment.getCustomerId()));
    }
}
