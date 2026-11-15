package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateCommitmentRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long jobId;

    @NotNull(message = "Commitment scope is required")
    private CommitmentScope scope;

    @NotNull(message = "Expected duration value is required")
    @Min(value = 1, message = "Duration must be at least 1")
    private Integer expectedDurationValue;

    @NotNull(message = "Expected duration unit is required")
    private CommitmentDurationUnit expectedDurationUnit;

    @NotBlank(message = "Candidate explanation is required")
    @Size(max = 2000, message = "Explanation must not exceed 2000 characters")
    private String candidateExplanation;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Boolean activateImmediately;
}

