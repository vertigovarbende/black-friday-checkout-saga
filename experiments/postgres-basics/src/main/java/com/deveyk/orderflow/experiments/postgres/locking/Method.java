package com.deveyk.orderflow.experiments.postgres.locking;

public enum Method {
    NAIVE,
    OPTIMISTIC,
    PESSIMISTIC,
    CONDITIONAL
}
