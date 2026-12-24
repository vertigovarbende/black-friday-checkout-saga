package com.deveyk.orderflow.orchestrator.adapter.out.redis;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;
import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.contract.JobLockPortContract;
import com.deveyk.orderflow.shared.testsupport.container.OrderflowContainers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class RedisJobLockAdapterContractIT extends OrchestratorTestContainerConfiguration implements JobLockPortContract {

    @Autowired
    private RedisJobLockAdapter adapter;

    @Autowired
    private StringRedisTemplate redis;

    @Override
    public JobLockPort jobLockPort() {
        return adapter;
    }

    // Sözleşmenin dışında, sadece Redis adapter'ına özgü.
    @Test
    @DisplayName("İş sürerken kilit Redis'te TTL'li durur; iş bitince silinir")
    void givenRunningWork_whenReadKey_thenLockHasTtlAndIsDeletedAfter() {
        // Given
        final String job = "job-" + UUID.randomUUID();
        final String key = RedisJobLockAdapter.key(job);

        // When
        final JobLockResult<Long> result = adapter.runExclusively(job, TTL, () -> redis.getExpire(key, TimeUnit.MILLISECONDS));

        // Then
        assertThat(result.value()).isPositive().isLessThanOrEqualTo(TTL.toMillis());
        assertThat(redis.hasKey(key)).isFalse();
    }

    @Test
    @DisplayName("İş kilidin süresinden uzun sürer ve kilidi başkası alırsa bırakma onun kilidini silmez, WARN yazar (deney 10.2)")
    void givenLockTakenOverDuringWork_whenWorkEnds_thenOtherOwnersLockKeptAndWarned() {
        // Given
        final String job = "job-" + UUID.randomUUID();
        final String key = RedisJobLockAdapter.key(job);

        // When: iş sürerken kilit doldu ve başka bir replika aldı
        adapter.runExclusively(job, TTL, () -> {
            redis.opsForValue().set(key, "other-replica-token");
            return null;
        });

        // Then
        assertThat(redis.opsForValue().get(key)).isEqualTo("other-replica-token");
        assertThat(logTracker.findMessage(Level.WARN, "Job lock was no longer ours")).isPresent();
    }

    // Devre kesicinin açık durumu context'te kalır: sonraki testler açık devreyle başlamasın diye context yeniden kurulur.
    @Test
    @DirtiesContext
    @DisplayName("Redis donunca iş kilitsiz çalışır (fail-open, RAN_WITHOUT_LOCK)")
    void givenRedisPaused_whenRun_thenRanWithoutLock() {
        // Given
        final AtomicBoolean ran = new AtomicBoolean();
        OrderflowContainers.pause(REDIS);

        try {
            // When
            final JobLockResult<Boolean> result = adapter.runExclusively("job-" + UUID.randomUUID(), TTL, () -> {
                ran.set(true);
                return true;
            });

            // Then
            assertThat(result).isEqualTo(JobLockResult.ranWithoutLock(true));
            assertThat(ran).isTrue();
        } finally {
            OrderflowContainers.unpause(REDIS);
        }
    }
}
