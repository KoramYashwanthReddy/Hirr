package com.hyrrapp.notification.delivery;

/**
 * Module 21 & 22: Truthful Email Delivery, Provider Submission & Downstream Event Lifecycle States.
 *
 * Explicitly separates provider submission acceptance (ACCEPTED) from
 * downstream inbox delivery confirmation (CONFIRMED_DELIVERED), and separates
 * local sandbox simulation (SIMULATED_SANDBOX), ambiguous network timeouts
 * (UNKNOWN_OUTCOME), recipient suppression (SUPPRESSED), and downstream bounce/complaint
 * events (DEFERRED, SOFT_BOUNCED, HARD_BOUNCED, COMPLAINED).
 */
public enum EmailSubmissionState {

    /**
     * Delivery request received and awaiting validation.
     */
    REQUEST_RECEIVED(10),

    /**
     * Request passed recipient, sender, header-injection, size, and tenant validation.
     */
    VALIDATED(20),

    /**
     * Blocked before provider contact (or before retry) by active recipient suppression list or consent withdrawal.
     */
    SUPPRESSED(25),

    /**
     * Delivery record reserved in persistence; provider call is in progress outside DB transaction.
     */
    SUBMISSION_IN_PROGRESS(30),

    /**
     * Request was rejected prior to contacting the provider (validation, sender auth, or sandbox allowlist).
     */
    REJECTED(35),

    /**
     * Provider returned a transient error (e.g. 421/450/451, rate limit, or pre-send connection timeout)
     * that is safe to retry or fail over with bounded backoff.
     */
    RETRYABLE_FAILURE(40),

    /**
     * Provider or adapter encountered a non-retryable failure (e.g. 550/553/554 permanent rejection,
     * invalid provider credentials, or TLS certificate verification failure).
     */
    PERMANENT_FAILURE(45),

    /**
     * A network/read timeout occurred AFTER the message submission was sent to the provider,
     * leaving provider acceptance uncertain. Blind automatic retries and failover are blocked.
     */
    UNKNOWN_OUTCOME(50),

    /**
     * Message was processed in local/sandbox capture mode because live SMTP dispatch is disabled.
     * Never misrepresented as real external provider acceptance or inbox delivery.
     */
    SIMULATED_SANDBOX(55),

    /**
     * Provider accepted the message submission according to its protocol response (e.g. SMTP 250 OK).
     * Does NOT guarantee the message reached the recipient's inbox.
     */
    ACCEPTED(60),

    /**
     * Downstream MTA temporarily deferred the message after provider acceptance.
     */
    DEFERRED(65),

    /**
     * Downstream MTA reported a soft bounce (e.g. mailbox full, temporary quota).
     */
    SOFT_BOUNCED(70),

    /**
     * Downstream delivery was confirmed by verified provider delivery receipt / webhook evidence.
     */
    CONFIRMED_DELIVERED(80),

    /**
     * Downstream MTA reported a permanent hard bounce (e.g. nonexistent mailbox / invalid domain).
     */
    HARD_BOUNCED(90),

    /**
     * Recipient or ISP feedback loop reported a spam/abuse complaint.
     */
    COMPLAINED(100);

    private final int lifecycleRank;

    EmailSubmissionState(int lifecycleRank) {
        this.lifecycleRank = lifecycleRank;
    }

    public int getLifecycleRank() {
        return lifecycleRank;
    }

    public boolean isTerminalWithoutReconciliation() {
        return this == REJECTED
                || this == SUPPRESSED
                || this == PERMANENT_FAILURE
                || this == CONFIRMED_DELIVERED
                || this == HARD_BOUNCED
                || this == COMPLAINED;
    }

    /**
     * Enforces monotonic state transitions for asynchronous provider webhooks:
     * a late ACCEPTED or DEFERRED callback must never overwrite CONFIRMED_DELIVERED,
     * HARD_BOUNCED, or COMPLAINED. However, a COMPLAINED event can supersede CONFIRMED_DELIVERED
     * because a recipient complains after receiving the email.
     */
    public boolean canTransitionViaWebhookTo(EmailSubmissionState targetState) {
        if (targetState == null) {
            return false;
        }
        if (this == HARD_BOUNCED || this == COMPLAINED) {
            return false;
        }
        if (this == CONFIRMED_DELIVERED) {
            // Only a subsequent spam complaint can transition a delivered message
            return targetState == COMPLAINED;
        }
        return targetState.lifecycleRank >= this.lifecycleRank;
    }
}
