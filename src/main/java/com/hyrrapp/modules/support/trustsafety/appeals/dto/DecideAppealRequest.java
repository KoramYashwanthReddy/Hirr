package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecideAppealRequest {

    @NotBlank(message = "Final outcome is required")
    private String outcome; // UPHELD, PARTIALLY_UPHELD, OVERTURNED, CLOSED_WITHOUT_DECISION

    @NotBlank(message = "Decision rationale is required")
    private String rationale;

    private String policyReasonCode;

    private String followUpActionType; // NONE, RESTORE_JOB_POSTING, RESTORE_COMPANY_STATUS, LIFT_ACCOUNT_RESTRICTION, CUSTOM_CORRECTIVE_ACTION

    private String followUpDetails;
}

