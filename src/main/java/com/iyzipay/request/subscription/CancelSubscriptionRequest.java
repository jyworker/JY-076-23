package com.iyzipay.request.subscription;

import com.iyzipay.Request;

import java.util.UUID;

public class CancelSubscriptionRequest extends Request {

    private String subscriptionReferenceCode;
    private String idempotencyKey;
    private boolean enableReconciliation = true;
    private long lockTimeoutMillis = 30000L;
    private long retryWindowMillis = 60000L;
    private int maxRetryAttempts = 3;
    private long minRetryIntervalMillis = 1000L;

    public CancelSubscriptionRequest() {
        this.idempotencyKey = UUID.randomUUID().toString();
    }

    public CancelSubscriptionRequest(String subscriptionReferenceCode) {
        this();
        this.subscriptionReferenceCode = subscriptionReferenceCode;
    }

    public String getSubscriptionReferenceCode() {
        return subscriptionReferenceCode;
    }

    public void setSubscriptionReferenceCode(String subscriptionReferenceCode) {
        this.subscriptionReferenceCode = subscriptionReferenceCode;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public boolean isEnableReconciliation() {
        return enableReconciliation;
    }

    public void setEnableReconciliation(boolean enableReconciliation) {
        this.enableReconciliation = enableReconciliation;
    }

    public long getLockTimeoutMillis() {
        return lockTimeoutMillis;
    }

    public void setLockTimeoutMillis(long lockTimeoutMillis) {
        this.lockTimeoutMillis = lockTimeoutMillis;
    }

    public long getRetryWindowMillis() {
        return retryWindowMillis;
    }

    public void setRetryWindowMillis(long retryWindowMillis) {
        this.retryWindowMillis = retryWindowMillis;
    }

    public int getMaxRetryAttempts() {
        return maxRetryAttempts;
    }

    public void setMaxRetryAttempts(int maxRetryAttempts) {
        this.maxRetryAttempts = maxRetryAttempts;
    }

    public long getMinRetryIntervalMillis() {
        return minRetryIntervalMillis;
    }

    public void setMinRetryIntervalMillis(long minRetryIntervalMillis) {
        this.minRetryIntervalMillis = minRetryIntervalMillis;
    }

    public String resolveIdempotencyKey() {
        if (idempotencyKey != null && !idempotencyKey.isEmpty()) {
            return idempotencyKey;
        }
        return "cancel:" + subscriptionReferenceCode + ":" + System.currentTimeMillis();
    }

    @Override
    public String toString() {
        return new StringBuilder(super.toString())
                .append(",subscriptionReferenceCode=").append(subscriptionReferenceCode)
                .append(",idempotencyKey=").append(idempotencyKey)
                .toString();
    }
}
