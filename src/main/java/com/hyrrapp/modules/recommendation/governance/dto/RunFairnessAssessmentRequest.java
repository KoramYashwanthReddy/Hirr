package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunFairnessAssessmentRequest {

    @NotNull(message = "Operational group dimension is required")
    private OperationalGroupDimension dimension;

    private Long companyId;

    private String evaluationRunId;
}

