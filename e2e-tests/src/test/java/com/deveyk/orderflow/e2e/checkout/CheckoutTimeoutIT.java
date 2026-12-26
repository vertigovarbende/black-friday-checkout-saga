package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.CancellationReason;
import com.deveyk.orderflow.e2e.support.E2eContract.NotificationType;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// payment-service'in connector'ı durdurulur: ödeme yapılır ama cevabı outbox'ta kalır, orchestrator'a ulaşmaz.
// orchestrator'ın connector'ı açık olduğu için telafi komutu (C3) payment-service'e gider; tutarın bırakılması
// zaman aşımının dışarıdan görünen izidir.
class CheckoutTimeoutIT extends OrderflowEndToEndTest {

    private static final Duration STEP_TIMEOUT = Duration.ofSeconds(90);

    @Test
    @DisplayName("Ödeme cevabı gelmez: T3 zaman aşımına düşer, ödeme void edilir, stok bırakılır, sipariş SAGA_TIMEOUT ile CANCELLED")
    void givenPaymentRepliesHeldBack_whenStepTimesOut_thenCompensatedAndCancelled() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.UsbCable.ID;
        final ProductResponse productBefore = getProductWithStock(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        CONNECT.pause(E2eTestData.Connectors.PAYMENT_OUTBOX);
        final UUID orderId;
        try {
            // When
            orderId = API.placeOrder(customerId, correlationId("timeout"), productId, 1);

            awaitPaymentHeld(orderId, walletBefore, E2eTestData.UsbCable.UNIT_PRICE);

            await("payment of order %s voided".formatted(orderId), STEP_TIMEOUT).until(() -> API.getWallet(customerId),
                    wallet -> wallet.held().value().compareTo(walletBefore.held().value()) == 0);

            // Cevaplar hâlâ outbox'ta: saga telafide bekliyor, sipariş henüz iptal edilmedi.
            assertThat(API.getOrder(customerId, orderId).status()).isEqualTo(OrderStatus.PENDING);
        } finally {
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
        }

        // Then
        // Geç gelen payment.authorized telafide yok sayılır; payment.voided ile C2 ve C1 çalışır.
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.cancellationReason()).isEqualTo(CancellationReason.SAGA_TIMEOUT);

        assertStockUnchanged(productBefore);
        assertWalletUnchanged(walletBefore);

        final NotificationResponse notification = awaitNotification(customerId, orderId, NotificationType.ORDER_CANCELLED);
        assertThat(notification.cancellationReason()).isEqualTo(CancellationReason.SAGA_TIMEOUT);
    }
}
