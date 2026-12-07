package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.WalletBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.LATER;
import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentAdapterIT extends PaymentTestContainerConfiguration {

    @Autowired
    private PaymentAdapter paymentAdapter;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    @DisplayName("AUTHORIZED ödeme müşterisi, tutarı ve zamanıyla kaydedilip okunur")
    void givenAuthorized_whenCreate_thenReadBack() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withId(randomOrderId())
                .build();

        // When
        paymentAdapter.create(payment);

        // Then
        final Payment found = paymentAdapter.findById(payment.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(found.getCustomerId()).isEqualTo(PaymentValidTestData.Customer.CUSTOMER_ID);
        assertThat(found.getAmount()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
        assertThat(found.getDeclineReason()).isEmpty();
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(found.getVersion()).isZero();
    }

    @Test
    @DisplayName("DECLINED ödeme ret sebebiyle okunur")
    void givenDeclined_whenCreate_thenReadBackWithReason() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withId(randomOrderId())
                .withDecline(DeclineReason.WALLET_NOT_FOUND)
                .build();

        // When
        paymentAdapter.create(payment);

        // Then
        assertThat(paymentAdapter.findById(payment.getId()).orElseThrow().getDeclineReason()).contains(DeclineReason.WALLET_NOT_FOUND);
    }

    @Test
    @DisplayName("Kapanış kaydı müşterisiz, tutarsız VOIDED olarak okunur")
    void givenClosingRecord_whenCreate_thenReadBackWithoutCustomerAndAmount() {
        // Given
        final Payment payment = Payment.closed(randomOrderId(), NOW);

        // When
        paymentAdapter.create(payment);

        // Then
        final Payment found = paymentAdapter.findById(payment.getId()).orElseThrow();
        assertThat(found.isClosingRecord()).isTrue();
        assertThat(found.getStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(found.getCustomerId()).isNull();
    }

    @Test
    @DisplayName("Aynı sipariş için ikinci ödeme oluşturulamaz (PK = orderId)")
    void givenExistingPayment_whenCreateAgain_thenDataIntegrityViolation() {
        // Given
        final OrderId orderId = randomOrderId();
        final Payment existing = new PaymentBuilder()
                .withValidValues()
                .withId(orderId)
                .build();

        paymentAdapter.create(existing);

        // When / Then
        assertThatThrownBy(() -> paymentAdapter.create(Payment.closed(orderId, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Okunup capture edilen ödeme güncellenir; müşteri ve tutar değişmez, sürüm artar")
    void givenReadAndCaptured_whenUpdate_thenStatusAndVersionUpdated() {
        // Given
        final OrderId orderId = randomOrderId();
        final Payment authorized = new PaymentBuilder()
                .withValidValues()
                .withId(orderId)
                .build();

        paymentAdapter.create(authorized);

        // When
        transactionTemplate.executeWithoutResult(status -> {
            final Payment payment = paymentAdapter.findById(orderId).orElseThrow();
            payment.capture(heldWallet(), LATER);
            paymentAdapter.update(payment);
        });

        // Then
        final Payment found = paymentAdapter.findById(orderId).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(found.getLastModifiedAt()).isEqualTo(LATER);
        assertThat(found.getAmount()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
        assertThat(found.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Okunduktan sonra başkası güncellediyse OptimisticLockingFailureException")
    void givenConcurrentUpdate_whenUpdateStaleCopy_thenOptimisticLockFailure() {
        // Given
        final OrderId orderId = randomOrderId();
        final Payment authorized = new PaymentBuilder()
                .withValidValues()
                .withId(orderId)
                .build();

        paymentAdapter.create(authorized);
        final Payment stale = paymentAdapter.findById(orderId).orElseThrow();
        transactionTemplate.executeWithoutResult(status -> {
            final Payment current = paymentAdapter.findById(orderId).orElseThrow();
            current.voidHold(heldWallet(), LATER);
            paymentAdapter.update(current);
        });

        // When / Then
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> paymentAdapter.update(stale)))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    // Ödemenin blokesini taşıyan cüzdan (sadece domain kuralı için; cüzdan tablosuna yazılmaz).
    private static Wallet heldWallet() {
        return new WalletBuilder()
                .withValidValues()
                .withHeld(PaymentValidTestData.Order.AMOUNT_MONEY)
                .build();
    }

    private static OrderId randomOrderId() {
        return new OrderId(UUID.randomUUID());
    }
}
