package com.deveyk.orderflow.orchestrator.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;

public class OrchestratorDatabaseCleaner {

    private final JdbcTemplate jdbcTemplate;

    public OrchestratorDatabaseCleaner(final JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void clean() {
        jdbcTemplate.execute("TRUNCATE TABLE checkout_saga_steps, checkout_sagas, outbox_event, inbox_event CASCADE");
    }
}
