package com.deveyk.orderflow.feed.adapter.in.scheduling;

import com.deveyk.orderflow.feed.config.properties.FeedStreamProperties;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.FeedValidTestData;
import com.deveyk.orderflow.feed.testsupport.builder.FeedKafkaEvents;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Servis içinde uçtan uca: Kafka → listener → akış (XADD IDMP) → döngünün turu (XREADGROUP CLAIM) → Pub/Sub → SSE.
// Döngü testlerde kapalı, turu test çalıştırır: ayrı context gerekmez.
class FeedLiveFlowIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private FeedStreamConsumer consumer;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private FeedStreamProperties properties;

    private MvcResult sse;

    // Async isteği tamamlamak SSE bağlantısını kapatır (emitter'ın onCompletion'ı).
    @AfterEach
    void closeSse() {

        if (sse == null) {
            return;
        }

        sse.getRequest().getAsyncContext().complete();
    }

    @Test
    @DisplayName("Kafka'ya düşen sipariş olayı akışa yazılır, döngü yayınlar ve açık SSE bağlantısına stream id'siyle gelir")
    void givenOpenSseStream_whenOrderCreatedInKafka_thenBrowserReceivesIt() throws Exception {
        // Given
        sse = orderflowMockMvc.perform(MockMvcRequestBuilders.get("/api/v1/feed"))
                .andExpect(MockMvcResultMatchers.request().asyncStarted())
                .andReturn();

        final UUID eventId = UUID.randomUUID();
        final OrderflowEvent<OrderCreatedPayload> event = FeedKafkaEvents.orderCreated(eventId, FeedValidTestData.Order.ID);

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, event);

        // Then: group FLUSHDB ile silindi; ilk tur onu yeniden kurar, sonraki turlar kaydı okur
        Awaitility.await("order event on the SSE stream")
                .atMost(TIMEOUT)
                .until(() -> {
                    consumer.pollOnce();
                    return body().contains("\"eventId\":\"" + eventId + "\"");
                });

        final String entryId = redis.opsForStream().range(properties.key(), Range.unbounded())
                .getFirst()
                .getId()
                .getValue();

        assertThat(body())
                .contains("id:" + entryId + "\n")
                .contains("\"type\":\"ORDER_CREATED\"")
                .contains("\"amount\":\"514.80\"");
    }

    private String body() throws Exception {
        return sse.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
