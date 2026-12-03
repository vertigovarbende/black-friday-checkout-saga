package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// payment-service'in connector'ı durdurulur: ödeme yapılır ama cevabı outbox'ta kalır, orchestrator'a ulaşmaz.
// orchestrator'ın connector'ı açık olduğu için telafi komutu (C3) payment-service'e gider; tutarın bırakılması
// zaman aşımının dışarıdan görünen izidir.
class CheckoutTimeoutIT extends OrderflowEndToEndTest {

    // orderflow.saga.step-timeout (30 s) + SagaTimeoutJob'un aralığı (5 s) + pay
    private static final Duration STEP_TIMEOUT = Duration.ofSeconds(90);

    @Test
    @DisplayName("Ödeme cevabı gelmez: T3 zaman aşımına düşer, ödeme void edilir, stok bırakılır, sipariş SAGA_TIMEOUT ile CANCELLED")
    void givenPaymentRepliesHeldBack_whenStepTimesOut_thenCompensatedAndCancelled() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.UsbCable.ID;
        final ProductResponse productBefore = API.getProduct(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);
        final BigDecimal heldBefore = walletBefore.held().value();
        assertThat(productBefore.available()).as("seed stock is used up; reset the volumes with down -v").isPositive();

        CONNECT.pause(E2eTestData.Connectors.PAYMENT_OUTBOX);
        final UUID orderId;
        try {
            // When
            orderId = API.placeOrder(customerId, correlationId("timeout"), productId, 1);

            await("payment of order %s held".formatted(orderId)).until(() -> API.getWallet(customerId),
                    wallet -> wallet.held().value().compareTo(heldBefore.add(E2eTestData.UsbCable.UNIT_PRICE)) == 0);

            await("payment of order %s voided".formatted(orderId), STEP_TIMEOUT).until(() -> API.getWallet(customerId),
                    wallet -> wallet.held().value().compareTo(heldBefore) == 0);

            // Cevaplar hâlâ outbox'ta: saga telafide bekliyor, sipariş henüz iptal edilmedi.
            assertThat(API.getOrder(customerId, orderId).status()).isEqualTo("PENDING");
        } finally {
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
        }

        // Then
        // Geç gelen payment.authorized telafide yok sayılır; payment.voided ile C2 ve C1 çalışır.
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo("CANCELLED");
        assertThat(order.cancellationReason()).isEqualTo("SAGA_TIMEOUT");

        final ProductResponse productAfter = API.getProduct(productId);
        assertThat(productAfter.onHand()).isEqualTo(productBefore.onHand());
        assertThat(productAfter.reserved()).isEqualTo(productBefore.reserved());

        final WalletResponse walletAfter = API.getWallet(customerId);
        assertThat(walletAfter.balance().value()).isEqualByComparingTo(walletBefore.balance().value());
        assertThat(walletAfter.held().value()).isEqualByComparingTo(heldBefore);

        final NotificationResponse notification = awaitNotification(customerId, orderId);
        assertThat(notification.type()).isEqualTo("ORDER_CANCELLED");
        assertThat(notification.cancellationReason()).isEqualTo("SAGA_TIMEOUT");
    }
}
