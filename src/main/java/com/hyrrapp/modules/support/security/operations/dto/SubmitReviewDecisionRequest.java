package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitReviewDecisionRequest {

    @NotBlank(message = "Decision cannot be blank")
    private String decision; // APPROVE, REVOKE, MODIFY, ESCALATE, INSUFFICIENT_INFORMATION

    private String rationale; // Mandatory for REVOKE or MODIFY
}

