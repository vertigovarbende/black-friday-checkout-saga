package com.deveyk.orderflow.experiments.redis.lock;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

// Deney 10: distributed lock. Bütün adımlar aynı kilidi kullanır: exp:lock:job.
@RestController
@RequestMapping("/lock")
public class LockController {

    static final String LOCK_KEY = "exp:lock:job";
    static final String FENCE_KEY = "exp:lock:fence";
    static final String OTHER_LOCK_KEY = "exp:lock:other";
    static final String FILL_PREFIX = "exp:lock:fill:";

    private static final String CHECK_THEN_SET = "check-then-set";
    private static final String SET_NX = "set-nx";
    private static final String DEL = "del";
    private static final String OWNER_LUA = "owner-lua";

    private final RedisLock lock;
    private final StringRedisTemplate redis;
    private final FencedStore store = new FencedStore();

    public LockController(final RedisLock lock, final StringRedisTemplate redis) {
        this.lock = lock;
        this.redis = redis;
    }

    // Deney 10.1: workers thread'in her biri rounds kez kilidi dener; alan holdMs tutar, sonra kendi kilidini bırakır.
    // Bellekteki sayaç aynı anda kaç sahip olduğunu sayar.
    @PostMapping("/race")
    public Map<String, Object> race(@RequestParam final String mode,
                                    @RequestParam(defaultValue = "16") final int workers,
                                    @RequestParam(defaultValue = "20") final int rounds,
                                    @RequestParam(defaultValue = "50") final long holdMs,
                                    @RequestParam(defaultValue = "1000") final long ttlMs) throws Exception {

        requireOneOf(mode, CHECK_THEN_SET, SET_NX);
        final AtomicInteger holders = new AtomicInteger();
        final AtomicInteger maxHolders = new AtomicInteger();
        final AtomicInteger overlaps = new AtomicInteger();
        final AtomicInteger acquisitions = new AtomicInteger();
        final CountDownLatch start = new CountDownLatch(1);
        final List<Future<?>> futures = new ArrayList<>();

        final long startedAt = System.currentTimeMillis();
        try (ExecutorService executor = Executors.newFixedThreadPool(workers)) {
            for (int w = 0; w < workers; w++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int r = 0; r < rounds; r++) {
                        final String token = UUID.randomUUID().toString();
                        final boolean acquired = SET_NX.equals(mode)
                                ? lock.tryAcquireNx(LOCK_KEY, token, ttlMs)
                                : lock.tryAcquireCheckThenSet(LOCK_KEY, token, ttlMs);
                        if (!acquired) {
                            Thread.sleep(5);
                            continue;
                        }
                        acquisitions.incrementAndGet();
                        final int now = holders.incrementAndGet();
                        maxHolders.accumulateAndGet(now, Math::max);
                        if (now > 1) {
                            overlaps.incrementAndGet();
                        }
                        Thread.sleep(holdMs);
                        holders.decrementAndGet();
                        lock.releaseIfOwner(LOCK_KEY, token);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (final Future<?> future : futures) {
                future.get(5, TimeUnit.MINUTES);
            }
        }

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", mode);
        result.put("attempts", workers * rounds);
        result.put("acquisitions", acquisitions.get());
        result.put("maxConcurrentHolders", maxHolders.get());
        result.put("overlaps", overlaps.get());
        result.put("durationMs", System.currentTimeMillis() - startedAt);
        return result;
    }

    // Deney 10.2: A kilidi ttlMs için alır, pauseMs durur (kilit o arada dolar). B, A'nın kilidi dolunca alır ve
    // holdMs tutar. A uyanıp release yoluyla "kendi" kilidini bırakır; hemen ardından C dener.
    @PostMapping("/release")
    public Map<String, Object> release(@RequestParam final String release,
                                       @RequestParam(defaultValue = "500") final long ttlMs,
                                       @RequestParam(defaultValue = "800") final long pauseMs,
                                       @RequestParam(defaultValue = "2000") final long holdMs) throws Exception {

        requireOneOf(release, DEL, OWNER_LUA);
        requirePauseLongerThanTtl(ttlMs, pauseMs);
        redis.delete(LOCK_KEY);

        final String a = "A-" + UUID.randomUUID();
        final String b = "B-" + UUID.randomUUID();
        final String c = "C-" + UUID.randomUUID();

        final boolean aAcquired = lock.tryAcquireNx(LOCK_KEY, a, ttlMs);
        final CompletableFuture<Boolean> bAcquired = CompletableFuture.supplyAsync(() -> {
            sleep(ttlMs + 50);
            return lock.tryAcquireNx(LOCK_KEY, b, holdMs);
        });

        sleep(pauseMs);
        final String ownerBeforeARelease = lock.owner(LOCK_KEY);
        final boolean aReleased = DEL.equals(release) ? lock.releaseByDel(LOCK_KEY) : lock.releaseIfOwner(LOCK_KEY, a);
        final boolean cAcquired = lock.tryAcquireNx(LOCK_KEY, c, holdMs);
        final String ownerAfter = lock.owner(LOCK_KEY);

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("release", release);
        result.put("aAcquired", aAcquired);
        result.put("bAcquired", bAcquired.get(5, TimeUnit.SECONDS));
        result.put("ownerBeforeARelease", label(ownerBeforeARelease));
        result.put("aReleaseDeletedSomething", aReleased);
        result.put("cAcquiredWhileBHeld", cAcquired);
        result.put("ownerAfter", label(ownerAfter));
        return result;
    }

    // Deney 10.3: A kilidi alır (fencing token INCR ile), pauseMs durur. B, A'nın kilidi dolunca alır, depoya yazar.
    // A uyanır ve kilidi hâlâ tuttuğunu sanarak depoya yazar. watchdog=true: A durmuşken ayrı bir thread A'nın kilidini
    // ttlMs / 3'te bir uzatır.
    @PostMapping("/fencing")
    public Map<String, Object> fencing(@RequestParam(defaultValue = "false") final boolean fencing,
                                       @RequestParam(defaultValue = "false") final boolean watchdog,
                                       @RequestParam(defaultValue = "500") final long ttlMs,
                                       @RequestParam(defaultValue = "800") final long pauseMs) throws Exception {

        requirePauseLongerThanTtl(ttlMs, pauseMs);
        redis.delete(LOCK_KEY);
        store.clear();

        final String a = "A-" + UUID.randomUUID();
        final String b = "B-" + UUID.randomUUID();

        lock.tryAcquireNx(LOCK_KEY, a, ttlMs);
        final long aToken = lock.nextFencingToken(FENCE_KEY);

        final AtomicInteger extensions = new AtomicInteger();
        final ScheduledExecutorService watchdogThread = Executors.newSingleThreadScheduledExecutor();
        if (watchdog) {
            watchdogThread.scheduleAtFixedRate(() -> {
                if (lock.extendIfOwner(LOCK_KEY, a, ttlMs)) {
                    extensions.incrementAndGet();
                }
            }, ttlMs / 3, ttlMs / 3, TimeUnit.MILLISECONDS);
        }

        // B, A'nın kilidi dolunca dener; alamazsa A uyanana kadar 50 ms'de bir tekrar dener. Alırsa depoya yazar.
        final long bDeadline = System.currentTimeMillis() + pauseMs - 20;
        final CompletableFuture<Map<String, Object>> bSide = CompletableFuture.supplyAsync(() -> {
            sleep(ttlMs + 50);
            final Map<String, Object> side = new LinkedHashMap<>();
            int attempts = 1;
            boolean acquired = lock.tryAcquireNx(LOCK_KEY, b, pauseMs * 3);
            while (!acquired && System.currentTimeMillis() < bDeadline) {
                sleep(50);
                attempts++;
                acquired = lock.tryAcquireNx(LOCK_KEY, b, pauseMs * 3);
            }
            side.put("bAcquired", acquired);
            side.put("bAttempts", attempts);
            if (acquired) {
                final long bToken = lock.nextFencingToken(FENCE_KEY);
                side.put("bToken", bToken);
                side.put("bWriteAccepted", store.write("B", bToken, fencing));
            }
            return side;
        });

        final Map<String, Object> bResult;
        final boolean aWriteAccepted;
        final String ownerWhenAWrote;
        try {
            sleep(pauseMs);
            bResult = bSide.get(5, TimeUnit.SECONDS);
            aWriteAccepted = store.write("A", aToken, fencing);
            ownerWhenAWrote = lock.owner(LOCK_KEY);
        } finally {
            watchdogThread.shutdownNow();
        }
        lock.releaseIfOwner(LOCK_KEY, a);

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("fencing", fencing);
        result.put("watchdog", watchdog);
        result.put("aToken", aToken);
        result.putAll(bResult);
        result.put("ownerWhenAWrote", label(ownerWhenAWrote));
        result.put("aWriteAccepted", aWriteAccepted);
        result.put("watchdogExtensions", extensions.get());
        result.put("finalValue", store.value());
        result.put("writes", store.writes());
        return result;
    }

    // Deney 10.4: kilidi uzun TTL ile alır, sonra TTL'siz dolgu key'leri yazar (mb MB, 10 KB'lık değerler). Redis'in
    // maxmemory'si ve politikası redis-cli ile önceden ayarlanır.
    @PostMapping("/fill")
    public Map<String, Object> fill(@RequestParam(defaultValue = "10") final int mb,
                                    @RequestParam(defaultValue = "600") final long lockTtlSec) {

        final String token = "F-" + UUID.randomUUID();
        final boolean acquired = lock.tryAcquireNx(LOCK_KEY, token, lockTtlSec * 1000);
        final String value = "x".repeat(10 * 1024);
        final int keys = mb * 1024 / 10;

        int written = 0;
        int errors = 0;
        String firstError = null;
        for (int i = 0; i < keys && errors < 10; i++) {
            try {
                redis.opsForValue().set(FILL_PREFIX + i, value);
                written++;
            } catch (final DataAccessException e) {
                errors++;
                if (firstError == null) {
                    firstError = rootMessage(e);
                }
            }
        }

        // Dolu Redis'te yeni bir kilit alınabiliyor mu?
        String otherLockError = null;
        boolean otherLockAcquired = false;
        try {
            otherLockAcquired = lock.tryAcquireNx(OTHER_LOCK_KEY, "O-" + UUID.randomUUID(), 10_000);
        } catch (final DataAccessException e) {
            otherLockError = rootMessage(e);
        }

        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("lockAcquiredBeforeFill", acquired);
        result.put("fillKeysWritten", written);
        result.put("fillErrors", errors);
        result.put("firstFillError", firstError);
        result.put("lockSurvived", token.equals(lock.owner(LOCK_KEY)));
        result.put("otherLockAcquired", otherLockAcquired);
        result.put("otherLockError", otherLockError);
        result.put("usedMemory", memory().getProperty("used_memory_human"));
        result.put("evictedKeys", stats().getProperty("evicted_keys"));
        return result;
    }

    @DeleteMapping
    public Map<String, Object> reset() {
        final List<String> keys = new ArrayList<>();
        final ScanOptions options = ScanOptions.scanOptions()
                .match("exp:lock:*")
                .count(1000)
                .build();
        try (Cursor<String> cursor = redis.scan(options)) {
            cursor.forEachRemaining(keys::add);
        }
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
        store.clear();
        return Map.of("deletedKeys", keys.size());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(final IllegalArgumentException exception) {
        return Map.of("error", exception.getMessage());
    }

    private Properties memory() {
        return redis.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info("memory"));
    }

    private Properties stats() {
        return redis.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info("stats"));
    }

    private static void requireOneOf(final String value, final String... allowed) {
        for (final String candidate : allowed) {
            if (candidate.equals(value)) {
                return;
            }
        }
        throw new IllegalArgumentException("must be one of " + String.join(", ", allowed) + ": " + value);
    }

    private static void requirePauseLongerThanTtl(final long ttlMs, final long pauseMs) {
        if (pauseMs <= ttlMs + 100) {
            throw new IllegalArgumentException("pauseMs must be at least ttlMs + 100 so that the lock expires during the pause");
        }
    }

    // Token'ın sadece sahip harfi: A, B, C ya da yok.
    private static String label(final String owner) {
        if (owner == null) {
            return "none";
        }
        return owner.substring(0, 1);
    }

    private static String rootMessage(final Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage();
    }

    private static void sleep(final long ms) {
        try {
            Thread.sleep(ms);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
