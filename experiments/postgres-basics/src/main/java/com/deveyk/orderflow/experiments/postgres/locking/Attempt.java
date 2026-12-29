package com.deveyk.orderflow.experiments.postgres.locking;

// Bir isteğin sonucu ve kaç kez baştan denendiği (sadece optimistic tekrar eder).
record Attempt(Outcome outcome, int retries) {

    static Attempt once(final Outcome outcome) {
        return new Attempt(outcome, 0);
    }
}
