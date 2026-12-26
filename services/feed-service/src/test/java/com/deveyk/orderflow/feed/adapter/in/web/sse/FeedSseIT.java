package com.deveyk.orderflow.feed.adapter.in.web.sse;

import com.deveyk.orderflow.feed.application.feed.model.FeedEntry;
import com.deveyk.orderflow.feed.application.feed.port.FeedBroadcastPort;
import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEventType;
import com.deveyk.orderflow.feed.testsupport.FeedTestContainerConfiguration;
import com.deveyk.orderflow.feed.testsupport.builder.FeedEventBuilder;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;

// SSE MockMvc'de async istek: gövde yazıldıkça okunur. Heartbeat testlerde 1 sn (taban sınıf).
class FeedSseIT extends FeedTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final String FEED_PATH = "/api/v1/feed";

    @Autowired
    private FeedSseConnectionRegistry registry;

    @Autowired
    private FeedStreamPort feedStreamPort;

    @Autowired
    private FeedBroadcastPort feedBroadcastPort;

    @AfterEach
    void closeConnections() {
        registry.closeAll();
    }

    @Test
    @DisplayName("Kanala yayınlanan olay SSE'ye stream id'si olay id'si olarak, JSON gövdeyle gider")
    void givenOpenStream_whenEventBroadcast_thenSentWithEntryIdAndJson() throws Exception {
        // Given
        final MockHttpServletResponse stream = open(MockMvcRequestBuilders.get(FEED_PATH));

        final FeedEvent event = new FeedEventBuilder()
                .withValidValues()
                .withType(FeedEventType.PAYMENT_CAPTURED)
                .build();
        final FeedEntryId entryId = feedStreamPort.append(event);
        final FeedEntry entry = new FeedEntry(entryId, event);

        // When: abonelik açılışta asenkron kurulur; gelene kadar yeniden yayınlanır
        Awaitility.await("event on the SSE stream")
                .atMost(TIMEOUT)
                .pollInterval(Duration.ofMillis(200))
                .until(() -> {
                    feedBroadcastPort.publish(entry);
                    return body(stream).contains(idLine(entryId));
                });

        // Then
        assertThat(body(stream))
                .startsWith(":" + FeedSseConnection.CONNECTED)
                .contains("\"eventId\":\"" + event.getEventId() + "\"")
                .contains("\"type\":\"PAYMENT_CAPTURED\"")
                .contains("\"amount\":\"514.80\"");
    }

    @Test
    @DisplayName("Last-Event-ID ile bağlanan tarayıcıya kaçırdığı kayıtlar akıştan geri verilir; gördüğü gelmez")
    void givenLastEventId_whenOpen_thenMissedEntriesReplayed() throws Exception {
        // Given
        final FeedEntryId seen = feedStreamPort.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        final FeedEntryId missed = feedStreamPort.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        // When
        final MockHttpServletResponse stream = open(MockMvcRequestBuilders.get(FEED_PATH)
                .header("Last-Event-ID", seen.value()));

        // Then
        Awaitility.await("missed entry replayed")
                .atMost(TIMEOUT)
                .until(() -> body(stream).contains(idLine(missed)));

        assertThat(body(stream)).doesNotContain(idLine(seen));
    }

    @Test
    @DisplayName("Last-Event-ID olmadan bağlanan tarayıcıya son kayıtlar eskiden yeniye gelir (panel boş açılmaz)")
    void givenNoLastEventId_whenOpen_thenLatestEntriesOldestFirst() throws Exception {
        // Given
        final FeedEntryId first = feedStreamPort.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        final FeedEntryId second = feedStreamPort.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        // When
        final MockHttpServletResponse stream = open(MockMvcRequestBuilders.get(FEED_PATH));

        // Then
        Awaitility.await("latest entries on the SSE stream")
                .atMost(TIMEOUT)
                .until(() -> body(stream).contains(idLine(second)));

        assertThat(body(stream).indexOf(idLine(first))).isNotNegative().isLessThan(body(stream).indexOf(idLine(second)));
    }

    @Test
    @DisplayName("Geçersiz Last-Event-ID ilk bağlantı sayılır: son kayıtlar gelir, bağlantı açık kalır")
    void givenInvalidLastEventId_whenOpen_thenTreatedAsFirstConnection() throws Exception {
        // Given
        final FeedEntryId existing = feedStreamPort.append(new FeedEventBuilder()
                .withValidValues()
                .build());

        // When
        final MockHttpServletResponse stream = open(MockMvcRequestBuilders.get(FEED_PATH)
                .header("Last-Event-ID", "not-an-id"));

        // Then
        Awaitility.await("heartbeat on the SSE stream")
                .atMost(TIMEOUT)
                .until(() -> body(stream).contains(":" + FeedSseConnection.HEARTBEAT));

        assertThat(body(stream)).contains(idLine(existing));
    }

    @Test
    @DisplayName("Panel sayfası / adresinde açılır ve akışa EventSource ile bağlanır")
    void givenPanel_whenGetRoot_thenIndexServed() throws Exception {
        // When / Then
        orderflowMockMvc.perform(MockMvcRequestBuilders.get("/"))
                .andExpect(MockMvcResultMatchers.forwardedUrl("index.html"));

        orderflowMockMvc.perform(MockMvcRequestBuilders.get("/index.html"))
                .andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(MockMvcResultMatchers.content().string(containsString("new EventSource(\"" + FEED_PATH + "\")")));
    }

    private MockHttpServletResponse open(final MockHttpServletRequestBuilder request) throws Exception {

        final MvcResult result = orderflowMockMvc.perform(request)
                .andExpect(MockMvcResultMatchers.request().asyncStarted())
                .andReturn();

        return result.getResponse();
    }

    private static String body(final MockHttpServletResponse response) throws Exception {
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    private static String idLine(final FeedEntryId entryId) {
        return "id:" + entryId.value() + "\n";
    }
}
