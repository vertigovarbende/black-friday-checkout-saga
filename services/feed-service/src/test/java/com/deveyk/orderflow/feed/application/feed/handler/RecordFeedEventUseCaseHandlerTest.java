package com.deveyk.orderflow.feed.application.feed.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.feed.testsupport.fake.InMemoryFeedStreamAdapter;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecordFeedEventUseCaseHandlerTest extends OrderflowUnitTest {

    private InMemoryFeedStreamAdapter feedStream;

    private RecordFeedEventUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        feedStream = new InMemoryFeedStreamAdapter();
        handler = new RecordFeedEventUseCaseHandler(feedStream);
    }

    @Test
    @DisplayName("Olay akışa yazılır ve kaydın id'si döner")
    void givenEvent_whenHandle_thenAppendedToStream() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();

        // When
        final FeedEntryId entryId = handler.handle(new RecordFeedEventUseCase(event));

        // Then
        assertThat(entryId).isEqualTo(new FeedEntryId("1-0"));
        assertThat(feedStream.entries()).containsExactly(event);
        assertThat(logTracker.findMessage(Level.INFO, "Feed event recorded type=ORDER_CREATED orderId=" + event.getOrderId())).isPresent();
    }

    @Test
    @DisplayName("Aynı olay ikinci kez gelirse akışa bir kez yazılır, iki çağrı da aynı kaydı döner")
    void givenSameEventTwice_whenHandle_thenAppendedOnce() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();

        final FeedEntryId first = handler.handle(new RecordFeedEventUseCase(event));

        // When
        final FeedEntryId second = handler.handle(new RecordFeedEventUseCase(event));

        // Then
        assertThat(second).isEqualTo(first);
        assertThat(feedStream.entries()).hasSize(1);
    }
}
