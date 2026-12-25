package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: order-service'in ve payment-service'in event'lerini okuyabiliyor muyuz? Üretici tarafları kendi
// servislerinde.
class FeedEventContractTest {

    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @ParameterizedTest(name = "{0}")
    @MethodSource("contracts")
    @DisplayName("Golden JSON sözleşmesi okunur ve panel olayına çevrilir")
    void givenGoldenContract_whenReadAndMap_thenFeedEventMatches(final Supplier<RecordFeedEventUseCase> mapping, final FeedEventType type) {
        // When
        final FeedEvent event = mapping.get().event();

        // Then
        assertThat(event.getType()).isEqualTo(type);
        assertThat(event.getOrderId()).isEqualTo(FeedValidTestData.Order.ID);
        assertThat(event.getAmount().isPresent()).isEqualTo(type.hasAmount());
        assertThat(event.getReason().isPresent()).isEqualTo(type.hasReason());
    }

    private static Stream<Arguments> contracts() {
        return Stream.of(
                row("order.created.v1", () -> {
                    final OrderflowEvent<OrderCreatedPayload> e = read("order.created.v1", OrderCreatedPayload.class);
                    return FeedEventPayloadToUseCaseMapper.orderCreated(e.metadata(), e.payload());
                }, FeedEventType.ORDER_CREATED),
                row("payment.captured.v1", () -> {
                    final OrderflowEvent<PaymentCapturedPayload> e = read("payment.captured.v1", PaymentCapturedPayload.class);
                    return FeedEventPayloadToUseCaseMapper.paymentCaptured(e.metadata(), e.payload());
                }, FeedEventType.PAYMENT_CAPTURED),
                row("order.completed.v1", () -> {
                    final OrderflowEvent<OrderCompletedPayload> e = read("order.completed.v1", OrderCompletedPayload.class);
                    return FeedEventPayloadToUseCaseMapper.orderCompleted(e.metadata(), e.payload());
                }, FeedEventType.ORDER_COMPLETED),
                row("order.cancelled.v1", () -> {
                    final OrderflowEvent<OrderCancelledPayload> e = read("order.cancelled.v1", OrderCancelledPayload.class);
                    return FeedEventPayloadToUseCaseMapper.orderCancelled(e.metadata(), e.payload());
                }, FeedEventType.ORDER_CANCELLED));
    }

    private static <P> OrderflowEvent<P> read(final String contract, final Class<P> payloadType) {
        return EVENT_JSON_READER.read(GoldenJson.read(contract), payloadType);
    }

    private static Arguments row(final String contract, final Supplier<RecordFeedEventUseCase> mapping, final FeedEventType type) {
        return Arguments.of(Named.of(contract, mapping), type);
    }
}
