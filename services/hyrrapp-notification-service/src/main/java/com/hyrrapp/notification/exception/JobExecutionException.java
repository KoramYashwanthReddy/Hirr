package com.hyrrapp.notification.exception;

import com.hyrrapp.notification.entity.FailureClassification;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Module 24: Exception hierarchy for scheduled job execution failure classification.
 */
public class JobExecutionException extends RuntimeException {

    @Getter
    private final FailureClassification classification;

    public JobExecutionException(String message, FailureClassification classification) {
        super(message);
        this.classification = classification;
    }

    public JobExecutionException(String message, Throwable cause, FailureClassification classification) {
        super(message, cause);
        this.classification = classification;
    }

    public static class TransientJobException extends JobExecutionException {
        public TransientJobException(String message, FailureClassification classification) {
            super(message, classification);
        }

        public TransientJobException(String message, Throwable cause, FailureClassification classification) {
            super(message, cause, classification);
        }
    }

    public static class TerminalJobException extends JobExecutionException {
        public TerminalJobException(String message, FailureClassification classification) {
            super(message, classification);
        }
    }

    public static class QuietHoursDeferralException extends JobExecutionException {
        @Getter
        private final LocalDateTime resumeAt;

        public QuietHoursDeferralException(String message, LocalDateTime resumeAt) {
            super(message, FailureClassification.POLICY_REJECTED);
            this.resumeAt = resumeAt;
        }
    }
}

