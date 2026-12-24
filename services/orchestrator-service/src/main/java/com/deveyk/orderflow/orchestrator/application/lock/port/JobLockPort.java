package com.deveyk.orderflow.orchestrator.application.lock.port;

import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;

import java.time.Duration;
import java.util.function.Supplier;

public interface JobLockPort {

    <T> JobLockResult<T> runExclusively(String job, Duration ttl, Supplier<T> work);
}
