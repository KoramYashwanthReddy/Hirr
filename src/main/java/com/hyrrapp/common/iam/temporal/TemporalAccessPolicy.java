package com.hyrrapp.common.iam.temporal;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.temporal.TemporalAccessModels.AccessTier;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Enforces approved Module 43 temporal access duration limits and authoritative UTC window semantics.
 * Duration limits never independently authorize protected or privileged access.
 */
@Component
public class TemporalAccessPolicy {
    public static final Map<AccessTier, Duration> MAX_DURATIONS = Map.of(
            AccessTier.STANDARD, Duration.ofDays(7),
            AccessTier.SENSITIVE, Duration.ofHours(24),
            AccessTier.JIT_PROTECTED, Duration.ofHours(4),
            AccessTier.BREAK_GLASS, Duration.ofMinutes(60)
    );

    public static final Map<AccessTier, Duration> REMINDER_LEAD_TIMES = Map.of(
            AccessTier.STANDARD, Duration.ofHours(24),
            AccessTier.SENSITIVE, Duration.ofHours(2),
            AccessTier.JIT_PROTECTED, Duration.ofMinutes(30),
            AccessTier.BREAK_GLASS, Duration.ofMinutes(15)
    );

    public Duration maxDurationFor(AccessTier tier) {
        if (tier == null || !MAX_DURATIONS.containsKey(tier)) {
            throw new BadRequestException("Unsupported temporal access tier");
        }
        return MAX_DURATIONS.get(tier);
    }

    public Duration reminderLeadFor(AccessTier tier) {
        if (tier == null || !REMINDER_LEAD_TIMES.containsKey(tier)) {
            return Duration.ofHours(1);
        }
        return REMINDER_LEAD_TIMES.get(tier);
    }

    public void validateWindow(AccessTier tier, Instant effectiveFrom, Instant expiresAt, Instant now) {
        if (effectiveFrom == null || expiresAt == null || now == null) {
            throw new BadRequestException("Authoritative UTC effectiveFrom and expiresAt timestamps are required");
        }
        if (effectiveFrom.isBefore(now)) {
            throw new BadRequestException("Temporal access cannot start in the past");
        }
        if (!expiresAt.isAfter(effectiveFrom) || !expiresAt.isAfter(now)) {
            throw new BadRequestException("Expiration timestamp must be strictly after effectiveFrom and current UTC time");
        }
        Duration requested = Duration.between(effectiveFrom, expiresAt);
        Duration allowedMax = maxDurationFor(tier);
        if (requested.compareTo(allowedMax) > 0) {
            throw new BadRequestException("Requested duration exceeds maximum allowed for tier " + tier + " (" + allowedMax + ")");
        }
    }

    /** Half-open interval [effectiveFrom, expiresAt): effectiveFrom <= now < expiresAt. */
    public boolean isWithinWindow(Instant effectiveFrom, Instant expiresAt, Instant now) {
        return effectiveFrom != null
                && expiresAt != null
                && now != null
                && expiresAt.isAfter(effectiveFrom)
                && !now.isBefore(effectiveFrom)
                && now.isBefore(expiresAt);
    }
}
