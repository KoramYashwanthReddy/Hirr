package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StageDecisionRequest {

    @NotBlank(message = "Decision is required")
    @Pattern(
            regexp = "APPROVE_STAGE|REQUEST_CORRECTIONS|REJECT_STAGE|APPROVE|REQUEST_CHANGES|REJECT",
            message = "Decision must be one of: APPROVE_STAGE, REQUEST_CORRECTIONS, REJECT_STAGE"
    )
    private String decision;

    @Size(max = 2000, message = "Reviewer reason cannot exceed 2000 characters")
    private String reviewerReason;

    @Size(max = 2000, message = "Correction explanation cannot exceed 2000 characters")
    private String correctionExplanation;

    @Size(max = 2000, message = "Internal notes cannot exceed 2000 characters")
    private String internalNotes;

    private String category;

    @Builder.Default
    private List<String> requestedFields = new ArrayList<>();

    @Builder.Default
    private List<Long> verifiedDocumentIds = new ArrayList<>();

    private Long documentId;

    private String requiredAction;
}
