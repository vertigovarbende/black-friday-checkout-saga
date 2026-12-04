package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Saga T4'te (capture) tutulur: önce payment-service'in connector'ı durdurulup ödeme yapılır, sonra orchestrator'ın
// connector'ı durdurulup ödeme cevabı geçirilir. Capture komutu orchestrator'ın outbox'ında kalır; iptal isteği bu
// sırada gelir ve ALREADY_CAPTURED ile reddedilir (checkout-saga.md §4).
class CheckoutCancelAfterCaptureIT extends OrderflowEndToEndTest {

    @Test
    @DisplayName("Tahsilat sırasında (T4) iptal istenir: istek ALREADY_CAPTURED ile reddedilir, sipariş COMPLETED, ret bildirimi gider")
    void givenSagaCapturingPayment_whenCancelRequested_thenRejectedAndCompleted() {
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
            orderId = API.placeOrder(customerId, correlationId("cancel-after-capture"), productId, 1);

            await("payment of order %s held".formatted(orderId)).until(() -> API.getWallet(customerId),
                    wallet -> wallet.held().value().compareTo(heldBefore.add(E2eTestData.UsbCable.UNIT_PRICE)) == 0);

            // Ödeme cevabı orchestrator'a geçsin, T4'ün capture komutu orchestrator'ın outbox'ında kalsın.
            CONNECT.pause(E2eTestData.Connectors.ORCHESTRATOR_OUTBOX);
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
            awaitSaga(orderId, "at PAYMENT_CAPTURE", saga -> saga.isAt("PAYMENT_CAPTURE"));

            // When
            assertThat(API.requestCancellation(customerId, orderId)).isEqualTo(HttpStatus.ACCEPTED);

            // Ret saga'nın geçmişinde; checkout.cancel.rejected ve capture komutu hâlâ outbox'ta.
            awaitSaga(orderId, "cancel request rejected", saga -> saga.hasFailedStep("CANCEL_REQUEST", "ALREADY_CAPTURED"));
            assertThat(API.getOrder(customerId, orderId).status()).isEqualTo("PENDING");
        } finally {
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
            CONNECT.resume(E2eTestData.Connectors.ORCHESTRATOR_OUTBOX);
        }

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo("COMPLETED");

        final WalletResponse walletAfter = API.getWallet(customerId);
        assertThat(walletAfter.balance().value()).isEqualByComparingTo(walletBefore.balance().value().subtract(E2eTestData.UsbCable.UNIT_PRICE));
        assertThat(walletAfter.held().value()).isEqualByComparingTo(heldBefore);

        final NotificationResponse rejection = awaitNotification(customerId, orderId, "CANCEL_REJECTED");
        assertThat(rejection.rejectionReason()).isEqualTo("ALREADY_CAPTURED");
        awaitNotification(customerId, orderId, "ORDER_COMPLETED");

        // Son durumdaki siparişin iptali order-service'te durur: 409, orchestrator'a gitmez.
        assertThat(API.requestCancellation(customerId, orderId)).isEqualTo(HttpStatus.CONFLICT);
    }
}
