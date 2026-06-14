package com.iyzipay.model.subscription;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class SubscriptionCancelLockManager {

    private static final SubscriptionCancelLockManager INSTANCE = new SubscriptionCancelLockManager();

    private static final long DEFAULT_LOCK_TIMEOUT_MILLIS = 30000L;

    private final ConcurrentHashMap<String, LockHolder> lockMap = new ConcurrentHashMap<String, LockHolder>();

    private SubscriptionCancelLockManager() {
    }

    public static SubscriptionCancelLockManager getInstance() {
        return INSTANCE;
    }

    public boolean tryLock(String subscriptionReferenceCode) {
        return tryLock(subscriptionReferenceCode, DEFAULT_LOCK_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
    }

    public boolean tryLock(String subscriptionReferenceCode, long timeout, TimeUnit unit) {
        LockHolder holder = lockMap.computeIfAbsent(subscriptionReferenceCode, k -> new LockHolder());
        holder.incrementRefCount();
        try {
            boolean acquired = holder.getLock().tryLock(timeout, unit);
            if (!acquired) {
                holder.decrementRefCount();
                cleanupIfNeeded(subscriptionReferenceCode, holder);
            }
            return acquired;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            holder.decrementRefCount();
            cleanupIfNeeded(subscriptionReferenceCode, holder);
            return false;
        }
    }

    public void unlock(String subscriptionReferenceCode) {
        LockHolder holder = lockMap.get(subscriptionReferenceCode);
        if (holder == null) {
            return;
        }
        try {
            if (holder.getLock().isHeldByCurrentThread()) {
                holder.getLock().unlock();
            }
        } finally {
            holder.decrementRefCount();
            cleanupIfNeeded(subscriptionReferenceCode, holder);
        }
    }

    public boolean isLocked(String subscriptionReferenceCode) {
        LockHolder holder = lockMap.get(subscriptionReferenceCode);
        return holder != null && holder.getLock().isLocked();
    }

    public void forceRelease(String subscriptionReferenceCode) {
        LockHolder holder = lockMap.remove(subscriptionReferenceCode);
        if (holder != null && holder.getLock().isHeldByCurrentThread()) {
            holder.getLock().unlock();
        }
    }

    public void clear() {
        lockMap.clear();
    }

    private void cleanupIfNeeded(String subscriptionReferenceCode, LockHolder holder) {
        if (holder.getRefCount() <= 0 && !holder.getLock().isLocked()) {
            lockMap.remove(subscriptionReferenceCode, holder);
        }
    }

    private static class LockHolder {
        private final ReentrantLock lock = new ReentrantLock();
        private volatile int refCount = 0;

        ReentrantLock getLock() {
            return lock;
        }

        int getRefCount() {
            return refCount;
        }

        void incrementRefCount() {
            refCount++;
        }

        void decrementRefCount() {
            refCount--;
        }
    }
}
