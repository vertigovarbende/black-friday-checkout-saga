package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.NotificationType;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eTestData;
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
        final ProductResponse productBefore = getProductWithStock(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        // When
        final UUID orderId = API.placeOrder(customerId, correlationId("happy-path"), productId, 1);

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.cancellationReason()).isNull();

        // Tahsilat T4'te, siparişin tamamlanmasından önce.
        assertWalletCharged(walletBefore, E2eTestData.UsbCable.UNIT_PRICE);

        // Stok order.completed ile kesinleşir: sipariş tamamlandıktan sonra.
        await("stock of order %s committed".formatted(orderId)).until(() -> API.getProduct(productId),
                product -> product.onHand() == productBefore.onHand() - 1 && product.reserved() == productBefore.reserved());

        awaitNotification(customerId, orderId, NotificationType.ORDER_COMPLETED);
    }
}
