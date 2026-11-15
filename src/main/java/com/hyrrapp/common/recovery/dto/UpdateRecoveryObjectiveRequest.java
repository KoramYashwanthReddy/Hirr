package com.hyrrapp.common.recovery.dto;

import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecoveryObjectiveRequest {
    @Positive
    private Integer targetRpoMinutes;
    @Positive
    private Integer targetRtoMinutes;
    private String criticality;
    private String description;
}

