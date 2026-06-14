package com.iyzipay.model.subscription;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class IdempotencyStore {

    private static final IdempotencyStore INSTANCE = new IdempotencyStore();

    private final Map<String, IdempotencyEntry> store = new ConcurrentHashMap<String, IdempotencyEntry>();

    private IdempotencyStore() {
    }

    public static IdempotencyStore getInstance() {
        return INSTANCE;
    }

    public boolean contains(String idempotencyKey) {
        IdempotencyEntry entry = store.get(idempotencyKey);
        if (entry == null) {
            return false;
        }
        if (entry.isExpired()) {
            store.remove(idempotencyKey);
            return false;
        }
        return true;
    }

    public SubscriptionOperation get(String idempotencyKey) {
        IdempotencyEntry entry = store.get(idempotencyKey);
        if (entry == null || entry.isExpired()) {
            return null;
        }
        return entry.getResult();
    }

    public void put(String idempotencyKey, SubscriptionOperation result) {
        store.put(idempotencyKey, new IdempotencyEntry(result));
    }

    public void remove(String idempotencyKey) {
        store.remove(idempotencyKey);
    }

    public void clear() {
        store.clear();
    }

    private static class IdempotencyEntry {
        private static final long DEFAULT_TTL_MILLIS = 24L * 60L * 60L * 1000L;

        private final SubscriptionOperation result;
        private final long createdAt;
        private final long ttlMillis;

        IdempotencyEntry(SubscriptionOperation result) {
            this(result, DEFAULT_TTL_MILLIS);
        }

        IdempotencyEntry(SubscriptionOperation result, long ttlMillis) {
            this.result = result;
            this.createdAt = System.currentTimeMillis();
            this.ttlMillis = ttlMillis;
        }

        SubscriptionOperation getResult() {
            return result;
        }

        boolean isExpired() {
            return System.currentTimeMillis() - createdAt > ttlMillis;
        }
    }
}
