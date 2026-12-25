package com.deveyk.orderflow.feed.testsupport;

import com.deveyk.orderflow.shared.testsupport.LogTrackerConfiguration;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import com.deveyk.orderflow.shared.testsupport.messaging.MessagePublisher;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

@SpringBootTest
@AutoConfigureTracing
@Import(FeedTestTopicConfiguration.class)
public abstract class FeedTestContainerConfiguration extends LogTrackerConfiguration {

    protected static final KafkaContainer KAFKA = OrderflowContainers.kafka();
    protected static final GenericContainer<?> REDIS = OrderflowContainers.redis();

    private static final Duration LISTENER_ASSIGNMENT_TIMEOUT = Duration.ofSeconds(30);

    static {
        Startables.deepStart(KAFKA, REDIS).join();
    }

    @DynamicPropertySource
    static void overrideProperties(final DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("orderflow.kafka.topics.replication-factor", () -> "1");   // Tek broker: topic'ler RF 1 ile açılır.
        registry.add("orderflow.kafka.topics.min-insync-replicas", () -> "1");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(OrderflowContainers.REDIS_PORT));
        registry.add("management.tracing.export.otlp.enabled", () -> "false");
        registry.add("orderflow.feed.consumer.enabled", () -> "false");
    }

    @Autowired
    private StringRedisTemplate redisTemplate;

    protected MessagePublisher messagePublisher;

    @BeforeEach
    void cleanRedis() {
        flushDb(redisTemplate);
    }

    @BeforeEach
    void awaitListenerAssignment(@Autowired final KafkaListenerEndpointRegistry registry) {
        Awaitility.await("all Kafka listeners have partitions assigned")
                .atMost(LISTENER_ASSIGNMENT_TIMEOUT)
                .until(() -> registry.getListenerContainers().stream()
                        .allMatch(container -> container.getAssignedPartitions() != null && !container.getAssignedPartitions().isEmpty()));
    }

    @BeforeEach
    void setUpMessagePublisher(@Autowired final JsonMapper jsonMapper) {
        messagePublisher = MessagePublisher.on(KAFKA.getBootstrapServers(), jsonMapper);
    }

    @AfterEach
    void closeMessagePublisher() {
        messagePublisher.close();
    }

    private static void flushDb(final StringRedisTemplate redisTemplate) {
        redisTemplate.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }
}
