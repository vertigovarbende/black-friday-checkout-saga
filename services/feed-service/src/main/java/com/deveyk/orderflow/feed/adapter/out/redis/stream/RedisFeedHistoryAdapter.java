package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedHistoryPort;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
class RedisFeedHistoryAdapter implements FeedHistoryPort {

    static final String USE = "feed-history";

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;
    private final FeedStreamProperties properties;

    @Override
    public List<FeedEntry> latest(final int limit) {
        return redisGuard.call(USE, () -> readLatest(limit), List::of);
    }

    @Override
    public List<FeedEntry> latestAfter(final FeedEntryId lastSeen, final int limit) {
        return redisGuard.call(USE, () -> readLatestAfter(lastSeen, limit), List::of);
    }

    // XREVRANGE <akış> + - COUNT n
    private List<FeedEntry> readLatest(final int limit) {

        final List<MapRecord<String, Object, Object>> records = redis.opsForStream()
                .reverseRange(properties.key(), Range.unbounded(), Limit.limit().count(limit));

        return oldestFirst(records, null, limit);
    }

    // XREVRANGE <akış> + <lastSeen> COUNT n+1: son görülenin kendisi atlanır.
    private List<FeedEntry> readLatestAfter(final FeedEntryId lastSeen, final int limit) {

        final List<MapRecord<String, Object, Object>> records = redis.opsForStream()
                .reverseRange(properties.key(), Range.rightUnbounded(Range.Bound.inclusive(lastSeen.value())), Limit.limit().count(limit + 1));

        return oldestFirst(records, lastSeen, limit);
    }

    // XREVRANGE en yeniden eskiye döner: en fazla limit kayıt alınır, sonra ters çevrilir.
    private static List<FeedEntry> oldestFirst(final List<MapRecord<String, Object, Object>> records,
                                               final FeedEntryId skipped,
                                               final int limit) {

        if (records == null) {
            return List.of();
        }

        final List<FeedEntry> entries = new ArrayList<>();

        for (final MapRecord<String, Object, Object> record : records) {
            if (entries.size() == limit) {
                break;
            }
            if (skipped != null && record.getId().getValue().equals(skipped.value())) {
                continue;
            }
            toEntry(record, entries);
        }

        Collections.reverse(entries);
        return entries;
    }

    private static void toEntry(final MapRecord<String, Object, Object> record, final List<FeedEntry> entries) {

        final Map<String, String> fields = new LinkedHashMap<>();
        record.getValue().forEach((name, value) -> fields.put(String.valueOf(name), String.valueOf(value)));

        try {
            entries.add(new FeedEntry(new FeedEntryId(record.getId().getValue()), StreamFieldsToFeedEventMapper.toEvent(fields)));
        } catch (final RuntimeException e) {
            log.debug("Unreadable feed entry skipped in replay entryId={}", record.getId().getValue(), e);
        }
    }
}
