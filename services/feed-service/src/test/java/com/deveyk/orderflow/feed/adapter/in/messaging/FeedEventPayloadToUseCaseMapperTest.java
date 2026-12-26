package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedKafkaEvents;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedEventPayloadToUseCaseMapperTest {

    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = FeedValidTestData.Order.ID;

    @Test
    @DisplayName("order.created zarfın eventId'si, sipariş, toplam tutar ve placedAt ile ORDER_CREATED olur")
    void givenOrderCreated_whenMap_thenOrderCreatedFeedEvent() {
        // Given
        final OrderflowEvent<OrderCreatedPayload> event = FeedKafkaEvents.orderCreated(EVENT_ID, ORDER_ID);

        // When
        final FeedEvent feedEvent = OrderCreatedPayloadToUseCaseMapper.toUseCase(event).event();

        // Then
        assertThat(feedEvent.getEventId()).isEqualTo(EVENT_ID);
        assertThat(feedEvent.getType()).isEqualTo(FeedEventType.ORDER_CREATED);
        assertThat(feedEvent.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(feedEvent.getAmount()).contains(FeedValidTestData.AMOUNT);
        assertThat(feedEvent.getOccurredAt()).isEqualTo(FeedValidTestData.NOW);
    }

    @Test
    @DisplayName("order.cancelled sebebiyle ORDER_CANCELLED olur")
    void givenOrderCancelled_whenMap_thenOrderCancelledFeedEvent() {
        // Given
        final OrderflowEvent<OrderCancelledPayload> event = FeedKafkaEvents.orderCancelled(EVENT_ID, ORDER_ID);

        // When
        final FeedEvent feedEvent = OrderCancelledPayloadToUseCaseMapper.toUseCase(event).event();

        // Then
        assertThat(feedEvent.getType()).isEqualTo(FeedEventType.ORDER_CANCELLED);
        assertThat(feedEvent.getReason()).contains(FeedValidTestData.CANCELLATION_REASON);
    }

    @Test
    @DisplayName("Eksik alan MSG_002, okunamayan tutar ya da para birimi MSG_003 olur")
    void givenBrokenPayloads_whenMap_thenInvalidEvent() {
        // Given
        final OrderflowEvent<PaymentCapturedPayload> event = FeedKafkaEvents.paymentCaptured(EVENT_ID, ORDER_ID);

        // When / Then
        assertInvalid(() -> PaymentCapturedPayloadToUseCaseMapper.toUseCase(captured(event, null, new MoneyAmount("1.00", "TRY"))),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        assertInvalid(() -> PaymentCapturedPayloadToUseCaseMapper.toUseCase(captured(event, ORDER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.amount");
        assertInvalid(() -> PaymentCapturedPayloadToUseCaseMapper.toUseCase(captured(event, ORDER_ID, new MoneyAmount("abc", "TRY"))),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.amount.amount");
        assertInvalid(() -> PaymentCapturedPayloadToUseCaseMapper.toUseCase(captured(event, ORDER_ID, new MoneyAmount("1.00", "XXXX"))),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.amount.currency");
    }

    // Zarf aynı, payload'ın alanları değişir.
    private static OrderflowEvent<PaymentCapturedPayload> captured(final OrderflowEvent<PaymentCapturedPayload> event,
                                                                  final UUID orderId,
                                                                  final MoneyAmount amount) {

        final PaymentCapturedPayload payload = PaymentCapturedPayload.builder()
                .orderId(orderId)
                .amount(amount)
                .capturedAt(Instant.EPOCH)
                .build();

        return new OrderflowEvent<>(event.metadata(), payload);
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
