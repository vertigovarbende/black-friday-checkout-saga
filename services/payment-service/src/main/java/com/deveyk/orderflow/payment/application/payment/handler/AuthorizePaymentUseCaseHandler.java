package com.deveyk.orderflow.payment.application.payment.handler;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSagaEventPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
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
public class AuthorizePaymentUseCaseHandler implements UseCaseHandler<Payment, AuthorizePaymentUseCase> {

    private final PaymentReadPort paymentReadPort;
    private final PaymentSavePort paymentSavePort;
    private final WalletReadPort walletReadPort;
    private final WalletSavePort walletSavePort;
    private final PaymentSagaEventPort paymentSagaEventPort;
    private final Clock clock;

    // Listener'dan inbox'ın transaction'ı içinde çağrılır: inbox kaydı, ödeme, cüzdan ve cevabın outbox kaydı birlikte
    // commit edilir.
    @Override
    @Transactional
    public Payment handle(final AuthorizePaymentUseCase useCase) {

        final Optional<Payment> existing = paymentReadPort.findById(useCase.orderId());

        // Aynı niyet farklı eventId ile (durum koruması, checkout-saga.md §5): durum değişmez, cevap yeniden yayınlanır.
        if (existing.isPresent()) {
            final Payment payment = existing.get();
            publishReply(payment);
            log.info("Payment authorize request repeated, reply published again orderId={} status={}", payment.getId().value(), payment.getStatus());
            return payment;
        }

        final Optional<Wallet> wallet = walletReadPort.findById(useCase.customerId());

        final Payment payment = Payment.request(useCase.orderId(), useCase.customerId(), useCase.amount(), wallet.orElse(null), clock.instant());
        paymentSavePort.create(payment);
        wallet.ifPresent(walletSavePort::update);   // ret durumunda değişmemiştir
        publishReply(payment);

        log.info("Payment authorize requested orderId={} status={} decline={}", payment.getId().value(),
                payment.getStatus(), payment.getDeclineReason().map(Enum::name).orElse(null));
        return payment;
    }

    private void publishReply(final Payment payment) {
        payment.declineOfAuthorizeRequest().ifPresentOrElse(
                reason -> paymentSagaEventPort.publishPaymentAuthorizeFailed(payment.getId(), reason),
                () -> paymentSagaEventPort.publishPaymentAuthorized(payment)
        );
    }
}
