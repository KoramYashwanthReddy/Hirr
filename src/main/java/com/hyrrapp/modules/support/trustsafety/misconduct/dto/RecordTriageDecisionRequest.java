package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordTriageDecisionRequest {

    @NotBlank(message = "Decision is required")
    private String decision; // ACCEPT_FOR_REVIEW, REQUEST_ADDITIONAL_INFO, LINK_TO_INVESTIGATION, REFER_TO_MODULE_72, ESCALATE_TO_SENIOR, CLOSE_OUT_OF_SCOPE, CLOSE_DUPLICATE, CLOSE_AFTER_REVIEW

    @NotBlank(message = "Decision reason is required")
    private String decisionReason;

    private String newStatus;

    private String newPriority;

    private String safeClosureSummary;
}

