package com.deveyk.orderflow.order.application.order.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.order.application.order.port.OrderSagaEventPort;
import com.deveyk.orderflow.order.application.order.usecase.CancelOrderUseCase;
import com.deveyk.orderflow.order.domain.order.exception.InvalidOrderStateException;
import com.deveyk.orderflow.order.domain.order.exception.OrderNotFoundException;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.fake.InMemoryOrderAdapter;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Instant;

import static com.deveyk.orderflow.order.testsupport.OrderValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CancelOrderUseCaseHandlerTest extends OrderflowUnitTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    @Mock
    private OrderSagaEventPort orderSagaEventPort;

    private final InMemoryOrderAdapter orderAdapter = new InMemoryOrderAdapter();

    private CancelOrderUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new CancelOrderUseCaseHandler(orderAdapter, orderAdapter, orderSagaEventPort, MutableClock.at(LATER));
    }

    @Test
    @DisplayName("PENDING sipariş komuttaki sebeple iptal edilir, kaydedilir ve order.cancelled yayınlanır")
    void givenPendingOrder_whenHandle_thenCancelledSavedAndPublished() {
        // Given
        final Order pending = stored(new OrderBuilder().withValidValues().build());

        // When
        final Order cancelled = handler.handle(new CancelOrderUseCase(pending.getId(), CancellationReason.PAYMENT_DECLINED));

        // Then
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.getCancellationReason()).contains(CancellationReason.PAYMENT_DECLINED);
        assertThat(cancelled.getLastModifiedAt()).isEqualTo(LATER);

        final Order saved = orderAdapter.findById(pending.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(saved.getVersion()).isEqualTo(1L);

        // Verify
        Mockito.verify(orderSagaEventPort, Mockito.times(1)).publishOrderCancelled(cancelled);
    }

    @Test
    @DisplayName("Zaten CANCELLED sipariş kaydedilmez; ilk sebep kalır ve order.cancelled o sebeple yeniden yayınlanır")
    void givenCancelledOrder_whenHandleWithOtherReason_thenFirstReasonKeptAndPublishedAgain() {
        // Given
        final Order alreadyCancelled = stored(new OrderBuilder().withValidValues()
                .withStatus(OrderStatus.CANCELLED)
                .withCancellationReason(CancellationReason.INSUFFICIENT_STOCK)
                .build());

        // When
        final Order result = handler.handle(new CancelOrderUseCase(alreadyCancelled.getId(), CancellationReason.SAGA_TIMEOUT));

        // Then
        assertThat(result.getCancellationReason()).contains(CancellationReason.INSUFFICIENT_STOCK);
        assertThat(result.getLastModifiedAt()).isEqualTo(NOW);
        assertThat(orderAdapter.findById(alreadyCancelled.getId()).orElseThrow().getVersion()).isZero();
        assertThat(logTracker.findMessage(Level.INFO, "Order cancellation repeated, reply published again orderId="
                + alreadyCancelled.getId().value() + " reason=INSUFFICIENT_STOCK")).isPresent();

        // Verify
        Mockito.verify(orderSagaEventPort, Mockito.times(1)).publishOrderCancelled(result);
    }

    @Test
    @DisplayName("COMPLETED sipariş iptal edilemez: InvalidOrderStateException, cevap yok, sipariş değişmez")
    void givenCompletedOrder_whenHandle_thenInvalidStateAndNoReply() {
        // Given
        final Order completed = stored(new OrderBuilder().withValidValues().withStatus(OrderStatus.COMPLETED).build());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new CancelOrderUseCase(completed.getId(), CancellationReason.SAGA_TIMEOUT)))
                .isInstanceOf(InvalidOrderStateException.class);
        assertThat(orderAdapter.findById(completed.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);

        // Verify
        Mockito.verifyNoInteractions(orderSagaEventPort);
    }

    @Test
    @DisplayName("Sipariş yoksa OrderNotFoundException (kısa retry → DLT), cevap yok")
    void givenUnknownOrder_whenHandle_thenNotFound() {
        // When / Then
        assertThatThrownBy(() -> handler.handle(new CancelOrderUseCase(OrderId.newId(), CancellationReason.INSUFFICIENT_STOCK)))
                .isInstanceOf(OrderNotFoundException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaEventPort);
    }

    private Order stored(final Order order) {
        orderAdapter.create(order);
        return order;
    }
}
