package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.CancellationReason;
import com.deveyk.orderflow.e2e.support.E2eContract.NotificationType;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eContract.SagaStep;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.CheckoutSagaResponse;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// payment-service'in connector'ı durdurulur: ödeme cevabı outbox'ta kalır, saga T3'te bekler. İptal isteği bu sırada
// gelir ve kabul edilir; cevap geldiğinde saga ileri gitmez, telafiye döner (checkout-saga.md §4).
class CheckoutCancelBeforeCaptureIT extends OrderflowEndToEndTest {

    @Test
    @DisplayName("Ödeme cevabı beklenirken (T3) iptal istenir: istek kabul edilir, ödeme void edilir, stok bırakılır, sipariş CUSTOMER_REQUESTED ile CANCELLED")
    void givenSagaAwaitingPayment_whenCancelRequested_thenCompensatedAndCancelled() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;
        final UUID productId = E2eTestData.UsbCable.ID;
        final ProductResponse productBefore = getProductWithStock(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        CONNECT.pause(E2eTestData.Connectors.PAYMENT_OUTBOX);
        final UUID orderId;
        try {
            orderId = API.placeOrder(customerId, correlationId("cancel-before-capture"), productId, 1);
            awaitSaga(orderId, "at PAYMENT_AUTHORIZE", saga -> saga.isAt(SagaStep.PAYMENT_AUTHORIZE));

            // When
            assertThat(API.requestCancellation(customerId, orderId)).isEqualTo(HttpStatus.ACCEPTED);

            // İstek orchestrator'a ulaştı ve kabul edildi; ödeme cevabı hâlâ outbox'ta.
            awaitSaga(orderId, "cancel requested", CheckoutSagaResponse::cancelRequested);
        } finally {
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
        }

        // Then
        // Geç gelen payment.authorized telafiyi başlatır: C3 (void), C2 (stok), C1 (sipariş).
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.cancellationReason()).isEqualTo(CancellationReason.CUSTOMER_REQUESTED);

        assertStockUnchanged(productBefore);
        assertWalletUnchanged(walletBefore);

        final NotificationResponse notification = awaitNotification(customerId, orderId, NotificationType.ORDER_CANCELLED);
        assertThat(notification.cancellationReason()).isEqualTo(CancellationReason.CUSTOMER_REQUESTED);
    }
}
