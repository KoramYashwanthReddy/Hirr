package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateReviewPolicyRequest {

    @Min(value = 15, message = "Review interval must be at least 15 days")
    @Max(value = 365, message = "Review interval must not exceed 365 days")
    private int reviewIntervalDays;

    @Size(max = 64, message = "Team name must not exceed 64 characters")
    private String responsibleTeam;
}

