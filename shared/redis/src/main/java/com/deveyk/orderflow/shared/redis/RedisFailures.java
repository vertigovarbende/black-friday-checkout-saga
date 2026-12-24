package com.deveyk.orderflow.shared.redis;

import io.lettuce.core.RedisBusyException;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.RedisException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;

// Hangi hata "Redis yok" demek? Sadece bunlar devreyi sayar ve yedeği çalıştırır. Redis'in cevap verdiği hatalar
// (script'teki ERR, yanlış tipte key) Redis'in yokluğu değil, bir hata: yukarı fırlar, devreyi açmaz.
final class RedisFailures {

    private RedisFailures() {
    }

    static boolean isUnavailable(final Throwable failure) {

        if (failure instanceof QueryTimeoutException || failure instanceof RedisConnectionFailureException) {
            return true;
        }

        final RedisException lettuceFailure = lettuceCause(failure);
        if (lettuceFailure == null) {
            return false;
        }

        if (lettuceFailure instanceof RedisBusyException) {
            return true;
        }

        if (lettuceFailure instanceof RedisCommandExecutionException) {
            return isOutOfMemory(lettuceFailure);
        }

        return true;
    }

    private static boolean isOutOfMemory(final RedisException failure) {
        final String message = failure.getMessage();
        return message != null && message.startsWith("OOM");
    }

    private static RedisException lettuceCause(final Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof RedisException redisException) {
                return redisException;
            }
            current = current.getCause();
        }
        return null;
    }
}
