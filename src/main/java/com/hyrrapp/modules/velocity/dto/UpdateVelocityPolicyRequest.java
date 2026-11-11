package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import jakarta.validation.constraints.Min;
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
    private Integer maxOperations;

    @Min(value = 1, message = "Window seconds must be at least 1")
    private Integer windowSeconds;

    private VelocityEnforcementAction action;

    @Min(value = 0, message = "Block duration seconds cannot be negative")
    private Integer blockDurationSeconds;

    private VelocityEnforcementMode enforcementMode;

    private Boolean active;
}

