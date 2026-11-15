package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewProposalRequest {

    @NotNull(message = "Review target status is required")
    private ProposalStatus targetStatus; // APPROVED, REJECTED, DEFERRED

    @NotBlank(message = "Decision rationale is required")
    @Size(max = 2000, message = "Decision rationale cannot exceed 2000 characters")
    private String decisionRationale;
}

