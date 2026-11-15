package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateObjectiveRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    private String dimension;

    @NotBlank(message = "measurementSource is required")
    private String measurementSource; // MODULE_88_QUALITY_SCORECARD, MODULE_89_CSAT_AVERAGE, etc.

    private String measurementUnit; // default %

    private String measurementDirection; // INCREASE, DECREASE, MAINTAIN_RANGE

    private BigDecimal baselineValue;

    private BigDecimal targetValue;

    private LocalDate startDate;

    private LocalDate dueDate;

    private String verificationMethod;
}

