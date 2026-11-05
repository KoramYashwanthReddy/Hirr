package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewFindingRequest {

    @NotNull(message = "Review status is required")
    private FindingReviewStatus status;

    @Size(max = 2000, message = "Review notes cannot exceed 2000 characters")
    private String reviewNotes;

    @Size(max = 1000, message = "Remediation cannot exceed 1000 characters")
    private String recommendedRemediation;
}

