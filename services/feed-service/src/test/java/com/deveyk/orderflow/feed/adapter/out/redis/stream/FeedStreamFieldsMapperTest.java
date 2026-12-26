package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedStreamFieldsMapperTest {

    @Test
    @DisplayName("Tutarlı olay düz alanlara yazılır ve aynı olay olarak geri okunur")
    void givenEventWithAmount_whenToFieldsAndBack_thenSameEvent() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.PAYMENT_CAPTURED)
                .build();

        // When
        final Map<String, String> fields = FeedEventToStreamFieldsMapper.toFields(event);
        final FeedEvent read = StreamFieldsToFeedEventMapper.toEvent(fields);

        // Then
        assertThat(fields)
                .containsEntry(FeedStreamFields.AMOUNT, "514.80")
                .containsEntry(FeedStreamFields.CURRENCY, "TRY")
                .doesNotContainKey(FeedStreamFields.REASON);
        assertThat(read).usingRecursiveComparison().isEqualTo(event);
    }

    @Test
    @DisplayName("İptal olayı tutarsız, sebeple yazılır ve geri okunur")
    void givenCancelledEvent_whenToFieldsAndBack_thenReasonWithoutAmount() {
        // Given
        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.ORDER_CANCELLED)
                .build();

        // When
        final Map<String, String> fields = FeedEventToStreamFieldsMapper.toFields(event);
        final FeedEvent read = StreamFieldsToFeedEventMapper.toEvent(fields);

        // Then
        assertThat(fields)
                .containsEntry(FeedStreamFields.REASON, FeedValidTestData.CANCELLATION_REASON)
                .doesNotContainKeys(FeedStreamFields.AMOUNT, FeedStreamFields.CURRENCY);
        assertThat(read).usingRecursiveComparison().isEqualTo(event);
    }

    @Test
    @DisplayName("Eksik alanlı kayıt okunamaz")
    void givenMissingField_whenToEvent_thenRejected() {
        // Given
        final Map<String, String> fields = Map.of(FeedStreamFields.TYPE, "ORDER_CREATED");

        // When / Then
        assertThatThrownBy(() -> StreamFieldsToFeedEventMapper.toEvent(fields))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(FeedStreamFields.EVENT_ID);
    }
}
