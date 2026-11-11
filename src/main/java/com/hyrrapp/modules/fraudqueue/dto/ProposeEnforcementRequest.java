package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.EnforcementActionType;
import com.hyrrapp.modules.fraudqueue.model.EnforcementScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposeEnforcementRequest {

    @NotNull(message = "Action type is required")
    private EnforcementActionType actionType;

    @Builder.Default
    private EnforcementScope scope = EnforcementScope.REFERRAL_SUBMISSION;

    @NotBlank(message = "Target ID is required")
    private String targetId;

    @NotBlank(message = "Policy basis is required")
    private String policyBasis;

    @NotBlank(message = "Justification is required")
    private String justification;

    @Builder.Default
    private Boolean requiresDualControl = true;
}

