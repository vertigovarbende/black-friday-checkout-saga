package com.deveyk.orderflow.orchestrator.testsupport.fake;

import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;
import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

// RedisJobLockAdapter'ın bellekteki karşılığı; JobLockPortContract'tan geçer (07 §7). Kilidin süresini tutmaz.
public class InMemoryJobLockAdapter implements JobLockPort {

    private final Set<String> held = new HashSet<>();

    @Override
    public <T> JobLockResult<T> runExclusively(final String job, final Duration ttl, final Supplier<T> work) {
        if (!held.add(job)) {
            return JobLockResult.skipped();
        }
        try {
            return JobLockResult.ran(work.get());
        } finally {
            held.remove(job);
        }
    }

    // Kilidi başka bir replika tutuyor.
    public void holdByAnotherReplica(final String job) {
        held.add(job);
    }
}
