package com.deveyk.orderflow.experiments.redis.lock;

import java.util.ArrayList;
import java.util.List;

// Kilidin koruduğu kaynak (deney 10.3); projede bunun karşılığı veritabanı. fencing açıksa son gördüğü token'dan
// küçük token'la gelen yazmayı reddeder: kilidi kaybettiğini bilmeyen eski sahip yazamaz.
class FencedStore {

    private long highestToken;
    private String value;
    private final List<String> writes = new ArrayList<>();

    synchronized boolean write(final String writer, final long token, final boolean fencing) {
        if (fencing && token < highestToken) {
            writes.add(writer + "#" + token + " rejected");
            return false;
        }
        highestToken = Math.max(highestToken, token);
        value = writer;
        writes.add(writer + "#" + token + " accepted");
        return true;
    }

    synchronized String value() {
        return value;
    }

    synchronized List<String> writes() {
        return List.copyOf(writes);
    }

    synchronized void clear() {
        highestToken = 0;
        value = null;
        writes.clear();
    }
}
