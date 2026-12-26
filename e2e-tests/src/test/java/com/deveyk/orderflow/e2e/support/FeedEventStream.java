package com.deveyk.orderflow.e2e.support;

import com.deveyk.orderflow.e2e.support.response.FeedEventResponse;
import org.awaitility.Awaitility;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

public final class FeedEventStream implements AutoCloseable {

    private static final String PATH = "/api/v1/feed";
    private static final String CONNECTED = "connected";
    private static final String HEARTBEAT = "heartbeat";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient client;
    private final List<FeedEventResponse> events = new CopyOnWriteArrayList<>();
    private final List<String> comments = new CopyOnWriteArrayList<>();
    private volatile Throwable failure;

    // Sadece okuyan thread kullanır.
    private String data;

    private FeedEventStream(final HttpClient client) {
        this.client = client;
    }

    // ":connected" gelene kadar bekler: ondan sonra yayınlanan olaylar bu bağlantıya gelir.
    static FeedEventStream open(final String feedServiceUrl, final String lastEventId) {

        final HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(CONNECT_TIMEOUT)
                .build();

        final HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(feedServiceUrl + PATH))
                .header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);

        if (lastEventId != null) {
            request.header(E2eHeaders.LAST_EVENT_ID, lastEventId);
        }

        final HttpResponse<Stream<String>> response = send(client, request.build());

        if (response.statusCode() != 200) {
            client.shutdownNow();
            throw new AssertionError("feed-service answered %d to %s".formatted(response.statusCode(), PATH));
        }

        final FeedEventStream stream = new FeedEventStream(client);
        Thread.ofVirtual().name("e2e-feed-reader").start(() -> stream.read(response.body()));

        Awaitility.await("feed connected")
                .atMost(CONNECT_TIMEOUT)
                .until(() -> stream.comments().contains(CONNECTED));

        return stream;
    }

    public List<FeedEventResponse> eventsOf(final UUID orderId) {
        return events().stream()
                .filter(event -> orderId.equals(event.orderId()))
                .toList();
    }

    public List<String> typesOf(final UUID orderId) {
        return eventsOf(orderId).stream()
                .map(FeedEventResponse::type)
                .toList();
    }

    // Tarayıcının yeniden bağlanırken gönderdiği değer.
    public String lastEventId() {
        final List<FeedEventResponse> received = events();
        return received.isEmpty() ? null : received.getLast().id();
    }

    // Bağlantı boştayken feed-service'in gönderdiği yorum (orderflow.feed.sse.heartbeat).
    public long heartbeats() {
        return comments().stream()
                .filter(HEARTBEAT::equals)
                .count();
    }

    public List<String> comments() {
        requireHealthy();
        return List.copyOf(comments);
    }

    @Override
    public void close() {
        // close() açık akışın bitmesini beklerdi; shutdownNow bağlantıyı keser, okuyan thread çıkar.
        client.shutdownNow();
    }

    private List<FeedEventResponse> events() {
        requireHealthy();
        return List.copyOf(events);
    }

    private void requireHealthy() {
        if (failure != null) {
            throw new AssertionError("feed stream failed", failure);
        }
    }

    private void read(final Stream<String> lines) {
        try (lines) {
            lines.forEach(this::onLine);
        } catch (final UncheckedIOException e) {
            // close() bağlantıyı kesti.
        } catch (final RuntimeException e) {
            failure = e;
        }
    }

    private void onLine(final String line) {

        if (line.isEmpty()) {
            dispatch();
            return;
        }

        if (line.startsWith(":")) {
            comments.add(line.substring(1).strip());
            return;
        }

        // id satırı atlanır: aynı değer gövdenin "id" alanında.
        if (line.startsWith("data:")) {
            final String value = line.substring("data:".length()).stripLeading();
            data = data == null ? value : data + "\n" + value;
        }
    }

    private void dispatch() {

        if (data == null) {
            return;
        }

        events.add(JSON.readValue(data, FeedEventResponse.class));
        data = null;
    }

    private static HttpResponse<Stream<String>> send(final HttpClient client, final HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofLines());
        } catch (final IOException e) {
            client.shutdownNow();
            throw new UncheckedIOException("feed-service is not reachable", e);
        } catch (final InterruptedException e) {
            client.shutdownNow();
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
