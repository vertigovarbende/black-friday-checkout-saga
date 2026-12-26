package com.deveyk.orderflow.e2e.redis;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.FeedEventType;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.FeedEventStream;
import com.deveyk.orderflow.e2e.support.response.FeedEventResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Panelin gördüğü akış: Kafka → feed-service → Redis Stream → Pub/Sub → SSE (09 §8).
class LiveFeedIT extends OrderflowEndToEndTest {

    private static final String STREAM_ID = "\\d+-\\d+";

    @Test
    @DisplayName("Panel bağlıyken sipariş tamamlanır: siparişin oluşması, tahsilatı ve tamamlanması stream id'leriyle panele gelir")
    void givenFeedConnected_whenOrderCompletes_thenOrderEventsArrive() {
        // Given
        final UUID customerId = E2eTestData.Customer.ID;

        try (FeedEventStream feed = API.openFeed()) {

            // When
            final UUID orderId = API.placeOrder(customerId, correlationId("live-feed"), E2eTestData.UsbCable.ID, 1);

            // Then
            awaitTypes(feed, orderId, FeedEventType.ORDER_CREATED, FeedEventType.PAYMENT_CAPTURED, FeedEventType.ORDER_COMPLETED);

            final List<FeedEventResponse> events = feed.eventsOf(orderId);
            assertThat(events).extracting(FeedEventResponse::id).allMatch(id -> id.matches(STREAM_ID));
            assertThat(events).extracting(FeedEventResponse::eventId).doesNotHaveDuplicates();

            final FeedEventResponse created = events.stream()
                    .filter(event -> FeedEventType.ORDER_CREATED.equals(event.type()))
                    .findFirst()
                    .orElseThrow();

            assertThat(new BigDecimal(created.amount())).isEqualByComparingTo(E2eTestData.UsbCable.UNIT_PRICE);
            assertThat(created.currency()).isEqualTo("TRY");
        }
    }

    @Test
    @DisplayName("Panel kopukken verilen siparişin olayları Last-Event-ID ile yeniden bağlanınca stream'den geri verilir; görülmüşler tekrar gelmez")
    void givenEventsMissed_whenReconnectedWithLastEventId_thenMissedEventsReplayed() {
        // Given
        final UUID seenOrderId;
        final String lastEventId;

        try (FeedEventStream witness = API.openFeed()) {

            try (FeedEventStream panel = API.openFeed()) {
                seenOrderId = API.placeOrder(E2eTestData.NewCustomer.next(), correlationId("feed-replay-seen"), E2eTestData.UsbCable.ID, 1);
                awaitTypes(panel, seenOrderId, FeedEventType.ORDER_CREATED, FeedEventType.ORDER_CANCELLED);
                lastEventId = panel.lastEventId();
            }

            // Panel kopuk; tanık bağlantı olayların yayınlandığını gösterir, sonradan gelmeleri canlı olamaz.
            final UUID missedOrderId = API.placeOrder(E2eTestData.NewCustomer.next(), correlationId("feed-replay-missed"), E2eTestData.UsbCable.ID, 1);
            awaitTypes(witness, missedOrderId, FeedEventType.ORDER_CREATED, FeedEventType.ORDER_CANCELLED);

            // When
            try (FeedEventStream reconnected = API.openFeed(lastEventId)) {

                // Then
                awaitTypes(reconnected, missedOrderId, FeedEventType.ORDER_CREATED, FeedEventType.ORDER_CANCELLED);
                assertThat(reconnected.eventsOf(seenOrderId)).isEmpty();
            }
        }
    }

    private static void awaitTypes(final FeedEventStream feed, final UUID orderId, final String... types) {
        await("feed events %s of order %s".formatted(List.of(types), orderId))
                .until(() -> feed.typesOf(orderId), received -> received.containsAll(List.of(types)));
    }
}
