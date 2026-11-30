package com.deveyk.orderflow.payment.adapter.out.persistence.wallet;

import com.deveyk.orderflow.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

// Satırlar seed'den gelir; cüzdan açma yok, sadece güncellenir.
@Getter
@Entity
@Table(name = "wallets")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class WalletEntity extends BaseEntity {

    // customerId
    @Id
    private UUID id;

    @Column(name = "balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Column(name = "held", nullable = false, precision = 19, scale = 4)
    private BigDecimal held;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    void applyState(final BigDecimal balance, final BigDecimal held) {
        this.balance = balance;
        this.held = held;
    }
}
