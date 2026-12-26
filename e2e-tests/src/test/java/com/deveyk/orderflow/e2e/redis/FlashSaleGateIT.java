package com.deveyk.orderflow.e2e.redis;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.ErrorCode;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.PlaceOrderOutcome;
import com.deveyk.orderflow.e2e.support.response.FlashSaleResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class FlashSaleGateIT extends OrderflowEndToEndTest {

    private static final Duration SALE_DURATION = Duration.ofMinutes(2);
    private static final int SALE_QUANTITY = 3;
    private static final String SOLD_OUT = ErrorCode.FLASH_SALE_SOLD_OUT;

    @Test
    @DisplayName("3'lük flash sale: tam 3 sipariş kabul edilir, sonrakiler 422 ORD_024 alır; kabul edilenler iptal edilse de kapı açılmaz")
    void givenFlashSale_whenOrdersExceedQuantity_thenSoldOut() {
        // Given
        final UUID productId = E2eTestData.Keyboard.ID;
        awaitPreviousSaleEnded(productId);

        startFlashSale(productId, 1);
        placeOrdersUntil(productId, "flash-sale-warm-up", placed -> placed.getLast().isRejectedWith(SOLD_OUT));

        // When
        startFlashSale(productId, SALE_QUANTITY);
        final List<PlaceOrderOutcome> outcomes = placeOrdersUntil(productId, "flash-sale",
                placed -> placed.stream().anyMatch(PlaceOrderOutcome::isAccepted) && placed.getLast().isRejectedWith(SOLD_OUT));

        // Then
        final List<PlaceOrderOutcome> accepted = outcomes.stream()
                .filter(PlaceOrderOutcome::isAccepted)
                .toList();

        assertThat(accepted).hasSize(SALE_QUANTITY);

        // Kapı geri saymaz (09 §6).
        accepted.forEach(outcome -> assertThat(awaitFinalOrder(outcome.customerId(), outcome.orderId()).status()).isEqualTo(OrderStatus.CANCELLED));
        assertThat(placeOrder(productId, "flash-sale-after-cancel").isRejectedWith(SOLD_OUT)).isTrue();
    }

    // Önceki koşunun satışı sürüyorsa ilk satış onun tükenmiş kapısına takılır, pencere kapanmamış olur.
    private static void awaitPreviousSaleEnded(final UUID productId) {
        await("previous flash sale of product %s ended".formatted(productId), SALE_DURATION.plusSeconds(10))
                .until(() -> isOver(API.getProduct(productId).flashSale()));
    }

    // Satış yoksa null: until(supplier, predicate) null değeri predicate'e hiç vermez (Hamcrest'in TypeSafeMatcher'ı),
    // bu yüzden koşul boolean olarak beklenir.
    private static boolean isOver(final FlashSaleResponse sale) {
        return sale == null || sale.endsAt().isBefore(Instant.now());
    }

    private static void startFlashSale(final UUID productId, final int quantity) {
        API.startFlashSale(productId, quantity, Instant.now().plus(SALE_DURATION));
    }

    private static List<PlaceOrderOutcome> placeOrdersUntil(final UUID productId,
                                                            final String scenario,
                                                            final Predicate<List<PlaceOrderOutcome>> done) {

        final List<PlaceOrderOutcome> outcomes = new ArrayList<>();

        await("orders for flash sale of product %s (%s)".formatted(productId, scenario)).until(() -> {
            outcomes.add(placeOrder(productId, scenario));
            return done.test(outcomes);
        });

        return outcomes;
    }

    private static PlaceOrderOutcome placeOrder(final UUID productId, final String scenario) {

        final PlaceOrderOutcome outcome = API.tryPlaceOrder(E2eTestData.NewCustomer.next(), correlationId(scenario), productId, 1);

        assertThat(outcome.isAccepted() || outcome.isRejectedWith(SOLD_OUT))
                .as("order is either accepted or sold out: %s", outcome)
                .isTrue();

        return outcome;
    }
}
