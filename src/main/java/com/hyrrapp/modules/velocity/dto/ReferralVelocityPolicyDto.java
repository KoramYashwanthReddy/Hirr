package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVelocityPolicyDto {

    private Long id;
    private String policyCode;
    private String policyName;
    private String description;
    private VelocityActivityType activityType;
    private VelocityPolicyScope scope;
    private Long companyId;
    private Integer maxOperations;
    private Integer windowSeconds;
    private VelocityEnforcementAction action;
    private Integer blockDurationSeconds;
    private VelocityEnforcementMode enforcementMode;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

