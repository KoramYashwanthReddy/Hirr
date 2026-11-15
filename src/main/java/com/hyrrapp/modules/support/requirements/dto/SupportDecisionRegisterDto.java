package com.hyrrapp.modules.support.requirements.dto;

import com.hyrrapp.modules.support.requirements.entity.DecisionCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDecisionRegisterDto {
    private String decisionId;
    private String title;
    private DecisionCategory category;
    private String description;
    private String impact;
    private String affectedRequirements;
    private String optionsConsidered;
    private String nextAction;
    private String status;
    private LocalDateTime createdAt;
}

