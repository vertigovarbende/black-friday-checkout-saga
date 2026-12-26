package com.deveyk.orderflow.feed.adapter.out.redis.support;

import io.lettuce.core.RedisCommandExecutionException;

public final class RedisErrorReply {

    public static final String BUSYGROUP = "BUSYGROUP";
    public static final String NOGROUP = "NOGROUP";

    private RedisErrorReply() {
    }

    public static boolean hasCode(final RedisCommandExecutionException exception, final String code) {
        return exception.getMessage() != null && exception.getMessage().startsWith(code);
    }
}
