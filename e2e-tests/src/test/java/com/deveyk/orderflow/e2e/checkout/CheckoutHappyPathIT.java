package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutHappyPathIT extends OrderflowEndToEndTest {

    @Test
    @DisplayName("Stok ve bakiye yeterli: sipariş COMPLETED, stok kesinleşir, ödeme tahsil edilir, tamamlanma bildirimi gider")
    void givenStockAndBalance_whenOrderPlaced_thenCompleted() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.UsbCable.ID;
        final ProductResponse productBefore = API.getProduct(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);
        assertThat(productBefore.available()).as("seed stock is used up; reset the volumes with down -v").isPositive();

        // When
        final UUID orderId = API.placeOrder(customerId, correlationId("happy-path"), productId, 1);

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo("COMPLETED");
        assertThat(order.cancellationReason()).isNull();

        // Tahsilat T4'te, siparişin tamamlanmasından önce.
        final WalletResponse walletAfter = API.getWallet(customerId);
        assertThat(walletAfter.balance().value()).isEqualByComparingTo(walletBefore.balance().value().subtract(E2eTestData.UsbCable.UNIT_PRICE));
        assertThat(walletAfter.held().value()).isEqualByComparingTo(walletBefore.held().value());

        // Stok order.completed ile kesinleşir: sipariş tamamlandıktan sonra.
        await("stock of order %s committed".formatted(orderId)).until(() -> API.getProduct(productId),
                product -> product.onHand() == productBefore.onHand() - 1 && product.reserved() == productBefore.reserved());

        final NotificationResponse notification = awaitNotification(customerId, orderId);
        assertThat(notification.type()).isEqualTo("ORDER_COMPLETED");
    }
}
