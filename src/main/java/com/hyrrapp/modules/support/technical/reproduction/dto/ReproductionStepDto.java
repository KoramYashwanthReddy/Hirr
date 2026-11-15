package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReproductionStepDto {
    private String stepId;
    private String reportId;
    private Integer stepOrder;
    private String actionPerformed;
    private String inputPrecondition;
    private String expectedBehavior;
    private String observedBehavior;
    private String evidenceReferenceId;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

