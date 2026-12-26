package com.deveyk.orderflow.e2e.checkout;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.CancelRejectionReason;
import com.deveyk.orderflow.e2e.support.E2eContract.NotificationType;
import com.deveyk.orderflow.e2e.support.E2eContract.OrderStatus;
import com.deveyk.orderflow.e2e.support.E2eContract.SagaStep;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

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
        getProductWithStock(productId);
        final WalletResponse walletBefore = API.getWallet(customerId);

        CONNECT.pause(E2eTestData.Connectors.PAYMENT_OUTBOX);
        final UUID orderId;
        try {
            orderId = API.placeOrder(customerId, correlationId("cancel-after-capture"), productId, 1);
            awaitPaymentHeld(orderId, walletBefore, E2eTestData.UsbCable.UNIT_PRICE);

            // Ödeme cevabı orchestrator'a geçsin, T4'ün capture komutu orchestrator'ın outbox'ında kalsın.
            CONNECT.pause(E2eTestData.Connectors.ORCHESTRATOR_OUTBOX);
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
            awaitSaga(orderId, "at PAYMENT_CAPTURE", saga -> saga.isAt(SagaStep.PAYMENT_CAPTURE));

            // When
            assertThat(API.requestCancellation(customerId, orderId)).isEqualTo(HttpStatus.ACCEPTED);

            // Ret saga'nın geçmişinde; checkout.cancel.rejected ve capture komutu hâlâ outbox'ta.
            awaitSaga(orderId, "cancel request rejected", saga -> saga.hasFailedStep(SagaStep.CANCEL_REQUEST, CancelRejectionReason.ALREADY_CAPTURED));
            assertThat(API.getOrder(customerId, orderId).status()).isEqualTo(OrderStatus.PENDING);
        } finally {
            CONNECT.resume(E2eTestData.Connectors.PAYMENT_OUTBOX);
            CONNECT.resume(E2eTestData.Connectors.ORCHESTRATOR_OUTBOX);
        }

        // Then
        final OrderResponse order = awaitFinalOrder(customerId, orderId);
        assertThat(order.status()).isEqualTo(OrderStatus.COMPLETED);

        assertWalletCharged(walletBefore, E2eTestData.UsbCable.UNIT_PRICE);

        final NotificationResponse rejection = awaitNotification(customerId, orderId, NotificationType.CANCEL_REJECTED);
        assertThat(rejection.rejectionReason()).isEqualTo(CancelRejectionReason.ALREADY_CAPTURED);
        awaitNotification(customerId, orderId, NotificationType.ORDER_COMPLETED);

        // Son durumdaki siparişin iptali order-service'te durur: 409, orchestrator'a gitmez.
        assertThat(API.requestCancellation(customerId, orderId)).isEqualTo(HttpStatus.CONFLICT);
    }
}
