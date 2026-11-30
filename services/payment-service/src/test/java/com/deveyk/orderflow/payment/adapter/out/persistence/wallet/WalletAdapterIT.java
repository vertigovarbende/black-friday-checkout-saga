package com.deveyk.orderflow.payment.adapter.out.persistence.wallet;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WalletAdapterIT extends PaymentTestContainerConfiguration {

    private static final CustomerId CUSTOMER_ID = PaymentValidTestData.Customer.CUSTOMER_ID;

    @Autowired
    private WalletAdapter walletAdapter;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Cüzdan bakiye ve blokesiyle okunur; tutar para biriminin ölçeğine getirilir")
    void givenWallet_whenFindById_thenReadWithBalanceAndHeld() {
        // When
        final Wallet wallet = walletAdapter.findById(CUSTOMER_ID).orElseThrow();

        // Then
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("1000.00"));
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));
        assertThat(wallet.getVersion()).isZero();
    }

    @Test
    @DisplayName("Cüzdanı olmayan müşteri için boş döner")
    void givenUnknownCustomer_whenFindById_thenEmpty() {
        // When / Then
        assertThat(walletAdapter.findById(new CustomerId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("Okunup bloke edilen cüzdan güncellenir; optimistic lock sürümü artar")
    void givenReadAndHeldWallet_whenUpdate_thenHeldAndVersionUpdated() {
        // When
        transactionTemplate.executeWithoutResult(status -> {
            final Wallet wallet = walletAdapter.findById(CUSTOMER_ID).orElseThrow();
            wallet.hold(tryAmount("514.80"));
            walletAdapter.update(wallet);
        });

        // Then
        final Wallet found = walletAdapter.findById(CUSTOMER_ID).orElseThrow();
        assertThat(found.getHeld()).isEqualTo(tryAmount("514.80"));
        assertThat(found.available()).isEqualTo(tryAmount("485.20"));
        assertThat(found.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Değişmemiş cüzdan için UPDATE yazılmaz: sürüm artmaz (ret durumunda handler yine de update çağırır)")
    void givenUnchangedWallet_whenUpdate_thenVersionUnchanged() {
        // When
        transactionTemplate.executeWithoutResult(status -> walletAdapter.update(walletAdapter.findById(CUSTOMER_ID).orElseThrow()));

        // Then
        assertThat(walletAdapter.findById(CUSTOMER_ID).orElseThrow().getVersion()).isZero();
    }

    @Test
    @DisplayName("Okunduktan sonra başkası güncellediyse (aynı müşterinin iki siparişi) OptimisticLockingFailureException")
    void givenConcurrentUpdate_whenUpdateStaleCopy_thenOptimisticLockFailure() {
        // Given
        final Wallet stale = walletAdapter.findById(CUSTOMER_ID).orElseThrow();
        transactionTemplate.executeWithoutResult(status -> {
            final Wallet current = walletAdapter.findById(CUSTOMER_ID).orElseThrow();
            current.hold(tryAmount("100.00"));
            walletAdapter.update(current);
        });
        stale.hold(tryAmount("900.00"));

        // When / Then
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> walletAdapter.update(stale)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(walletAdapter.findById(CUSTOMER_ID).orElseThrow().getHeld()).isEqualTo(tryAmount("100.00"));
    }

    @Test
    @DisplayName("DB'nin CHECK'i ikinci güvenlik ağıdır: bloke bakiyeyi aşamaz")
    void givenHeldAboveBalance_whenWriteDirectly_thenRejectedByCheckConstraint() {
        // When / Then
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE wallets SET held = balance + 1 WHERE id = ?", CUSTOMER_ID.value()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
