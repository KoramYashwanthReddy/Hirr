package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VelocityDecisionDto {

    private boolean allowed;

    private VelocityEnforcementAction action;

    private String policyCode;

    private VelocityActivityType activityType;

    private int observedCount;

    private int maxLimit;

    private int windowSeconds;

    private long retryAfterSeconds;

    private LocalDateTime blockedUntil;

    private String reason;

    public static VelocityDecisionDto allow(VelocityActivityType activityType, int observedCount, int maxLimit, int windowSeconds) {
        return VelocityDecisionDto.builder()
                .allowed(true)
                .action(VelocityEnforcementAction.ALLOW)
                .activityType(activityType)
                .observedCount(observedCount)
                .maxLimit(maxLimit)
                .windowSeconds(windowSeconds)
                .retryAfterSeconds(0)
                .reason("Operation within velocity limits")
                .build();
    }

    public static VelocityDecisionDto defaultAllow(VelocityActivityType activityType) {
        return VelocityDecisionDto.builder()
                .allowed(true)
                .action(VelocityEnforcementAction.ALLOW)
                .activityType(activityType)
                .observedCount(1)
                .maxLimit(Integer.MAX_VALUE)
                .windowSeconds(0)
                .retryAfterSeconds(0)
                .reason("No active velocity policy configured; default allowed")
                .build();
    }
}

