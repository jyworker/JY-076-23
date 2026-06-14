package com.iyzipay.model.subscription;

import com.iyzipay.Options;
import com.iyzipay.model.Status;
import com.iyzipay.model.subscription.enumtype.SubscriptionStatus;
import com.iyzipay.model.subscription.resource.SubscriptionData;
import com.iyzipay.model.subscription.resource.SubscriptionUpgradeData;

public class CancelReconciliationCompensator {

    private static final CancelReconciliationCompensator INSTANCE = new CancelReconciliationCompensator();

    private static final long DEFAULT_RECONCILIATION_DELAY_MILLIS = 2000L;
    private static final int DEFAULT_MAX_RECONCILIATION_ATTEMPTS = 3;

    private CancelReconciliationCompensator() {
    }

    public static CancelReconciliationCompensator getInstance() {
        return INSTANCE;
    }

    public ReconciliationResult reconcile(String subscriptionReferenceCode, Options options) {
        return reconcile(subscriptionReferenceCode, options, DEFAULT_MAX_RECONCILIATION_ATTEMPTS, DEFAULT_RECONCILIATION_DELAY_MILLIS);
    }

    public ReconciliationResult reconcile(String subscriptionReferenceCode, Options options, int maxAttempts, long delayMillis) {
        Exception lastException = null;
        for (int i = 0; i < maxAttempts; i++) {
            try {
                if (i > 0) {
                    Thread.sleep(delayMillis);
                }
                Subscription subscription = Subscription.retrieve(subscriptionReferenceCode, options);
                if (subscription == null) {
                    continue;
                }
                if (!Status.SUCCESS.getValue().equals(subscription.getStatus())) {
                    lastException = new RuntimeException("Retrieve subscription failed: " + subscription.getErrorMessage());
                    continue;
                }
                SubscriptionData data = subscription.getSubscriptionData();
                if (data == null) {
                    continue;
                }
                String status = data.getSubscriptionStatus();
                if (isCanceledStatus(status)) {
                    return ReconciliationResult.alreadyCanceled(buildCanceledResult(subscriptionReferenceCode, data));
                }
                if (isActiveStatus(status)) {
                    return ReconciliationResult.stillActive();
                }
                return ReconciliationResult.unknownStatus(status);
            } catch (Exception e) {
                lastException = e;
            }
        }
        return ReconciliationResult.failed(lastException);
    }

    private boolean isCanceledStatus(String status) {
        if (status == null) {
            return false;
        }
        try {
            SubscriptionStatus subscriptionStatus = SubscriptionStatus.valueOf(status);
            return subscriptionStatus == SubscriptionStatus.CANCELED
                    || subscriptionStatus == SubscriptionStatus.UNPAID
                    || subscriptionStatus == SubscriptionStatus.EXPIRED
                    || subscriptionStatus == SubscriptionStatus.MERCHANT_SUSPENDED;
        } catch (IllegalArgumentException e) {
            return SubscriptionStatus.CANCELED.name().equals(status)
                    || String.valueOf(SubscriptionStatus.CANCELED.getValue()).equals(status);
        }
    }

    private boolean isActiveStatus(String status) {
        if (status == null) {
            return false;
        }
        try {
            SubscriptionStatus subscriptionStatus = SubscriptionStatus.valueOf(status);
            return subscriptionStatus == SubscriptionStatus.ACTIVE
                    || subscriptionStatus == SubscriptionStatus.PENDING
                    || subscriptionStatus == SubscriptionStatus.UPGRADED;
        } catch (IllegalArgumentException e) {
            return SubscriptionStatus.ACTIVE.name().equals(status)
                    || String.valueOf(SubscriptionStatus.ACTIVE.getValue()).equals(status);
        }
    }

    private SubscriptionOperation buildCanceledResult(String subscriptionReferenceCode, SubscriptionData data) {
        SubscriptionOperation result = new SubscriptionOperation();
        result.setStatus(Status.SUCCESS.getValue());
        result.setConversationId(subscriptionReferenceCode);
        result.setSystemTime(System.currentTimeMillis());

        SubscriptionUpgradeData upgradeData = new SubscriptionUpgradeData();
        upgradeData.setReferenceCode(data.getReferenceCode());
        upgradeData.setParentReferenceCode(data.getParentReferenceCode());
        upgradeData.setPricingPlanReferenceCode(data.getPricingPlanReferenceCode());
        upgradeData.setCustomerReferenceCode(data.getCustomerReferenceCode());
        upgradeData.setSubscriptionStatus(data.getSubscriptionStatus());
        upgradeData.setTrialDays(data.getTrialDays());
        upgradeData.setTrialStartDate(data.getTrialStartDate());
        upgradeData.setTrialEndDate(data.getTrialEndDate());
        upgradeData.setCanceledAt(data.getCanceledAt());
        upgradeData.setCreatedDate(data.getCreatedDate());
        upgradeData.setStartDate(data.getStartDate());
        upgradeData.setEndDate(data.getEndDate());

        result.setSubscriptionUpgradeData(upgradeData);

        return result;
    }

    public static class ReconciliationResult {
        public enum Outcome {
            ALREADY_CANCELED,
            STILL_ACTIVE,
            UNKNOWN_STATUS,
            FAILED
        }

        private final Outcome outcome;
        private final SubscriptionOperation canceledResult;
        private final String unknownStatus;
        private final Exception failureCause;

        private ReconciliationResult(Outcome outcome, SubscriptionOperation canceledResult, String unknownStatus, Exception failureCause) {
            this.outcome = outcome;
            this.canceledResult = canceledResult;
            this.unknownStatus = unknownStatus;
            this.failureCause = failureCause;
        }

        static ReconciliationResult alreadyCanceled(SubscriptionOperation result) {
            return new ReconciliationResult(Outcome.ALREADY_CANCELED, result, null, null);
        }

        static ReconciliationResult stillActive() {
            return new ReconciliationResult(Outcome.STILL_ACTIVE, null, null, null);
        }

        static ReconciliationResult unknownStatus(String status) {
            return new ReconciliationResult(Outcome.UNKNOWN_STATUS, null, status, null);
        }

        static ReconciliationResult failed(Exception cause) {
            return new ReconciliationResult(Outcome.FAILED, null, null, cause);
        }

        public Outcome getOutcome() {
            return outcome;
        }

        public SubscriptionOperation getCanceledResult() {
            return canceledResult;
        }

        public String getUnknownStatus() {
            return unknownStatus;
        }

        public Exception getFailureCause() {
            return failureCause;
        }

        public boolean isAlreadyCanceled() {
            return outcome == Outcome.ALREADY_CANCELED;
        }

        public boolean isStillActive() {
            return outcome == Outcome.STILL_ACTIVE;
        }
    }
}
