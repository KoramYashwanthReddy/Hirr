package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HypothesisRequest {

    @NotBlank(message = "Summary is required")
    private String summary;

    @NotBlank(message = "Detailed explanation is required")
    private String detailedExplanation;

    private String suspectedComponent;
    private String proposedFailureMechanism;
    private String supportingEvidence;
    private String contradictingEvidence;
}
