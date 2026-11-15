package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementObjectiveDto {
    private String objectiveId;
    private String planId;
    private String title;
    private String description;
    private String dimension;
    private String measurementSource;
    private String measurementUnit;
    private String measurementDirection;
    private BigDecimal baselineValue;
    private BigDecimal targetValue;
    private BigDecimal currentValue;
    private LocalDate startDate;
    private LocalDate dueDate;
    private String status;
    private String verificationMethod;
    private String outcome;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

