package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScorecardRequest {

    @NotBlank(message = "Scorecard title is required")
    private String title;

    private String description;

    @NotNull(message = "Round type is required")
    private InterviewRoundType roundType;

    private Long jobId;

    private Boolean isCustom;

    @NotEmpty(message = "At least one evaluation criterion is required")
    @Valid
    private List<ScorecardCriterionDto> criteria;
}

