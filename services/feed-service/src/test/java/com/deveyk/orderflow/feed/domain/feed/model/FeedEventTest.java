package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import java.util.stream.Stream;

import static com.deveyk.orderflow.feed.testsupport.FeedValidTestData.AMOUNT;
import static com.deveyk.orderflow.feed.testsupport.FeedValidTestData.CANCELLATION_REASON;
import static com.deveyk.orderflow.feed.testsupport.FeedValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedEventTest {

    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = FeedValidTestData.Order.ID;

    @Test
    @DisplayName("Sipariş oluşturma olayı tutarla kurulur, sebebi yoktur")
    void givenOrderCreated_whenCreate_thenAmountWithoutReason() {
        // When
        final FeedEvent event = FeedEvent.orderCreated(EVENT_ID, ORDER_ID, AMOUNT, NOW);

        // Then
        assertThat(event.getEventId()).isEqualTo(EVENT_ID);
        assertThat(event.getType()).isEqualTo(FeedEventType.ORDER_CREATED);
        assertThat(event.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(event.getAmount()).contains(AMOUNT);
        assertThat(event.getReason()).isEmpty();
        assertThat(event.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("İptal olayı sebeple kurulur, tutarı yoktur")
    void givenOrderCancelled_whenCreate_thenReasonWithoutAmount() {
        // When
        final FeedEvent event = FeedEvent.orderCancelled(EVENT_ID, ORDER_ID, CANCELLATION_REASON, NOW);

        // Then
        assertThat(event.getType()).isEqualTo(FeedEventType.ORDER_CANCELLED);
        assertThat(event.getReason()).contains(CANCELLATION_REASON);
        assertThat(event.getAmount()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidEvents")
    @DisplayName("Kurallara uymayan olay DomainValidationException ile kurulmaz")
    void givenInvalidEvent_whenCreate_thenRejected(final ThrowingCallable creation, final FeedErrorCode expected) {
        // When / Then
        assertRejected(creation, expected);
    }

    @Test
    @DisplayName("Eksi tutar ya da para birimi olmayan tutar kurulmaz")
    void givenInvalidAmount_whenCreate_thenRejected() {
        // When / Then
        assertRejected(() -> new FeedAmount(new BigDecimal("-1"), Currency.getInstance("TRY")), FeedErrorCode.AMOUNT_VALUE_INVALID);
        assertRejected(() -> new FeedAmount(BigDecimal.ONE, null), FeedErrorCode.CURRENCY_REQUIRED);
    }

    private static Stream<Arguments> invalidEvents() {
        return Stream.of(
                row("eventId yok", () -> FeedEvent.orderCreated(null, ORDER_ID, AMOUNT, NOW), FeedErrorCode.EVENT_ID_REQUIRED),
                row("tip yok", () -> FeedEvent.of(EVENT_ID, null, ORDER_ID, AMOUNT, null, NOW), FeedErrorCode.EVENT_TYPE_REQUIRED),
                row("sipariş yok", () -> FeedEvent.orderCreated(EVENT_ID, null, AMOUNT, NOW), FeedErrorCode.ORDER_REQUIRED),
                row("zaman yok", () -> FeedEvent.orderCreated(EVENT_ID, ORDER_ID, AMOUNT, null), FeedErrorCode.TIMESTAMP_REQUIRED),
                row("ödemede tutar yok", () -> FeedEvent.paymentCaptured(EVENT_ID, ORDER_ID, null, NOW), FeedErrorCode.AMOUNT_REQUIRED),
                row("iptalde tutar var", () -> FeedEvent.of(EVENT_ID, FeedEventType.ORDER_CANCELLED, ORDER_ID, AMOUNT, CANCELLATION_REASON, NOW), FeedErrorCode.AMOUNT_NOT_ALLOWED),
                row("iptalde sebep boş", () -> FeedEvent.orderCancelled(EVENT_ID, ORDER_ID, " ", NOW), FeedErrorCode.REASON_REQUIRED),
                row("tamamlanmada sebep var", () -> FeedEvent.of(EVENT_ID, FeedEventType.ORDER_COMPLETED, ORDER_ID, AMOUNT, "x", Instant.EPOCH), FeedErrorCode.REASON_NOT_ALLOWED));
    }

    private static void assertRejected(final ThrowingCallable creation, final FeedErrorCode expected) {
        assertThatThrownBy(creation)
                .isInstanceOfSatisfying(DomainValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private static Arguments row(final String name, final ThrowingCallable creation, final FeedErrorCode expected) {
        return Arguments.of(Named.of(name, creation), expected);
    }
}
