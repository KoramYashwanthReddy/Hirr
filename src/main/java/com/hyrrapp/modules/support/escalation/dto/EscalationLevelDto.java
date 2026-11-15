package com.hyrrapp.modules.support.escalation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class EscalationLevelDto {

    private String id;
    private String policyId;
    private int levelNumber;
    private String name;
    private EscalationTargetType targetType;
    private String targetId;
    private String targetName;
    private boolean transferOwnership;
    private boolean requiresAcknowledgement;
    private int acknowledgementTimeoutMinutes;
    private EscalationTargetType fallbackTargetType;
    private String fallbackTargetId;
    private Instant createdAt;
}

