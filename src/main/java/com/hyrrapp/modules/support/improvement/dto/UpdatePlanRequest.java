package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePlanRequest {
    private String title;
    private String description;
    private String businessJustification;
    private String priority;
    private Long responsibleManagerId;
    private LocalDate plannedStartDate;
    private LocalDate targetCompletionDate;
}

