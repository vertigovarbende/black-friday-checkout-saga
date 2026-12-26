package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedRedisCommands;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.stream.StreamInfo;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Açılıştaki hazırlık; testin başında FLUSHDB olduğu için her test onu kendisi çağırır.
class FeedStreamSetupIT extends FeedTestContainerConfiguration {

    @Autowired
    private FeedStreamSetup setup;

    @Autowired
    private RedisFeedStreamAdapter adapter;

    @Autowired
    private FeedRedisCommands redisCommands;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties properties;

    @Test
    @DisplayName("Hazırlık akışı ve group'u kurar, tekrar penceresini ayarlar; ikinci kez çağrılması hata vermez")
    void givenEmptyRedis_whenPrepareTwice_thenGroupAndIdempotencyConfigured() {
        // When
        setup.prepare();
        setup.prepare();

        // Then
        final StreamInfo.XInfoGroups groups = redis.opsForStream().groups(properties.key());
        assertThat(groups.stream()).extracting(StreamInfo.XInfoGroup::groupName).containsExactly(properties.group());

        final List<Object> info = redisCommands.sync().xinfoStream(properties.key());
        assertThat(info).containsSequence("idmp-duration", properties.idempotencyWindow().toSeconds());
        assertThat(info).containsSequence("idmp-maxsize", properties.idempotencyMaxSize());
    }

    @Test
    @DisplayName("Hazırlık yeniden çalışınca hatırlanan id'ler silinmez: aynı event yine ayıklanır")
    void givenRecordedEvent_whenPrepareAgainAndRedeliver_thenStillDeduplicated() {
        // Given
        setup.prepare();

        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .build();

        final FeedEntryId first = adapter.append(event);

        // When
        setup.prepare();
        final FeedEntryId second = adapter.append(event);

        // Then
        assertThat(second).isEqualTo(first);
        assertThat(redis.opsForStream().size(properties.key())).isEqualTo(1L);
    }
}
