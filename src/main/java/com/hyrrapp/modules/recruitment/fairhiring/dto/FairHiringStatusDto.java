package com.hyrrapp.modules.recruitment.fairhiring.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FairHiringStatusDto {

    private Long applicationId;
    private boolean blindScreeningActive;
    private String currentStage;
    private boolean candidateRevealed;
    private boolean evaluationCompleted;
    private boolean canReveal;
    private String revealRestrictedReason;
    private List<String> maskedFields;
    private List<String> revealPermittedStages;
    private FairHiringRevealEventDto latestRevealEvent;
}
