package com.deveyk.orderflow.payment.domain.payment.model;

import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.exception.InvalidPaymentStateException;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentErrorCode;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.shared.domain.AggregateRoot;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Optional;

// Bir siparişin ödemesi (ADR-0008); kimliği siparişinkidir. Bakiye yetmemesi exception değil DECLINED durumudur.
// Müşterisi ve tutarı olmayan VOIDED kayıt kapanış kaydıdır: authorize'dan önce gelen void'in izi (checkout-saga.md §6).
@Getter
public class Payment extends AggregateRoot<OrderId> {

    private final OrderId id;
    private final CustomerId customerId;    // kapanış kaydında null
    private final Money amount;             // kapanış kaydında null
    private PaymentStatus status;
    @Getter(AccessLevel.NONE)
    private final DeclineReason declineReason;   // sadece DECLINED iken dolu
    private final Instant createdAt;
    private Instant lastModifiedAt;

    @Builder(builderMethodName = "rehydrate", builderClassName = "Rehydrator")
    private Payment(final OrderId id,
                    final CustomerId customerId,
                    final Money amount,
                    final PaymentStatus status,
                    final DeclineReason declineReason,
                    final Instant createdAt,
                    final Instant lastModifiedAt,
                    final long version) {

        if (id == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_ID_REQUIRED);
        }

