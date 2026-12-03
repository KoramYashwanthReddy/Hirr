package com.hyrrapp.common.iam.pam;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.AccessMode;
import com.hyrrapp.common.iam.pam.PrivilegedAccessModels.AllowedMode;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Enforces Module 44 policy caps, break-glass incident requirements, and canonical-person separation.
 */
@Component
public class PrivilegedAccessPolicy {
    public static final int MAX_JIT_MINUTES = 240;
    public static final int MAX_BREAK_GLASS_MINUTES = 60;
    public static final int MIN_APPROVAL_QUORUM = 2;

    public void validateEligibilityDuration(AllowedMode mode, int maxDurationMinutes) {
        if (maxDurationMinutes < 1) {
            throw new BadRequestException("Eligibility duration must be at least 1 minute");
        }
        if (mode == AllowedMode.BREAK_GLASS && maxDurationMinutes > MAX_BREAK_GLASS_MINUTES) {
            throw new BadRequestException("Break-glass eligibility cannot exceed " + MAX_BREAK_GLASS_MINUTES + " minutes");
        }
        if (maxDurationMinutes > MAX_JIT_MINUTES) {
            throw new BadRequestException("JIT privileged eligibility cannot exceed " + MAX_JIT_MINUTES + " minutes");
        }
    }

    public void validateSessionRequest(AccessMode mode, int requestedMinutes, String incidentReference,
                                       PrivilegedEligibilityEntity eligibility, Instant now) {
        if (mode == null) throw new BadRequestException("Access mode is required");
        if (requestedMinutes < 1) throw new BadRequestException("Duration must be at least 1 minute");
        if (mode == AccessMode.JIT_ELEVATION && requestedMinutes > MAX_JIT_MINUTES) {
            throw new BadRequestException("JIT elevation cannot exceed 4 hours (240 minutes)");
        }
        if (mode == AccessMode.BREAK_GLASS) {
            if (requestedMinutes > MAX_BREAK_GLASS_MINUTES) {
                throw new BadRequestException("Emergency break-glass access cannot exceed 60 minutes");
            }
            if (incidentReference == null || incidentReference.isBlank()) {
                throw new BadRequestException("Emergency break-glass access requires a valid incident reference");
            }
        }
        if (eligibility.getStatus() != PrivilegedAccessModels.EligibilityStatus.ACTIVE
                || now.isBefore(eligibility.getValidFrom())
                || (eligibility.getValidUntil() != null && !now.isBefore(eligibility.getValidUntil()))) {
            throw new BadRequestException("Privileged eligibility is not active");
        }
        if (eligibility.getAllowedMode() != AllowedMode.BOTH
                && !eligibility.getAllowedMode().name().equals(mode.name())) {
            throw new BadRequestException("Eligibility does not permit access mode " + mode);
        }
        if (requestedMinutes > eligibility.getMaxDurationMinutes()) {
            throw new BadRequestException("Requested duration exceeds eligibility limit (" + eligibility.getMaxDurationMinutes() + " minutes)");
        }
    }

    public String expectedStepUpScope(long sessionId, String intentDigest) {
        return "PAM_SESSION:" + sessionId + ":" + intentDigest;
    }

    public boolean isWithinWindow(Instant effectiveFrom, Instant expiresAt, Instant now) {
        return effectiveFrom != null && expiresAt != null && now != null
                && expiresAt.isAfter(effectiveFrom)
                && !now.isBefore(effectiveFrom)
                && now.isBefore(expiresAt);
    }
}
