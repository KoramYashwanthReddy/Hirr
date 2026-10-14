package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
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
public class ReviewDecisionRequest {

    @NotNull(message = "Decision status is required")
    private ChangeApprovalStatus decision; // APPROVED, REJECTED, CHANGES_REQUESTED

    @Size(max = 1000, message = "Comments must not exceed 1000 characters")
    private String comments;

    private String expectedChecksum;
}
