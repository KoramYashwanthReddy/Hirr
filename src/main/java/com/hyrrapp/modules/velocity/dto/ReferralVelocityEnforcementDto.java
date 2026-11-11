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
public class ReferralVelocityEnforcementDto {

    private Long id;
    private String enforcementReference;
    private Long companyId;
    private VelocityActivityType activityType;
    private String actorId;
    private String resourceId;
    private String rateLimitKey;
    private VelocityEnforcementAction action;
    private LocalDateTime blockedAt;
    private LocalDateTime blockedUntil;
    private Boolean active;
    private LocalDateTime releasedAt;
    private String releasedBy;
    private String releaseReason;
    private String notes;
}

