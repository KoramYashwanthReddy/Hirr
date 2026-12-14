package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateVelocityPolicyRequest {

    private String policyName;

    private String description;

    @Min(value = 1, message = "Max operations must be at least 1")
    @Max(value = 100000, message = "Max operations must not exceed 100000")
    private Integer maxOperations;

    @Min(value = 1, message = "Window seconds must be at least 1")
    @Max(value = 86400, message = "Window seconds must not exceed one day")
    private Integer windowSeconds;

    private VelocityEnforcementAction action;

    @Min(value = 0, message = "Block duration seconds cannot be negative")
    @Max(value = 604800, message = "Block duration seconds must not exceed one week")
    private Integer blockDurationSeconds;

    private VelocityEnforcementMode enforcementMode;

    private Boolean active;
}

