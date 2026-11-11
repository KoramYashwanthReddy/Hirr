package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Approval or Rejection decision submitted by an independent administrator.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionRequest {

    @NotBlank(message = "Decision is required (APPROVE or REJECT)")
    private String decision; // APPROVE or REJECT

    @NotBlank(message = "Decision justification reason is mandatory")
    @Size(min = 5, max = 2000, message = "Decision justification must be between 5 and 2000 characters")
    private String decisionReason;
}

