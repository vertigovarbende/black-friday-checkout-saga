package com.deveyk.orderflow.experiments.postgres.locking;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.UUID;

// Deney 13: bir üründen 1 adet ayırmanın dört yolu, her biri tek transaction. holdMs, kilit (ya da okuma) ile commit
// arasındaki ek iş: product-service'te aynı transaction'daki inbox ve outbox yazmaları.
@Component
public class StockReserver {

    private final TransactionTemplate transaction;
    private final JdbcTemplate jdbc;
    private final ExpProductRepository products;

    public StockReserver(final TransactionTemplate transaction, final JdbcTemplate jdbc, final ExpProductRepository products) {
        this.transaction = transaction;
        this.jdbc = jdbc;
        this.products = products;
    }

    Attempt reserve(final Method method, final UUID productId, final int holdMs, final int maxRetries) {
        return switch (method) {
            case NAIVE -> Attempt.once(naive(productId, holdMs));
            case OPTIMISTIC -> optimistic(productId, holdMs, maxRetries);
            case PESSIMISTIC -> Attempt.once(pessimistic(productId, holdMs));
            case CONDITIONAL -> Attempt.once(conditional(productId, holdMs));
        };
    }

    // Kilit de versiyon da yok: oku, Java'da kontrol et, mutlak değeri yaz. Aynı değeri okuyan iki istekten biri
    // diğerinin yazdığını ezer (lost update); CHECK yakalamaz, değer sınırlar içinde kalır.
    private Outcome naive(final UUID productId, final int holdMs) {
        return transaction.execute(status -> {
            final Map<String, Object> row = jdbc.queryForMap("SELECT on_hand, reserved FROM exp.products WHERE id = ?", productId);
            final int onHand = ((Number) row.get("on_hand")).intValue();
            final int reserved = ((Number) row.get("reserved")).intValue();

            if (onHand - reserved < 1) {
                return Outcome.SOLD_OUT;
            }

            hold(holdMs);
            jdbc.update("UPDATE exp.products SET reserved = ? WHERE id = ?", reserved + 1, productId);
            record(productId, Method.NAIVE);
            return Outcome.SOLD;
        });
    }

    // product-service'in yolu: commit'te UPDATE … WHERE version = ?; satır değiştiyse 0 satır → exception, rollback.
    // Servislerde tekrarı Kafka'nın bloklayan retry'ı yapar (06 §8); burada döngü.
    private Attempt optimistic(final UUID productId, final int holdMs, final int maxRetries) {
        for (int retries = 0; ; retries++) {
            try {
                final Outcome outcome = transaction.execute(status -> {
                    final ExpProduct product = products.findById(productId).orElseThrow();

                    if (product.available() < 1) {
                        return Outcome.SOLD_OUT;
                    }

                    hold(holdMs);
                    product.reserve(1);
                    record(productId, Method.OPTIMISTIC);
                    return Outcome.SOLD;
                });
                return new Attempt(outcome, retries);
            } catch (OptimisticLockingFailureException e) {
                if (retries >= maxRetries) {
                    return new Attempt(Outcome.GAVE_UP, retries);
                }
            }
        }
    }

    private Outcome pessimistic(final UUID productId, final int holdMs) {
        return transaction.execute(status -> {
            final ExpProduct product = products.findForUpdate(productId).orElseThrow();

            if (product.available() < 1) {
                return Outcome.SOLD_OUT;
            }

            hold(holdMs);
            product.reserve(1);
            record(productId, Method.PESSIMISTIC);
            return Outcome.SOLD;
        });
    }

    // Kural SQL'de: tek komut, satır kilidi UPDATE'ten commit'e kadar. Bekleyen UPDATE kilit bırakılınca WHERE'i
    // satırın yeni haliyle yeniden değerlendirir (READ COMMITTED).
    private Outcome conditional(final UUID productId, final int holdMs) {
        return transaction.execute(status -> {
            final int updated = jdbc.update("UPDATE exp.products SET reserved = reserved + 1 WHERE id = ? AND on_hand - reserved >= 1", productId);

            if (updated == 0) {
                return Outcome.SOLD_OUT;
            }

            hold(holdMs);
            record(productId, Method.CONDITIONAL);
            return Outcome.SOLD;
        });
    }

    private void record(final UUID productId, final Method method) {
        jdbc.update("INSERT INTO exp.reservations (id, product_id, method) VALUES (?, ?, ?)", UUID.randomUUID(), productId, method.name());
    }

    private static void hold(final int holdMs) {
        if (holdMs <= 0) {
            return;
        }

        try {
            Thread.sleep(holdMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while holding", e);
        }
    }
}
