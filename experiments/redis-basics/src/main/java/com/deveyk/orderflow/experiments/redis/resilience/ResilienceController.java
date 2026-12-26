package com.deveyk.orderflow.experiments.redis.resilience;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Deney 8: Redis yavaş ya da yokken tek bir komut ve eşzamanlı istekler ne kadar bekler, nasıl biter?
@RestController
@RequestMapping("/resilience")
public class ResilienceController {

    static final String KEY = "exp:resilience:pings";

    private final StringRedisTemplate redis;
    private final URI pingUri;

    public ResilienceController(final StringRedisTemplate redis, @Value("${server.port}") final int port) {
        this.redis = redis;
        this.pingUri = URI.create("http://localhost:" + port + "/resilience/ping");
    }

    // Redis'e tek INCR. Hata olursa 503 ve hatanın sınıfı; süre her durumda.
    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        final long startedAt = System.nanoTime();
        final Map<String, Object> result = new LinkedHashMap<>();

        try {
            result.put("value", redis.opsForValue().increment(KEY));
            result.put("outcome", "ok");
        } catch (final RuntimeException e) {
            final Throwable root = rootCause(e);
            result.put("outcome", root.getClass().getSimpleName());
            result.put("message", root.getMessage());
        }

        result.put("durationMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));

        if ("ok".equals(result.get("outcome"))) {
            return ResponseEntity.ok(result);
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
    }

    // `requests` adet /resilience/ping'i aynı anda kendine HTTP ile atar: istekler Tomcat'in thread'lerinden geçer.
    @PostMapping("/load")
    public Map<String, Object> load(@RequestParam(defaultValue = "50") final int requests) {
        final List<Long> durations = Collections.synchronizedList(new ArrayList<>());
        final Map<String, Integer> outcomes = Collections.synchronizedMap(new TreeMap<>());

        try (HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .connectTimeout(Duration.ofSeconds(5))
                .build()) {

            final HttpRequest request = HttpRequest.newBuilder(pingUri)
                    .timeout(Duration.ofSeconds(120))
                    .GET()
                    .build();

            final List<CompletableFuture<Void>> calls = new ArrayList<>(requests);
            for (int i = 0; i < requests; i++) {
                final long startedAt = System.nanoTime();
                calls.add(client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                        .handle((response, error) -> {
                            durations.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
                            outcomes.merge(outcomeOf(response, error), 1, Integer::sum);
                            return null;
                        }));
            }
            CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).join();
        }

        final List<Long> sorted = new ArrayList<>(durations);
        Collections.sort(sorted);

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("requests", requests);
        result.put("outcomes", outcomes);
        result.put("minMs", sorted.getFirst());
        result.put("p50Ms", sorted.get(sorted.size() / 2));
        result.put("maxMs", sorted.getLast());

        return result;
    }

    private static String outcomeOf(final HttpResponse<Void> response, final Throwable error) {
        if (error != null) {
            return rootCause(error).getClass().getSimpleName();
        }
        return "HTTP " + response.statusCode();
    }

    private static Throwable rootCause(final Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root;
    }
}
