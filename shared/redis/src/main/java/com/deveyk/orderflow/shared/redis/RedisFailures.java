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
        // Spring'in çevirdiği haller: komut timeout'u (deney 8.2, 8.4), bağlantı kurulamadı.
        if (failure instanceof QueryTimeoutException || failure instanceof RedisConnectionFailureException) {
            return true;
        }

        final RedisException lettuceFailure = lettuceCause(failure);
        if (lettuceFailure == null) {
            return false;
        }

        // Uzun script Redis'i herkes için durdurur (deney 7.5): Redis o an yok sayılır.
        if (lettuceFailure instanceof RedisBusyException) {
            return true;
        }

        // Redis cevap verdi, ama hatayla.
        if (lettuceFailure instanceof RedisCommandExecutionException) {
            return false;
        }

        // "Currently not connected. Commands are rejected." (deney 8.5) ve diğer bağlantı hataları.
        return true;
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
