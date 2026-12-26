package com.deveyk.orderflow.feed.adapter.out.redis.support;

import com.deveyk.orderflow.feed.config.properties.FeedConsumerProperties;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

@Component
public class FeedRedisCommands implements SmartLifecycle {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMillis(200);

    static final int PHASE = Integer.MAX_VALUE - 1000;

    private final LettuceConnectionFactory connectionFactory;
    private final LazyConnection connection;
    private final LazyConnection blockingConnection;

    private volatile boolean running;

    FeedRedisCommands(final LettuceConnectionFactory connectionFactory,
                      final DataRedisProperties redisProperties,
                      final FeedConsumerProperties consumerProperties) {

        final Duration timeout = redisProperties.getTimeout() != null ? redisProperties.getTimeout() : DEFAULT_TIMEOUT;
        final Duration blockingTimeout = consumerProperties.block().plusSeconds(1);

        this.connectionFactory = connectionFactory;
        this.connection = new LazyConnection(() -> connect(timeout));
        this.blockingConnection = new LazyConnection(() -> connect(blockingTimeout));

    }

    @Override
    public void start() {
        running = true;
    }

    @Override
    public void stop() {
        running = false;
        connection.close();
        blockingConnection.close();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return PHASE;
    }

    public RedisCommands<String, String> sync() {
        return connection.get().sync();
    }

    public RedisCommands<String, String> blockingSync() {
        return blockingConnection.get().sync();
    }

    public StatefulRedisPubSubConnection<String, String> connectPubSub() {
        return client().connectPubSub(StringCodec.UTF8);
    }

    private StatefulRedisConnection<String, String> connect(final Duration commandTimeout) {

        final StatefulRedisConnection<String, String> opened = client().connect(StringCodec.UTF8);
        opened.setTimeout(commandTimeout);
        return opened;
    }

    private RedisClient client() {
        return (RedisClient) connectionFactory.getRequiredNativeClient();
    }

    private static final class LazyConnection {

        private final Supplier<StatefulRedisConnection<String, String>> opener;
        private volatile StatefulRedisConnection<String, String> opened;

        private LazyConnection(final Supplier<StatefulRedisConnection<String, String>> opener) {
            this.opener = opener;
        }

        private StatefulRedisConnection<String, String> get() {

            final StatefulRedisConnection<String, String> current = opened;

            if (current != null) {
                return current;
            }

            synchronized (this) {
                if (opened == null) {
                    opened = opener.get();
                }
                return opened;
            }
        }

        private synchronized void close() {

            if (opened == null) {
                return;
            }

            opened.close();
            opened = null;
        }
    }
}
