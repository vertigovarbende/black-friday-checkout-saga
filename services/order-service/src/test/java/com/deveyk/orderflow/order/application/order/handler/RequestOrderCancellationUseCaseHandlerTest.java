package com.deveyk.orderflow.order.application.order.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.order.application.order.port.OrderSagaCommandPort;
import com.deveyk.orderflow.order.application.order.usecase.RequestOrderCancellationUseCase;
import com.deveyk.orderflow.order.domain.order.exception.InvalidOrderStateException;
import com.deveyk.orderflow.order.domain.order.exception.OrderNotFoundException;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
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

class RequestOrderCancellationUseCaseHandlerTest extends OrderflowUnitTest {

    private static final Instant LATER = NOW.plusSeconds(60);

    @Mock
    private OrderSagaCommandPort orderSagaCommandPort;

    private final InMemoryOrderAdapter orderAdapter = new InMemoryOrderAdapter();

    private RequestOrderCancellationUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new RequestOrderCancellationUseCaseHandler(orderAdapter, orderSagaCommandPort, MutableClock.at(LATER));
    }

    @Test
    @DisplayName("Müşterinin PENDING siparişi değişmez; checkout.cancel.requested isteğin zamanıyla yayınlanır")
    void givenOwnPendingOrder_whenHandle_thenCancelRequestedAndOrderUnchanged() {
        // Given
        final Order pending = stored(new OrderBuilder().withValidValues().build());

        // When
        final Order result = handler.handle(new RequestOrderCancellationUseCase(pending.getId(), OrderValidTestData.Customer.CUSTOMER_ID));

        // Then
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(result.getLastModifiedAt()).isEqualTo(NOW);
        assertThat(orderAdapter.findById(pending.getId()).orElseThrow().getVersion()).isZero();
        assertThat(logTracker.findMessage(Level.INFO, "Order cancellation requested orderId=" + pending.getId().value())).isPresent();

        // Verify
        Mockito.verify(orderSagaCommandPort, Mockito.times(1)).requestCheckoutCancel(result, LATER);
    }

    @Test
    @DisplayName("Başka müşterinin siparişi yokmuş gibi: OrderNotFoundException, komut yok")
    void givenSomeoneElsesOrder_whenHandle_thenNotFound() {
        // Given
        final Order order = stored(new OrderBuilder().withValidValues()
                .withCustomerId(OrderValidTestData.OtherCustomer.CUSTOMER_ID)
                .build());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new RequestOrderCancellationUseCase(order.getId(), OrderValidTestData.Customer.CUSTOMER_ID)))
                .isInstanceOf(OrderNotFoundException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaCommandPort);
    }

    @Test
    @DisplayName("Olmayan sipariş: OrderNotFoundException, komut yok")
    void givenUnknownOrder_whenHandle_thenNotFound() {
        // When / Then
        assertThatThrownBy(() -> handler.handle(new RequestOrderCancellationUseCase(OrderId.newId(), OrderValidTestData.Customer.CUSTOMER_ID)))
                .isInstanceOf(OrderNotFoundException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaCommandPort);
    }

    @Test
    @DisplayName("COMPLETED sipariş için iptal istenemez: InvalidOrderStateException, komut yok")
    void givenCompletedOrder_whenHandle_thenInvalidState() {
        // Given
        final Order completed = stored(new OrderBuilder().withValidValues().withStatus(OrderStatus.COMPLETED).build());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new RequestOrderCancellationUseCase(completed.getId(), OrderValidTestData.Customer.CUSTOMER_ID)))
                .isInstanceOf(InvalidOrderStateException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaCommandPort);
    }

    @Test
    @DisplayName("CANCELLED sipariş için iptal istenemez: InvalidOrderStateException, komut yok")
    void givenCancelledOrder_whenHandle_thenInvalidState() {
        // Given
        final Order cancelled = stored(new OrderBuilder().withValidValues()
                .withStatus(OrderStatus.CANCELLED)
                .withCancellationReason(CancellationReason.PAYMENT_DECLINED)
                .build());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new RequestOrderCancellationUseCase(cancelled.getId(), OrderValidTestData.Customer.CUSTOMER_ID)))
                .isInstanceOf(InvalidOrderStateException.class);

        // Verify
        Mockito.verifyNoInteractions(orderSagaCommandPort);
    }

    private Order stored(final Order order) {
        orderAdapter.create(order);
        return order;
    }
}
