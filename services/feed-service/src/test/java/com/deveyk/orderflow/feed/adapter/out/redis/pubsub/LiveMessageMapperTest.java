package com.deveyk.orderflow.feed.adapter.out.redis.pubsub;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LiveMessageMapperTest {

    @Test
    @DisplayName("Kanal mesajı stream id'sini ve akıştaki alanları taşır; aynı kayıt olarak geri okunur")
    void givenEntry_whenToMessageAndBack_thenSameEntry() {
        // Given
        final FeedEntry entry = new FeedEntry(new FeedEntryId("1700000000000-0"), new FeedEventBuilder()
                .withValidValues()
                .build());

        // When
        final Map<String, String> message = FeedEntryToLiveMessageMapper.toMessage(entry);
        final FeedEntry read = LiveMessageToFeedEntryMapper.toEntry(message);

        // Then
        assertThat(message).containsEntry(FeedEntryToLiveMessageMapper.ID, "1700000000000-0");
        assertThat(read).usingRecursiveComparison().isEqualTo(entry);
    }

    @Test
    @DisplayName("Stream id'si olmayan mesaj okunamaz")
    void givenMessageWithoutId_whenToEntry_thenRejected() {
        // Given
        final FeedEntry entry = new FeedEntry(new FeedEntryId("1-0"), new FeedEventBuilder()
                .withValidValues()
                .build());

        final Map<String, String> message = new HashMap<>(FeedEntryToLiveMessageMapper.toMessage(entry));
        message.remove(FeedEntryToLiveMessageMapper.ID);

        // When / Then
        assertThatThrownBy(() -> LiveMessageToFeedEntryMapper.toEntry(message)).isInstanceOf(DomainValidationException.class);
    }
}
