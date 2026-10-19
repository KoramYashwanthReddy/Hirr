package com.hyrrapp.modules.billing.dunning;

/**
 * State machine statuses for durable payment recovery cases.
 */
public enum RecoveryStatus {
    OPEN,
    RETRY_SCHEDULED,
    PROCESSING,
    ACTION_REQUIRED,
    OUTCOME_PENDING,
    GRACE_PERIOD,
    RECOVERED,
    FINAL_FAILURE,
    CANCELLED,
    RESOLVED;

    public boolean isTerminal() {
        return this == RECOVERED || this == FINAL_FAILURE || this == CANCELLED || this == RESOLVED;
    }

    public boolean canTransitionTo(RecoveryStatus next) {
        if (this == next) return true;
        if (this.isTerminal()) {
            return false; // Terminal states cannot be changed
        }

        return switch (this) {
            case OPEN -> next == RETRY_SCHEDULED || next == PROCESSING || next == ACTION_REQUIRED ||
                         next == OUTCOME_PENDING || next == GRACE_PERIOD || next == CANCELLED;
            case RETRY_SCHEDULED -> next == PROCESSING || next == ACTION_REQUIRED || next == OUTCOME_PENDING ||
                                    next == GRACE_PERIOD || next == CANCELLED || next == FINAL_FAILURE;
            case PROCESSING -> next == RECOVERED || next == RETRY_SCHEDULED || next == ACTION_REQUIRED ||
                               next == OUTCOME_PENDING || next == GRACE_PERIOD || next == FINAL_FAILURE || next == CANCELLED;
            case ACTION_REQUIRED -> next == RETRY_SCHEDULED || next == PROCESSING || next == GRACE_PERIOD ||
                                    next == CANCELLED || next == FINAL_FAILURE;
            case OUTCOME_PENDING -> next == RECOVERED || next == RESOLVED || next == FINAL_FAILURE ||
                                    next == RETRY_SCHEDULED || next == CANCELLED;
            case GRACE_PERIOD -> next == PROCESSING || next == RETRY_SCHEDULED || next == ACTION_REQUIRED ||
                                 next == RECOVERED || next == FINAL_FAILURE || next == CANCELLED;
            default -> false;
        };
    }
}
