package com.deveyk.orderflow.feed.adapter.out.redis;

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

    private final LettuceConnectionFactory connectionFactory;
    private final Duration timeout;
    private volatile StatefulRedisConnection<String, String> connection;

    FeedRedisCommands(final LettuceConnectionFactory connectionFactory, final DataRedisProperties redisProperties) {
        this.connectionFactory = connectionFactory;
        this.timeout = redisProperties.getTimeout() != null ? redisProperties.getTimeout() : DEFAULT_TIMEOUT;
    }

    RedisCommands<String, String> sync() {
        StatefulRedisConnection<String, String> current = connection;
        if (current == null) {
            synchronized (this) {
                if (connection == null) {
                    connection = connect();
                }
                current = connection;
            }
        }
        return current.sync();
    }

    @Override
    public void destroy() {
        if (connection != null) {
            connection.close();
        }
    }

    private StatefulRedisConnection<String, String> connect() {
        final RedisClient client = (RedisClient) connectionFactory.getRequiredNativeClient();
        final StatefulRedisConnection<String, String> opened = client.connect(StringCodec.UTF8);
        opened.setTimeout(timeout);
        return opened;
    }
}
