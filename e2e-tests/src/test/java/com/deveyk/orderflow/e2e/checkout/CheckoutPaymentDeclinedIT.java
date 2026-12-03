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

class CheckoutPaymentDeclinedIT extends OrderflowEndToEndTest {

    @Test
    @DisplayName("Bakiye yetmez: ayrılan stok bırakılır (C2), sipariş PAYMENT_DECLINED ile CANCELLED, iptal bildirimi gider")
    void givenNotEnoughBalance_whenOrderPlaced_thenStockReleasedAndCancelled() {
        // Given
        final UUID customerId = E2eTestData.LowBalanceCustomer.ID;
        final UUID productId = E2eTestData.Headphones.ID;
        final ProductResponse productBefore = API.getProduct(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);
        assertThat(productBefore.available()).as("seed stock is used up; reset the volumes with down -v").isPositive();
        assertThat(walletBefore.available().value()).isLessThan(E2eTestData.Headphones.UNIT_PRICE);

        // When
        final UUID orderId = API.placeOrder(customerId, correlationId("payment-declined"), productId, 1);

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo("CANCELLED");
        assertThat(order.cancellationReason()).isEqualTo("PAYMENT_DECLINED");

        // C2 siparişin iptalinden (C1) önce: stok T2'deki haline dönmüş olmalı.
        final ProductResponse productAfter = API.getProduct(productId);
        assertThat(productAfter.onHand()).isEqualTo(productBefore.onHand());
        assertThat(productAfter.reserved()).isEqualTo(productBefore.reserved());

        final WalletResponse walletAfter = API.getWallet(customerId);
        assertThat(walletAfter.balance().value()).isEqualByComparingTo(walletBefore.balance().value());
        assertThat(walletAfter.held().value()).isEqualByComparingTo(walletBefore.held().value());

        final NotificationResponse notification = awaitNotification(customerId, orderId);
        assertThat(notification.type()).isEqualTo("ORDER_CANCELLED");
        assertThat(notification.cancellationReason()).isEqualTo("PAYMENT_DECLINED");
    }
}
