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

class CheckoutStockRejectedIT extends OrderflowEndToEndTest {

    @Test
    @DisplayName("Stok yetmez: sipariş INSUFFICIENT_STOCK ile CANCELLED, stok ve cüzdan değişmez, iptal bildirimi gider")
    void givenNotEnoughStock_whenOrderPlaced_thenCancelled() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.GameConsole.ID;
        final ProductResponse productBefore = API.getProduct(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        // When
        final UUID orderId = API.placeOrder(customerId, correlationId("stock-rejected"), productId, productBefore.available() + 1);

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo("CANCELLED");
        assertThat(order.cancellationReason()).isEqualTo("INSUFFICIENT_STOCK");

        // Ret T2'de: hiçbir ürüne dokunulmaz, ödeme adımına gelinmez.
        final ProductResponse productAfter = API.getProduct(productId);
        assertThat(productAfter.onHand()).isEqualTo(productBefore.onHand());
        assertThat(productAfter.reserved()).isEqualTo(productBefore.reserved());

        final WalletResponse walletAfter = API.getWallet(customerId);
        assertThat(walletAfter.balance().value()).isEqualByComparingTo(walletBefore.balance().value());
        assertThat(walletAfter.held().value()).isEqualByComparingTo(walletBefore.held().value());

        final NotificationResponse notification = awaitNotification(customerId, orderId);
        assertThat(notification.type()).isEqualTo("ORDER_CANCELLED");
        assertThat(notification.cancellationReason()).isEqualTo("INSUFFICIENT_STOCK");
    }
}
