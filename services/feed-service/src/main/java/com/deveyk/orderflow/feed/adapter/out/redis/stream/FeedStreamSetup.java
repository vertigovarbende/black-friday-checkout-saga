package com.deveyk.orderflow.feed.adapter.out.redis.stream;

import com.deveyk.orderflow.feed.adapter.out.redis.support.FeedRedisCommands;
import com.deveyk.orderflow.feed.adapter.out.redis.support.RedisErrorReply;
import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.XCfgSetArgs;
import io.lettuce.core.XGroupCreateArgs;
import io.lettuce.core.XReadArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
@RequiredArgsConstructor
class FeedStreamSetup {

    static final String USE = "feed-stream-setup";

    private final FeedRedisCommands redis;
    private final RedisGuard redisGuard;
    private final FeedStreamProperties properties;

    @EventListener(ApplicationReadyEvent.class)
    public void prepare() {

        final boolean prepared = redisGuard.call(USE, this::createGroupAndConfigureIdempotency, () -> false);

        if (prepared) {
            return;
        }

        log.warn("Feed stream not prepared, Redis unavailable key={}: recorded events use the default idempotency window", properties.key());
    }

    private boolean createGroupAndConfigureIdempotency() {

        createGroup();
        configureIdempotency();
        return true;
    }

    private void createGroup() {
        try {
            redis.sync().xgroupCreate(XReadArgs.StreamOffset.from(properties.key(), "0"), properties.group(), XGroupCreateArgs.Builder.mkstream());
            log.info("Feed stream group created key={} group={}", properties.key(), properties.group());
        } catch (final RedisCommandExecutionException e) {
            if (!RedisErrorReply.hasCode(e, RedisErrorReply.BUSYGROUP)) {
                throw e;
            }
        }
    }

    private void configureIdempotency() {

        final Map<String, Object> info = pairs(redis.sync().xinfoStream(properties.key()));

        final long window = properties.idempotencyWindow().toSeconds();
        final long maxSize = properties.idempotencyMaxSize();

        if (Objects.equals(info.get("idmp-duration"), window) && Objects.equals(info.get("idmp-maxsize"), maxSize)) {
            return;
        }

        redis.sync().xcfgset(properties.key(), new XCfgSetArgs().idmpDuration(window).idmpMaxsize(maxSize));
        log.info("Feed stream idempotency configured key={} windowSeconds={} maxSize={}", properties.key(), window, maxSize);
    }

    private static Map<String, Object> pairs(final List<Object> info) {

        final Map<String, Object> pairs = new HashMap<>();

        if (info.size() == 1 && info.getFirst() instanceof Map<?, ?> map) {
            map.forEach((name, value) -> pairs.put(String.valueOf(name), value));
            return pairs;
        }

        for (int i = 0; i + 1 < info.size(); i += 2) {
            pairs.put(String.valueOf(info.get(i)), info.get(i + 1));
        }

        return pairs;
    }
}
