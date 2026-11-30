package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.VoidPaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class VoidPaymentUseCaseHandler implements UseCaseHandler<Payment, VoidPaymentUseCase> {

    private final PaymentReadPort paymentReadPort;
    private final PaymentSavePort paymentSavePort;
    private final WalletReadPort walletReadPort;
    private final WalletSavePort walletSavePort;
    private final PaymentSagaEventPort paymentSagaEventPort;
    private final Clock clock;

    // Cevap her durumda yayınlanır (checkout-saga.md §5); CAPTURED ödeme InvalidPaymentStateException → DLT.
    @Override
    @Transactional
    public Payment handle(final VoidPaymentUseCase useCase) {

        final Optional<Payment> existing = paymentReadPort.findById(useCase.orderId());

        // Authorize'dan önce gelen void (saga T3'te timeout): kapanış kaydı; sonra gelen authorize cüzdana dokunmaz.
        if (existing.isEmpty()) {
            final Payment closed = Payment.closed(useCase.orderId(), clock.instant());
            paymentSavePort.create(closed);
            paymentSagaEventPort.publishPaymentVoided(closed);
            log.info("Payment void before authorize, closing record created orderId={}", closed.getId().value());
            return closed;
        }

        final Payment payment = existing.get();
        final Wallet wallet = payment.holdsFunds() ? loadWallet(payment) : null;

        if (payment.voidHold(wallet, clock.instant())) {
            paymentSavePort.update(payment);
            walletSavePort.update(wallet);
            log.info("Payment voided orderId={} amount={}", payment.getId().value(), payment.getAmount().amount().toPlainString());
        } else {
            log.info("Payment void repeated, reply published again orderId={} status={}", payment.getId().value(), payment.getStatus());
        }

        paymentSagaEventPort.publishPaymentVoided(payment);
        return payment;
    }

    private Wallet loadWallet(final Payment payment) {
        return walletReadPort.findById(payment.getCustomerId())
                .orElseThrow(() -> new WalletNotFoundException(payment.getCustomerId()));
    }
}
