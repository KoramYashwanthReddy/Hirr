package com.hyrrapp.modules.support.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitCopilotFeedbackRequest {
    @NotBlank(message = "Target type is required (SUMMARY, RECOMMENDATION, DRAFT, MISSING_INFO, CLASSIFICATION)")
    private String targetType;

    @NotBlank(message = "Target ID is required")
    private String targetId;

    @NotBlank(message = "Usefulness rating is required (USEFUL, NOT_USEFUL)")
    private String usefulness;

    @NotBlank(message = "Relevance rating is required (RELEVANT, IRRELEVANT)")
    private String relevance;

    @NotBlank(message = "Support quality rating is required (SUPPORTED, INSUFFICIENTLY_SUPPORTED)")
    private String supportQuality;

    @NotBlank(message = "Correctness rating is required (CORRECT, INCORRECT)")
    private String correctness;

    @NotBlank(message = "Decision is required (ACCEPTED, REJECTED)")
    private String decision;

    private boolean editedBeforeUse;
    private String rejectionReason;
    private List<String> linkedSourceRefs;
}

