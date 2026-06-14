package com.iyzipay.model.subscription;

import com.iyzipay.HttpClient;
import com.iyzipay.IyzipayResource;
import com.iyzipay.Options;
import com.iyzipay.exception.HttpClientException;
import com.iyzipay.model.Status;
import com.iyzipay.request.subscription.CancelSubscriptionRequest;

import java.util.concurrent.TimeUnit;

public class SafeSubscriptionCancelExecutor extends IyzipayResource {

    private static final SafeSubscriptionCancelExecutor INSTANCE = new SafeSubscriptionCancelExecutor();

    private final IdempotencyStore idempotencyStore;
    private final SubscriptionCancelLockManager lockManager;
    private final RetryWindowManager retryWindowManager;
    private final CancelReconciliationCompensator compensator;

    private SafeSubscriptionCancelExecutor() {
        this(IdempotencyStore.getInstance(),
                SubscriptionCancelLockManager.getInstance(),
                RetryWindowManager.getInstance(),
                CancelReconciliationCompensator.getInstance());
    }

    SafeSubscriptionCancelExecutor(IdempotencyStore idempotencyStore,
                                    SubscriptionCancelLockManager lockManager,
                                    RetryWindowManager retryWindowManager,
                                    CancelReconciliationCompensator compensator) {
        this.idempotencyStore = idempotencyStore;
        this.lockManager = lockManager;
        this.retryWindowManager = retryWindowManager;
        this.compensator = compensator;
    }

    public static SafeSubscriptionCancelExecutor getInstance() {
        return INSTANCE;
    }

    public SubscriptionOperation execute(CancelSubscriptionRequest request, Options options) {
        String subscriptionReferenceCode = request.getSubscriptionReferenceCode();
        if (subscriptionReferenceCode == null || subscriptionReferenceCode.isEmpty()) {
            throw new IllegalArgumentException("subscriptionReferenceCode is required");
        }

        String idempotencyKey = request.resolveIdempotencyKey();

        SubscriptionOperation cachedResult = idempotencyStore.get(idempotencyKey);
        if (cachedResult != null) {
            return cachedResult;
        }

        boolean canAttempt = retryWindowManager.canAttempt(
                subscriptionReferenceCode,
                request.getRetryWindowMillis(),
                request.getMaxRetryAttempts(),
                request.getMinRetryIntervalMillis());
        if (!canAttempt) {
            long nextAllowed = retryWindowManager.getNextAllowedTime(
                    subscriptionReferenceCode,
                    request.getRetryWindowMillis(),
                    request.getMaxRetryAttempts(),
                    request.getMinRetryIntervalMillis());
            SubscriptionOperation throttled = new SubscriptionOperation();
            throttled.setStatus(Status.FAILURE.getValue());
            throttled.setErrorCode("RETRY_WINDOW_EXCEEDED");
            throttled.setErrorMessage("Cancel attempts exceeded limit within retry window. Next allowed at: " + nextAllowed);
            throttled.setConversationId(request.getConversationId());
            throttled.setSystemTime(System.currentTimeMillis());
            return throttled;
        }

        boolean lockAcquired = lockManager.tryLock(subscriptionReferenceCode, request.getLockTimeoutMillis(), TimeUnit.MILLISECONDS);
        if (!lockAcquired) {
            SubscriptionOperation locked = new SubscriptionOperation();
            locked.setStatus(Status.FAILURE.getValue());
            locked.setErrorCode("CONCURRENT_LOCK_TIMEOUT");
            locked.setErrorMessage("Another cancel operation is in progress for subscription: " + subscriptionReferenceCode);
            locked.setConversationId(request.getConversationId());
            locked.setSystemTime(System.currentTimeMillis());
            return locked;
        }

        try {
            retryWindowManager.recordAttempt(subscriptionReferenceCode);

            cachedResult = idempotencyStore.get(idempotencyKey);
            if (cachedResult != null) {
                return cachedResult;
            }

            SubscriptionOperation result = doCancel(request, options);

            if (isSuccessResult(result)) {
                idempotencyStore.put(idempotencyKey, result);
                retryWindowManager.reset(subscriptionReferenceCode);
            }

            return result;

        } catch (HttpClientException e) {
            if (request.isEnableReconciliation()) {
                CancelReconciliationCompensator.ReconciliationResult reconciliation =
                        compensator.reconcile(subscriptionReferenceCode, options);
                if (reconciliation.isAlreadyCanceled()) {
                    SubscriptionOperation reconciledResult = reconciliation.getCanceledResult();
                    if (reconciledResult != null) {
                        idempotencyStore.put(idempotencyKey, reconciledResult);
                        retryWindowManager.reset(subscriptionReferenceCode);
                    }
                    return reconciledResult;
                }
            }
            throw e;

        } finally {
            lockManager.unlock(subscriptionReferenceCode);
        }
    }

    private SubscriptionOperation doCancel(CancelSubscriptionRequest request, Options options) {
        String subscriptionReferenceCode = request.getSubscriptionReferenceCode();
        String path = "/v2/subscription/subscriptions/" + subscriptionReferenceCode + "/cancel";
        String uri = options.getBaseUrl() + path;

        return HttpClient.create().post(uri,
                IyzipayResource.getHttpProxy(options),
                IyzipayResource.getHttpHeadersV2(path, request, options),
                request,
                SubscriptionOperation.class);
    }

    private boolean isSuccessResult(SubscriptionOperation result) {
        return result != null && Status.SUCCESS.getValue().equals(result.getStatus());
    }

    public void clearAllState() {
        idempotencyStore.clear();
        lockManager.clear();
        retryWindowManager.clear();
    }
}
