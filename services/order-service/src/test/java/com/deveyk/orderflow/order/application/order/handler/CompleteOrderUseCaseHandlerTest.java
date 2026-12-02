package com.deveyk.orderflow.order.application.order.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.order.application.order.port.OrderSagaEventPort;
import com.deveyk.orderflow.order.application.order.usecase.CompleteOrderUseCase;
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

class CompleteOrderUseCaseHandlerTest extends OrderflowUnitTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    @Mock
    private OrderSagaEventPort orderSagaEventPort;

    private final InMemoryOrderAdapter orderAdapter = new InMemoryOrderAdapter();

    private CompleteOrderUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new CompleteOrderUseCaseHandler(orderAdapter, orderAdapter, orderSagaEventPort, MutableClock.at(LATER));
    }

    @Test
    @DisplayName("PENDING sipariş tamamlanır, kaydedilir ve order.completed yayınlanır")
    void givenPendingOrder_whenHandle_thenCompletedSavedAndPublished() {
        // Given
        final Order pending = stored(new OrderBuilder().withValidValues().build());

        // When
        final Order completed = handler.handle(new CompleteOrderUseCase(pending.getId()));

        // Then
        assertThat(completed.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(completed.getLastModifiedAt()).isEqualTo(LATER);

        final Order saved = orderAdapter.findById(pending.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(saved.getVersion()).isEqualTo(1L);

        // Verify
        Mockito.verify(orderSagaEventPort, Mockito.times(1)).publishOrderCompleted(completed);
    }

    @Test
    @DisplayName("Zaten COMPLETED sipariş kaydedilmez; order.completed ilk tamamlanma zamanıyla yeniden yayınlanır")
    void givenCompletedOrder_whenHandle_thenNotSavedAndPublishedAgain() {
        // Given
        final Order alreadyCompleted = stored(new OrderBuilder().withValidValues().withStatus(OrderStatus.COMPLETED).build());

        // When
        final Order result = handler.handle(new CompleteOrderUseCase(alreadyCompleted.getId()));

        // Then
        assertThat(result.getLastModifiedAt()).isEqualTo(NOW);
        assertThat(orderAdapter.findById(alreadyCompleted.getId()).orElseThrow().getVersion()).isZero();
        assertThat(logTracker.findMessage(Level.INFO,
                "Order completion repeated, reply published again orderId=" + alreadyCompleted.getId().value())).isPresent();

        // Verify
        Mockito.verify(orderSagaEventPort, Mockito.times(1)).publishOrderCompleted(result);
    }

    @Test
    @DisplayName("CANCELLED sipariş tamamlanamaz: InvalidOrderStateException, cevap yok, sipariş değişmez")
    void givenCancelledOrder_whenHandle_thenInvalidStateAndNoReply() {
        // Given
        final Order cancelled = stored(new OrderBuilder().withValidValues()
                .withStatus(OrderStatus.CANCELLED)
                .withCancellationReason(CancellationReason.SAGA_TIMEOUT)
                .build());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new CompleteOrderUseCase(cancelled.getId())))
                .isInstanceOf(InvalidOrderStateException.class);
        assertThat(orderAdapter.findById(cancelled.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);

        // Verify
        Mockito.verifyNoInteractions(orderSagaEventPort);
    }

    @Test
    @DisplayName("Sipariş yoksa OrderNotFoundException (kısa retry → DLT), cevap yok")
    void givenUnknownOrder_whenHandle_thenNotFound() {
        // When / Then
        assertThatThrownBy(() -> handler.handle(new CompleteOrderUseCase(OrderId.newId())))
                .isInstanceOf(OrderNotFoundException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaEventPort);
    }

    private Order stored(final Order order) {
        orderAdapter.create(order);
        return order;
    }
}
