package com.deveyk.orderflow.feed.adapter.out.redis;

import com.deveyk.orderflow.feed.config.FeedConsumerProperties;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.StringCodec;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
class FeedRedisCommands implements DisposableBean {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMillis(200);

    private final Duration timeout;
    private final Duration blockingTimeout;
    private final LettuceConnectionFactory connectionFactory;

    private volatile StatefulRedisConnection<String, String> connection;
    private volatile StatefulRedisConnection<String, String> blockingConnection;

    FeedRedisCommands(final LettuceConnectionFactory connectionFactory,
                      final DataRedisProperties redisProperties,
                      final FeedConsumerProperties consumerProperties) {

        this.connectionFactory = connectionFactory;
        this.timeout = redisProperties.getTimeout() != null ? redisProperties.getTimeout() : DEFAULT_TIMEOUT;
        this.blockingTimeout = consumerProperties.block().plusSeconds(1);

    }

    RedisCommands<String, String> sync() {
        StatefulRedisConnection<String, String> current = connection;

        if (current == null) {
            synchronized (this) {
                if (connection == null) {
                    connection = connect(timeout);
                }
                current = connection;
            }
        }

        return current.sync();
    }

    RedisCommands<String, String> blockingSync() {

        StatefulRedisConnection<String, String> current = blockingConnection;

        if (current == null) {
            synchronized (this) {
                if (blockingConnection == null) {
                    blockingConnection = connect(blockingTimeout);
                }
                current = blockingConnection;
            }
        }

        return current.sync();
    }

    @Override
    public void destroy() {
        if (connection != null) {
            connection.close();
        }
        if (blockingConnection != null) {
            blockingConnection.close();
        }
    }

    private StatefulRedisConnection<String, String> connect(final Duration commandTimeout) {

        final RedisClient client = (RedisClient) connectionFactory.getRequiredNativeClient();
        final StatefulRedisConnection<String, String> opened = client.connect(StringCodec.UTF8);
        opened.setTimeout(commandTimeout);
        return opened;

    }
}
