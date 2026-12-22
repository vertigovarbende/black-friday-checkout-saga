package com.deveyk.orderflow.shared.redis;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// Uygulamanın Redis'i için tek devre: Redis yoksa bütün kullanımlar için yok (09 §2). Durum adları Resilience4j'deki gibi.
// CLOSED: çağrılar Redis'e gider; failureThreshold art arda hata → OPEN.
// OPEN: openDuration boyunca hiçbir çağrı Redis'e gitmez, yedek hemen çalışır (deney 8.6, Little yasası).
// HALF_OPEN: tek bir deneme çağrısı gider; başarırsa CLOSED, başaramazsa yeniden OPEN. Diğerleri yedeğe.
// Durum değişince bir kez log (ADR-0012): açılınca WARN, kapanınca INFO.
@Slf4j
public class RedisCircuitBreaker {

    public enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    private final int failureThreshold;
    private final Duration openDuration;
    private final Clock clock;

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private Instant openedAt;
    private boolean trialInFlight;

    public RedisCircuitBreaker(final int failureThreshold, final Duration openDuration, final Clock clock) {
        this.failureThreshold = failureThreshold;
        this.openDuration = openDuration;
        this.clock = clock;
    }

    // Çağrı Redis'e gidebilir mi? false ise çağıran yedeği çalıştırır.
    public synchronized boolean tryAcquire() {
        if (state == State.CLOSED) {
            return true;
        }

        if (state == State.OPEN) {
            if (clock.instant().isBefore(openedAt.plus(openDuration))) {
                return false;
            }
            state = State.HALF_OPEN;
            trialInFlight = false;
        }

        if (trialInFlight) {
            return false;
        }
        trialInFlight = true;
        return true;
    }

    public synchronized void onSuccess() {
        consecutiveFailures = 0;
        if (state == State.CLOSED) {
            return;
        }

        state = State.CLOSED;
        trialInFlight = false;
        log.info("Redis reachable again, circuit closed");
    }

    public synchronized void onFailure() {
        if (state == State.HALF_OPEN) {
            open();
            return;
        }

        // Devre açılırken yolda olan çağrıların hataları: devre zaten açık.
        if (state == State.OPEN) {
            return;
        }

        consecutiveFailures++;
        if (consecutiveFailures >= failureThreshold) {
            open();
        }
    }

    public synchronized State state() {
        return state;
    }

    private void open() {
        state = State.OPEN;
        openedAt = clock.instant();
        trialInFlight = false;
        consecutiveFailures = 0;
        log.warn("Redis unavailable, circuit opened for {}; Redis calls fall back until then", openDuration);
    }
}
