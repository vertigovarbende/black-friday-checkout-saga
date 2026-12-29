package com.deveyk.orderflow.experiments.postgres.locking;

public enum Outcome {
    SOLD,
    SOLD_OUT,
    GAVE_UP,
    GATED,
    ERROR
}
