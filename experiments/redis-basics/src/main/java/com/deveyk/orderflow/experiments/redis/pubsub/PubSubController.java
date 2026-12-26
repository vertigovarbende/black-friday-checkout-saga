package com.deveyk.orderflow.experiments.redis.pubsub;

import jakarta.annotation.PreDestroy;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.types.RedisClientInfo;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

// Deney 11: Pub/Sub. Bütün adımlar aynı kanalı kullanır: exp:pubsub:feed.
// Aboneler bu instance'ta yaşar; iki instance'la (8200, 8201) fan-out görülür.
@RestController
@RequestMapping("/pubsub")
public class PubSubController {

    static final String CHANNEL = "exp:pubsub:feed";

    private final StringRedisTemplate redis;
    private final DataRedisProperties redisProperties;
    private final Map<String, ExperimentSubscriber> subscribers = new ConcurrentHashMap<>();

    public PubSubController(final StringRedisTemplate redis, final DataRedisProperties redisProperties) {
        this.redis = redis;
        this.redisProperties = redisProperties;
    }

    // Kanala bir abone açar. mode=inline: listener I/O thread'inde delayMs bekler; mode=queue: kuyruğa bırakır,
    // ayrı thread delayMs bekleyerek işler.
    @PostMapping("/subscribers")
    public Map<String, Object> subscribe(@RequestParam final String name,
                                         @RequestParam(defaultValue = ExperimentSubscriber.INLINE) final String mode,
                                         @RequestParam(defaultValue = "0") final long delayMs) {

        if (!ExperimentSubscriber.INLINE.equals(mode) && !ExperimentSubscriber.QUEUE.equals(mode)) {
            throw new IllegalArgumentException("mode must be inline or queue: " + mode);
        }
        if (subscribers.containsKey(name)) {
            throw new IllegalStateException("subscriber already exists: " + name);
        }
        final ExperimentSubscriber subscriber = new ExperimentSubscriber(name, mode, delayMs,
                redisProperties.getHost(), redisProperties.getPort(), CHANNEL);
        subscribers.put(name, subscriber);
        return subscriber.snapshot();
    }

    // Her abonenin son gördüğü yayın (runId) için: kaç mesaj geldi, kaçı işlendi, hangi seq'ler gelmedi.
    @GetMapping("/subscribers")
    public List<Map<String, Object>> subscribers() {
        return subscribers.values().stream()
                .map(ExperimentSubscriber::snapshot)
                .toList();
    }

    @DeleteMapping("/subscribers/{name}")
    public Map<String, Object> unsubscribe(@PathVariable final String name) {
        final ExperimentSubscriber subscriber = subscribers.remove(name);
        if (subscriber == null) {
            throw new IllegalArgumentException("no such subscriber: " + name);
        }
        subscriber.close();
        return Map.of("closed", name);
    }

    @DeleteMapping
    public Map<String, Object> unsubscribeAll() {
        final List<String> names = List.copyOf(subscribers.keySet());
        names.forEach(name -> subscribers.remove(name).close());
        return Map.of("closed", names);
    }

    @PreDestroy
    void closeSubscribers() {
        unsubscribeAll();
    }

    // count mesaj yayınlar (seq 0..count-1, sizeBytes dolgu, aralarında intervalMs). kill=<ad>&killAt=<seq>: o seq'ten
    // önce o abonenin bağlantısı CLIENT KILL <addr> ile koparılır. Her sampleEvery mesajda CLIENT LIST'ten abonelerin
    // çıkış tamponu (omem) okunur.
    @PostMapping("/publish")
    public Map<String, Object> publish(@RequestParam(defaultValue = "10") final int count,
                                       @RequestParam(defaultValue = "0") final long intervalMs,
                                       @RequestParam(defaultValue = "100") final int sizeBytes,
                                       @RequestParam(required = false) final String kill,
                                       @RequestParam(defaultValue = "-1") final int killAt,
                                       @RequestParam(defaultValue = "500") final int sampleEvery) {

        final String runId = Long.toString(System.currentTimeMillis());
        final String padding = "x".repeat(Math.max(0, sizeBytes));
        final byte[] channel = CHANNEL.getBytes(StandardCharsets.UTF_8);
        final Map<Long, Integer> receivers = new TreeMap<>();
        final Map<String, Long> maxOmemBytes = new TreeMap<>();
        int firstZeroReceivers = -1;
        int lastZeroReceivers = -1;
        String killed = null;

        final long startedAt = System.nanoTime();
        for (int seq = 0; seq < count; seq++) {
            if (kill != null && seq == killAt) {
                killed = killClient(kill);
            }
            final byte[] message = ExperimentSubscriber.Message.format(runId, seq, count, padding)
                    .getBytes(StandardCharsets.UTF_8);
            final Long delivered = redis.execute((RedisCallback<Long>) connection -> connection.publish(channel, message));
            final long n = delivered == null ? 0 : delivered;
            receivers.merge(n, 1, Integer::sum);
            if (n == 0) {
                if (firstZeroReceivers < 0) {
                    firstZeroReceivers = seq;
                }
                lastZeroReceivers = seq;
            }
            if (seq % sampleEvery == 0) {
                sampleOmem(maxOmemBytes);
            }
            sleep(intervalMs);
        }
        final long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
        final Map<String, Long> omemAtEnd = new TreeMap<>();
        sampleOmem(omemAtEnd);
        sampleOmem(maxOmemBytes);

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("runId", runId);
        result.put("published", count);
        result.put("durationMs", durationMs);
        result.put("receivers", receivers);
        result.put("zeroReceiversSeqs", firstZeroReceivers < 0 ? null : firstZeroReceivers + "-" + lastZeroReceivers);
        result.put("killed", killed);
        result.put("maxOmemBytes", maxOmemBytes);
        result.put("omemAtEndBytes", omemAtEnd);
        return result;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(final IllegalArgumentException exception) {
        return Map.of("error", exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict(final IllegalStateException exception) {
        return Map.of("error", exception.getMessage());
    }

    private String killClient(final String name) {
        final String clientName = ExperimentSubscriber.CLIENT_NAME_PREFIX + name;
        for (final RedisClientInfo client : clientList()) {
            if (clientName.equals(client.get("name"))) {
                // CLIENT KILL ID tamsayı döner, Spring Data'nın ham execute'u durum cevabı bekler; adresle kill "OK" döner.
                final String addr = client.get("addr");
                final int colon = addr.lastIndexOf(':');
                final String host = addr.substring(0, colon);
                final int port = Integer.parseInt(addr.substring(colon + 1));
                redis.execute((RedisCallback<Void>) connection -> {
                    connection.serverCommands().killClient(host, port);
                    return null;
                });
                return clientName + " (addr " + addr + ")";
            }
        }
        return clientName + " not found";
    }

    private void sampleOmem(final Map<String, Long> omemByName) {
        for (final RedisClientInfo client : clientList()) {
            final String name = client.get("name");
            if (name != null && name.startsWith(ExperimentSubscriber.CLIENT_NAME_PREFIX)) {
                omemByName.merge(name, Long.parseLong(client.get("omem")), Math::max);
            }
        }
    }

    private List<RedisClientInfo> clientList() {
        return redis.execute((RedisCallback<List<RedisClientInfo>>) connection -> connection.serverCommands().getClientList());
    }

    private static void sleep(final long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
