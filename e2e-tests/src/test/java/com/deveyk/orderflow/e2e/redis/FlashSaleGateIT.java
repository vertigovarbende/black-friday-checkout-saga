package com.deveyk.orderflow.e2e.redis;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.ErrorCode;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.PlaceOrderOutcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FlashSaleGateIT extends OrderflowEndToEndTest {

    private static final int SALE_QUANTITY = 3;
    private static final String SOLD_OUT = ErrorCode.FLASH_SALE_SOLD_OUT;

    @Test
    @DisplayName("3'lük flash sale: tam 3 sipariş kabul edilir, sonrakiler 422 ORD_024 alır; kabul edilenler iptal edilse de kapı açılmaz")
    void givenFlashSale_whenOrdersExceedQuantity_thenSoldOut() {
        // Given
        final UUID productId = E2eTestData.Keyboard.ID;
        awaitNoRunningFlashSale(productId);
        startSoldOutFlashSale(productId);

        // When
        startFlashSale(productId, SALE_QUANTITY);
        final List<PlaceOrderOutcome> outcomes = placeFlashSaleOrdersUntil(productId, "flash-sale", ACCEPTED_OR_SOLD_OUT,
                placed -> placed.stream().anyMatch(PlaceOrderOutcome::isAccepted) && placed.getLast().isRejectedWith(SOLD_OUT));

        // Then
        final List<PlaceOrderOutcome> accepted = outcomes.stream()
                .filter(PlaceOrderOutcome::isAccepted)
                .toList();

        assertThat(accepted).hasSize(SALE_QUANTITY);

        // Kapı geri saymaz (09 §6).
        accepted.forEach(outcome -> assertThat(awaitFinalOrder(outcome.customerId(), outcome.orderId()).status()).isEqualTo(OrderStatus.CANCELLED));
        assertThat(tryPlaceOrderAsNewCustomer(productId, "flash-sale-after-cancel").isRejectedWith(SOLD_OUT)).isTrue();
    }
}
