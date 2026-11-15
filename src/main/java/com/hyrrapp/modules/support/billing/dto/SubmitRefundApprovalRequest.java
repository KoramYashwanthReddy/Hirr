package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitRefundApprovalRequest {

    @NotBlank(message = "Decision is required (APPROVED or REJECTED)")
    private String decision;

    @NotBlank(message = "Decision reason is required")
    private String decisionReason;
}
