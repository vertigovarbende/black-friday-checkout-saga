package com.deveyk.orderflow.experiments.redis.rate;

interface RateLimiter {

    RateDecision tryAcquire(String client, RateSettings settings);
}
