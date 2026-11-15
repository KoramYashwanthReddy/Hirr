package com.hyrrapp.modules.support.ai.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitReviewDecisionRequest {

    @NotBlank(message = "decision is required")
    private String decision; // APPROVE, REJECT, REQUEST_CHANGES, EDIT_AND_APPROVE, CANCEL

    @NotBlank(message = "feedbackCode is required")
    private String feedbackCode; // UNSUPPORTED_CLAIM, INCORRECT_CLASSIFICATION, IRRELEVANT_RECOMMENDATION, MISSING_EVIDENCE, PRIVACY_CONCERN, INCOMPLETE_SUMMARY, UNSAFE_TROUBLESHOOTING_STEP, FORMATTING_PROBLEM, OTHER

    @NotBlank(message = "decisionReason is required")
    private String decisionReason;

    private String editedContent;
}

