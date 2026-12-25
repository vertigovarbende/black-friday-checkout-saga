package com.deveyk.orderflow.feed.testsupport.contract;

import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// FeedStreamPort sözleşmesi (07 §12.1). Aynı testler bellekteki fake'e (Surefire) ve Redis adapter'ına (Failsafe) karşı
// koşar.
public interface FeedStreamPortContract {

    FeedStreamPort feedStreamPort();

    @Test
    @DisplayName("Farklı olaylar akışa ayrı kayıtlar olarak eklenir")
    default void givenTwoEvents_whenAppend_thenDifferentEntries() {
        // Given
        final FeedEvent created = new FeedEventBuilder()
                .withValidValues()
                .build();

        final FeedEvent captured = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.PAYMENT_CAPTURED)
                .build();

        // When
        final FeedEntryId first = feedStreamPort().append(created);
        final FeedEntryId second = feedStreamPort().append(captured);

        // Then
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("Aynı eventId ikinci kez gelirse eklenmez, içeriği farklı olsa da ilk kaydın id'si döner (deney 12.7)")
    default void givenSameEventIdTwice_whenAppend_thenFirstEntryIdReturned() {
        // Given
        final UUID eventId = UUID.randomUUID();

        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withEventId(eventId)
                .build();

        final FeedEvent redelivered = new FeedEventBuilder()
                .withValidValues()
                .withEventId(eventId)
                .withType(FeedEventType.ORDER_COMPLETED)
                .build();

        // When
        final FeedEntryId first = feedStreamPort().append(event);
        final FeedEntryId second = feedStreamPort().append(redelivered);

        // Then
        assertThat(second).isEqualTo(first);
    }
}
