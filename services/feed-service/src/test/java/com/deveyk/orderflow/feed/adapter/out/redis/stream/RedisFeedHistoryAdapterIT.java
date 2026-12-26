package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFeedHistoryAdapterIT extends FeedTestContainerConfiguration {

    @Autowired
    private RedisFeedHistoryAdapter history;

    @Autowired
    private RedisFeedStreamAdapter feedStream;

    @Test
    @DisplayName("Son görülen id'den sonraki kayıtlar eskiden yeniye gelir; son görülenin kendisi gelmez")
    void givenEntries_whenLatestAfter_thenNewerOnlyOldestFirst() {
        // Given
        final List<FeedEntryId> ids = append(3);

        // When
        final List<FeedEntry> entries = history.latestAfter(ids.getFirst(), 1000);

        // Then
        assertThat(entries).extracting(FeedEntry::entryId).containsExactly(ids.get(1), ids.get(2));
    }

    @Test
    @DisplayName("Kaçırılan kayıt sınırdan fazlaysa en yenileri gelir")
    void givenMoreEntriesThanLimit_whenLatestAfter_thenNewestWithinLimit() {
        // Given
        final List<FeedEntryId> ids = append(5);

        // When
        final List<FeedEntry> entries = history.latestAfter(ids.getFirst(), 2);

        // Then
        assertThat(entries).extracting(FeedEntry::entryId).containsExactly(ids.get(3), ids.get(4));
    }

    @Test
    @DisplayName("İlk bağlantıda en yeni kayıtlar sınır kadar, eskiden yeniye gelir")
    void givenEntries_whenLatest_thenNewestWithinLimitOldestFirst() {
        // Given
        final List<FeedEntryId> ids = append(3);

        // When
        final List<FeedEntry> entries = history.latest(2);

        // Then
        assertThat(entries).extracting(FeedEntry::entryId).containsExactly(ids.get(1), ids.get(2));
    }

    @Test
    @DisplayName("Son görülen id akışta yoksa (kırpılmış) ondan sonraki bütün kayıtlar gelir")
    void givenTrimmedLastSeen_whenLatestAfter_thenAllNewer() {
        // Given
        final List<FeedEntryId> ids = append(2);

        // When
        final List<FeedEntry> entries = history.latestAfter(new FeedEntryId("0-1"), 1000);

        // Then
        assertThat(entries).extracting(FeedEntry::entryId).containsExactlyElementsOf(ids);
    }

    // Devre kesicinin açık durumu context'te kalır: sonraki testler açık devreyle başlamasın diye context yeniden kurulur.
    @Test
    @DirtiesContext
    @DisplayName("Redis donunca geri verme boş döner (fail-open: canlı akış sürer)")
    void givenRedisPaused_whenLatestAfter_thenEmpty() {
        // Given
        final List<FeedEntryId> ids = append(2);

        OrderflowContainers.pause(REDIS);

        try {
            // When
            final List<FeedEntry> entries = history.latestAfter(ids.getFirst(), 1000);

            // Then
            assertThat(entries).isEmpty();
        } finally {
            OrderflowContainers.unpause(REDIS);
        }
    }

    private List<FeedEntryId> append(final int count) {

        final List<FeedEntryId> ids = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            final FeedEvent event = new FeedEventBuilder()
                    .withValidValues()
                    .build();
            ids.add(feedStream.append(event));
        }

        return ids;
    }
}
