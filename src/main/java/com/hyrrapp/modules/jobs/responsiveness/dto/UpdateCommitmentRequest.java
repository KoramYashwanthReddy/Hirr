package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCommitmentRequest {

    @Min(value = 1, message = "Duration must be at least 1")
    private Integer expectedDurationValue;

    private CommitmentDurationUnit expectedDurationUnit;

    @Size(max = 2000, message = "Explanation must not exceed 2000 characters")
    private String candidateExplanation;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}