        if (status == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_STATUS_REQUIRED);
        }

        final boolean closingRecord = customerId == null && amount == null;
        if (closingRecord && status != PaymentStatus.VOIDED) {
            throw new DomainValidationException(PaymentErrorCode.CLOSING_RECORD_MISMATCH, status.name());
        }

        if (!closingRecord) {
            validateRequest(customerId, amount);
        }

        // PAYMENT_CLOSED saklanan bir sebep değildir; kapanmış ödemenin durumu VOIDED'dır.
        if (status == PaymentStatus.DECLINED && (declineReason == null || declineReason == DeclineReason.PAYMENT_CLOSED)) {
            throw new DomainValidationException(PaymentErrorCode.DECLINE_REASON_REQUIRED);
        }

        if (status != PaymentStatus.DECLINED && declineReason != null) {
            throw new DomainValidationException(PaymentErrorCode.DECLINE_REASON_NOT_ALLOWED, status.name());
        }

        if (createdAt == null || lastModifiedAt == null) {
            throw new DomainValidationException(PaymentErrorCode.TIMESTAMP_REQUIRED);
        }

        this.id = id;
        this.customerId = customerId;
        this.amount = amount;
        this.status = status;
        this.declineReason = declineReason;
        this.createdAt = createdAt;
        this.lastModifiedAt = lastModifiedAt;
        restoreVersion(version);
    }

    // Saga T3. Cüzdan yoksa (null) WALLET_NOT_FOUND, kullanılabilir bakiye yetmezse INSUFFICIENT_FUNDS ile DECLINED;
    // veri sorunu bakiyeden önce görünsün. Ret durumunda cüzdana dokunulmaz.
    public static Payment request(final OrderId orderId,
                                  final CustomerId customerId,
                                  final Money amount,
                                  final Wallet wallet,
                                  final Instant now) {

        validateRequest(customerId, amount);

        if (wallet == null) {
            return new Payment(orderId, customerId, amount, PaymentStatus.DECLINED, DeclineReason.WALLET_NOT_FOUND, now, now, 0L);
        }

        requireOwnedBy(wallet, customerId);

        if (!wallet.canHold(amount)) {
            return new Payment(orderId, customerId, amount, PaymentStatus.DECLINED, DeclineReason.INSUFFICIENT_FUNDS, now, now, 0L);
        }

        final Payment payment = new Payment(orderId, customerId, amount, PaymentStatus.AUTHORIZED, null, now, now, 0L);
        wallet.hold(amount);
        return payment;
    }

    // Authorize'dan önce gelen void (saga T3'te timeout): müşterisiz, tutarsız VOIDED kayıt. Sonra gelen authorize
    // cüzdana dokunmaz.
    public static Payment closed(final OrderId orderId, final Instant now) {
        return new Payment(orderId, null, null, PaymentStatus.VOIDED, null, now, now, 0L);
    }

    // Cüzdanda bu ödemenin blokesi var mı? Capture ve void sadece o zaman cüzdanı değiştirir; handler cüzdanı
    // ancak o zaman okur.
    public boolean holdsFunds() {
        return status == PaymentStatus.AUTHORIZED;
    }

    // Saga T4. Zaten CAPTURED ise false; VOIDED ve DECLINED capture edilemez.
    public boolean capture(final Wallet wallet, final Instant now) {

        if (status == PaymentStatus.CAPTURED) {
            return false;
        }

        requireTransition(PaymentStatus.CAPTURED, now);
        requireWallet(wallet).capture(amount);
        moveTo(PaymentStatus.CAPTURED, now);
        return true;
    }

    // Telafi C3. Bloke yoksa (VOIDED, DECLINED) hedef zaten sağlanmıştır: false. CAPTURED geri alınamaz.
    public boolean voidHold(final Wallet wallet, final Instant now) {

        if (status == PaymentStatus.VOIDED || status == PaymentStatus.DECLINED) {
            return false;
        }

        requireTransition(PaymentStatus.VOIDED, now);
        requireWallet(wallet).releaseHold(amount);
        moveTo(PaymentStatus.VOIDED, now);
        return true;
    }

    // Bu ödeme için gelen bir authorize isteğinin cevabı: DECLINED ise kendi sebebi, VOIDED ise PAYMENT_CLOSED
    // (kapanmış), AUTHORIZED / CAPTURED ise boş (bloke edilmiş).
    public Optional<DeclineReason> declineOfAuthorizeRequest() {
        return switch (status) {
            case AUTHORIZED, CAPTURED -> Optional.empty();
            case DECLINED -> Optional.of(declineReason);
            case VOIDED -> Optional.of(DeclineReason.PAYMENT_CLOSED);
        };
    }

    public Optional<DeclineReason> getDeclineReason() {
        return Optional.ofNullable(declineReason);
    }

    public boolean isClosingRecord() {
        return amount == null;
    }

    private Wallet requireWallet(final Wallet wallet) {

        if (wallet == null) {
            throw new DomainValidationException(PaymentErrorCode.WALLET_REQUIRED, customerId.value().toString(), id.value().toString());
        }

        requireOwnedBy(wallet, customerId);
        return wallet;
    }

    // Önce kontrol, sonra cüzdan, en son durum: cüzdan reddederse ödeme de değişmemiş kalır.
    private void requireTransition(final PaymentStatus target, final Instant now) {

        if (now == null) {
            throw new DomainValidationException(PaymentErrorCode.TIMESTAMP_REQUIRED);
        }

        if (!status.canTransitionTo(target)) {
            throw new InvalidPaymentStateException(id, status, target);
        }
    }

    private void moveTo(final PaymentStatus target, final Instant now) {
        this.status = target;
        this.lastModifiedAt = now;
    }

    private static void validateRequest(final CustomerId customerId, final Money amount) {

        if (customerId == null) {
            throw new DomainValidationException(PaymentErrorCode.CUSTOMER_REQUIRED);
        }

        if (amount == null) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_AMOUNT_REQUIRED);
        }

        if (!amount.isPositive()) {
            throw new DomainValidationException(PaymentErrorCode.PAYMENT_AMOUNT_MUST_BE_POSITIVE);
        }
    }

    private static void requireOwnedBy(final Wallet wallet, final CustomerId customerId) {
        if (!wallet.getId().equals(customerId)) {
            throw new DomainValidationException(PaymentErrorCode.WALLET_OWNER_MISMATCH, wallet.getId().value().toString(), customerId.value().toString());
        }
    }
}
