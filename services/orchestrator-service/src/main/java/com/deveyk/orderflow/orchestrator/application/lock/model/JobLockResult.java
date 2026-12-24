package com.deveyk.orderflow.orchestrator.application.lock.model;

public record JobLockResult<T>(JobLockOutcome outcome, T value) {

    public static <T> JobLockResult<T> ran(final T value) {
        return new JobLockResult<>(JobLockOutcome.RAN, value);
    }

    public static <T> JobLockResult<T> skipped() {
        return new JobLockResult<>(JobLockOutcome.SKIPPED, null);
    }

    public static <T> JobLockResult<T> ranWithoutLock(final T value) {
        return new JobLockResult<>(JobLockOutcome.RAN_WITHOUT_LOCK, value);
    }
}
