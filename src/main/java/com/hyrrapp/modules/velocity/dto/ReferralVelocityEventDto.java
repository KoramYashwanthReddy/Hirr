package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;

import java.time.LocalDateTime;

/** Stable administrative event representation without exposing the JPA entity. */
public record ReferralVelocityEventDto(
        Long id,
        String eventReference,
        Long companyId,
        VelocityActivityType activityType,
        VelocityPolicyScope scope,
        String actorId,
        String resourceId,
        String rateLimitKey,
        Integer observedCount,
        Integer maxLimit,
        Integer windowSeconds,
        VelocityEnforcementAction actionTaken,
        LocalDateTime blockedUntil,
        String decisionReason,
        LocalDateTime createdAt
) {
}
