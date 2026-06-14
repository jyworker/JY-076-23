package com.iyzipay.model.subscription;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class RetryWindowManager {

    private static final RetryWindowManager INSTANCE = new RetryWindowManager();

    private static final long DEFAULT_WINDOW_MILLIS = 60L * 1000L;
    private static final int DEFAULT_MAX_ATTEMPTS = 3;
    private static final long DEFAULT_MIN_INTERVAL_MILLIS = 1000L;

    private final ConcurrentHashMap<String, AttemptList> attemptMap = new ConcurrentHashMap<String, AttemptList>();

    private RetryWindowManager() {
    }

    public static RetryWindowManager getInstance() {
        return INSTANCE;
    }

    public boolean canAttempt(String subscriptionReferenceCode) {
        return canAttempt(subscriptionReferenceCode, DEFAULT_WINDOW_MILLIS, DEFAULT_MAX_ATTEMPTS, DEFAULT_MIN_INTERVAL_MILLIS);
    }

    public boolean canAttempt(String subscriptionReferenceCode, long windowMillis, int maxAttempts, long minIntervalMillis) {
        AttemptList list = attemptMap.computeIfAbsent(subscriptionReferenceCode, k -> new AttemptList());
        synchronized (list) {
            list.purgeExpired(windowMillis);
            if (list.size() >= maxAttempts) {
                return false;
            }
            long lastAttemptTime = list.getLastAttemptTime();
            if (lastAttemptTime > 0 && (System.currentTimeMillis() - lastAttemptTime) < minIntervalMillis) {
                return false;
            }
            return true;
        }
    }

    public void recordAttempt(String subscriptionReferenceCode) {
        AttemptList list = attemptMap.computeIfAbsent(subscriptionReferenceCode, k -> new AttemptList());
        synchronized (list) {
            list.add(System.currentTimeMillis());
        }
    }

    public int getAttemptCount(String subscriptionReferenceCode) {
        return getAttemptCount(subscriptionReferenceCode, DEFAULT_WINDOW_MILLIS);
    }

    public int getAttemptCount(String subscriptionReferenceCode, long windowMillis) {
        AttemptList list = attemptMap.get(subscriptionReferenceCode);
        if (list == null) {
            return 0;
        }
        synchronized (list) {
            list.purgeExpired(windowMillis);
            return list.size();
        }
    }

    public long getNextAllowedTime(String subscriptionReferenceCode) {
        return getNextAllowedTime(subscriptionReferenceCode, DEFAULT_WINDOW_MILLIS, DEFAULT_MAX_ATTEMPTS, DEFAULT_MIN_INTERVAL_MILLIS);
    }

    public long getNextAllowedTime(String subscriptionReferenceCode, long windowMillis, int maxAttempts, long minIntervalMillis) {
        AttemptList list = attemptMap.get(subscriptionReferenceCode);
        if (list == null) {
            return 0L;
        }
        synchronized (list) {
            list.purgeExpired(windowMillis);
            if (list.size() >= maxAttempts) {
                return list.getOldestAttemptTime() + windowMillis;
            }
            long lastAttemptTime = list.getLastAttemptTime();
            if (lastAttemptTime > 0) {
                return lastAttemptTime + minIntervalMillis;
            }
            return 0L;
        }
    }

    public void reset(String subscriptionReferenceCode) {
        attemptMap.remove(subscriptionReferenceCode);
    }

    public void clear() {
        attemptMap.clear();
    }

    private static class AttemptList {
        private final List<Long> timestamps = new ArrayList<Long>();

        void add(long timestamp) {
            timestamps.add(timestamp);
        }

        int size() {
            return timestamps.size();
        }

        long getLastAttemptTime() {
            if (timestamps.isEmpty()) {
                return 0L;
            }
            return timestamps.get(timestamps.size() - 1);
        }

        long getOldestAttemptTime() {
            if (timestamps.isEmpty()) {
                return 0L;
            }
            return timestamps.get(0);
        }

        void purgeExpired(long windowMillis) {
            long cutoff = System.currentTimeMillis() - windowMillis;
            Iterator<Long> it = timestamps.iterator();
            while (it.hasNext()) {
                if (it.next() < cutoff) {
                    it.remove();
                } else {
                    break;
                }
            }
        }
    }
}
