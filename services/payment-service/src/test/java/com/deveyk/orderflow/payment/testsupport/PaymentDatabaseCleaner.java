package com.deveyk.orderflow.payment.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;

// Testler bakiyeyi değiştirdiği için (bloke, tahsilat) müşterinin cüzdanı her testten önce bilinen değerle yeniden
// yazılır: PaymentValidTestData.Customer, 1000.00 TRY, bloke yok. Lokal seed (db/seed) testlerde yüklenmez.
public class PaymentDatabaseCleaner {

    private static final String INSERT_WALLET = """
            INSERT INTO wallets (id, balance, held, currency, version, created_at, updated_at)
            VALUES (?, ?, 0, ?, 0, now(), now())
            """;

    private final JdbcTemplate jdbcTemplate;

    public PaymentDatabaseCleaner(final JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void clean() {
        jdbcTemplate.execute("TRUNCATE TABLE payments, wallets, outbox_event, inbox_event CASCADE");
        jdbcTemplate.update(INSERT_WALLET, PaymentValidTestData.Customer.ID, PaymentValidTestData.Customer.BALANCE,
                PaymentValidTestData.TRY.getCurrencyCode());
    }
}
