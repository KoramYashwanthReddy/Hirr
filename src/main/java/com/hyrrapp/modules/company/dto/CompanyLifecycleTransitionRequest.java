package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyOperationalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for administrative company/tenant lifecycle state transitions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyLifecycleTransitionRequest {

    @NotNull(message = "Target operational status is required")
    private CompanyOperationalStatus targetStatus;

    @NotBlank(message = "Reason for lifecycle transition is required for audit compliance")
    private String reason;

    private String adminNotes;
}
