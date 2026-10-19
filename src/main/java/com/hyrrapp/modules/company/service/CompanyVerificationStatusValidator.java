package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative state machine validator for Company Verification Status transitions.
 * Enforces valid enterprise verification lifecycles and rejects invalid state mutations.
 */
public final class CompanyVerificationStatusValidator {

    private static final Map<VerificationCaseStatus, Set<VerificationCaseStatus>> VALID_TRANSITIONS = new EnumMap<>(VerificationCaseStatus.class);

    static {
        // NOT_STARTED
        VALID_TRANSITIONS.put(VerificationCaseStatus.NOT_STARTED, Set.of(
                VerificationCaseStatus.DRAFT,
                VerificationCaseStatus.SUBMITTED,
                VerificationCaseStatus.UNDER_REVIEW
        ));

        // DRAFT
        VALID_TRANSITIONS.put(VerificationCaseStatus.DRAFT, Set.of(
                VerificationCaseStatus.SUBMITTED,
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.CANCELLED
        ));

        // SUBMITTED
        VALID_TRANSITIONS.put(VerificationCaseStatus.SUBMITTED, Set.of(
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.ACTION_REQUIRED,
                VerificationCaseStatus.DOCUMENTS_REQUIRED,
                VerificationCaseStatus.CHANGES_REQUESTED,
                VerificationCaseStatus.FINAL_REVIEW,
                VerificationCaseStatus.CANCELLED
        ));

        // UNDER_REVIEW
        VALID_TRANSITIONS.put(VerificationCaseStatus.UNDER_REVIEW, Set.of(
                VerificationCaseStatus.CHANGES_REQUESTED,
                VerificationCaseStatus.ACTION_REQUIRED,
                VerificationCaseStatus.DOCUMENTS_REQUIRED,
                VerificationCaseStatus.FINAL_REVIEW,
                VerificationCaseStatus.APPROVED,
                VerificationCaseStatus.REJECTED,
                VerificationCaseStatus.SUSPENDED
        ));

        // CHANGES_REQUESTED
        VALID_TRANSITIONS.put(VerificationCaseStatus.CHANGES_REQUESTED, Set.of(
                VerificationCaseStatus.SUBMITTED,
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.REJECTED,
                VerificationCaseStatus.CANCELLED
        ));

        // ACTION_REQUIRED
        VALID_TRANSITIONS.put(VerificationCaseStatus.ACTION_REQUIRED, Set.of(
                VerificationCaseStatus.SUBMITTED,
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.REJECTED,
                VerificationCaseStatus.CANCELLED
        ));

        // DOCUMENTS_REQUIRED
        VALID_TRANSITIONS.put(VerificationCaseStatus.DOCUMENTS_REQUIRED, Set.of(
                VerificationCaseStatus.SUBMITTED,
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.REJECTED,
                VerificationCaseStatus.CANCELLED
        ));

        // FINAL_REVIEW
        VALID_TRANSITIONS.put(VerificationCaseStatus.FINAL_REVIEW, Set.of(
                VerificationCaseStatus.APPROVED,
                VerificationCaseStatus.REJECTED,
                VerificationCaseStatus.CHANGES_REQUESTED,
                VerificationCaseStatus.UNDER_REVIEW
        ));

        // APPROVED: only re-review / re-verification or suspension allowed
        VALID_TRANSITIONS.put(VerificationCaseStatus.APPROVED, Set.of(
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.SUSPENDED
        ));

        // REJECTED: only reopening workflow allowed
        VALID_TRANSITIONS.put(VerificationCaseStatus.REJECTED, Set.of(
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.SUSPENDED
        ));

        // SUSPENDED: can be reinstated or rejected
        VALID_TRANSITIONS.put(VerificationCaseStatus.SUSPENDED, Set.of(
                VerificationCaseStatus.UNDER_REVIEW,
                VerificationCaseStatus.APPROVED,
                VerificationCaseStatus.REJECTED
        ));

        // CANCELLED
        VALID_TRANSITIONS.put(VerificationCaseStatus.CANCELLED, Set.of(
                VerificationCaseStatus.DRAFT,
                VerificationCaseStatus.SUBMITTED
        ));
    }

    private CompanyVerificationStatusValidator() {
    }

    public static boolean isValidTransition(VerificationCaseStatus from, VerificationCaseStatus to) {
        if (from == to) {
            return true;
        }
        if (to == null) {
            return false;
        }
        if (from == null) {
            return to == VerificationCaseStatus.NOT_STARTED
                    || to == VerificationCaseStatus.DRAFT
                    || to == VerificationCaseStatus.SUBMITTED;
        }
        Set<VerificationCaseStatus> allowed = VALID_TRANSITIONS.get(from);
        return allowed != null && allowed.contains(to);
    }

    public static void validateTransition(VerificationCaseStatus from, VerificationCaseStatus to) {
        if (!isValidTransition(from, to)) {
            throw new BadRequestException("Invalid company verification state transition from '" + from + "' to '" + to + "'.");
        }
    }
}
