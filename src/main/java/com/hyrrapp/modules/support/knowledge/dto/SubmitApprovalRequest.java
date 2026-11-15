package com.hyrrapp.modules.support.knowledge.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitApprovalRequest {
    @NotNull(message = "Revision number must be specified")
    private Integer revisionNumber;

    private String reviewNotes;
    private String assignedReviewerId;
}
