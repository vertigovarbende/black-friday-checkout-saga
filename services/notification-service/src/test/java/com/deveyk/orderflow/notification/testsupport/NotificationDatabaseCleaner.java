package com.deveyk.orderflow.notification.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;

public class NotificationDatabaseCleaner {

    private final JdbcTemplate jdbcTemplate;

    public NotificationDatabaseCleaner(final JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void clean() {
        jdbcTemplate.execute("TRUNCATE TABLE notifications, inbox_event");
    }
}
