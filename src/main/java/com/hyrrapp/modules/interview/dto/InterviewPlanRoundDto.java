package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewPlanRoundDto {
    private Long id;
    private Long planId;
    private String roundName;
    private InterviewRoundType roundType;
    private Integer sequenceOrder;
    private Integer expectedDurationMinutes;
    private Boolean isRequired;
    private String objective;
    private String evaluationTemplateKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

