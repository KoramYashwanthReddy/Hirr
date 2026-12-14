package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateVelocityPolicyRequest {

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private String description;

    @NotNull(message = "Activity type is required")
    private VelocityActivityType activityType;

    @NotNull(message = "Scope is required")
    private VelocityPolicyScope scope;

    private Long companyId;

    @NotNull(message = "Max operations is required")
    @Min(value = 1, message = "Max operations must be at least 1")
    @Max(value = 100000, message = "Max operations must not exceed 100000")
    private Integer maxOperations;

    @NotNull(message = "Window seconds is required")
    @Min(value = 1, message = "Window seconds must be at least 1")
    @Max(value = 86400, message = "Window seconds must not exceed one day")
    private Integer windowSeconds;

    @Builder.Default
    private VelocityEnforcementAction action = VelocityEnforcementAction.THROTTLE;

    @Builder.Default
    @Min(value = 0)
    @Max(value = 604800)
    private Integer blockDurationSeconds = 0;

    @Builder.Default
    private VelocityEnforcementMode enforcementMode = VelocityEnforcementMode.ENFORCE;
}

