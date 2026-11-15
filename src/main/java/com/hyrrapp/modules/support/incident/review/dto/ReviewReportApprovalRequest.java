package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewReportApprovalRequest {

    @NotNull(message = "Approval status must be specified (true for approve, false for reject)")
    private Boolean approved;

    private String reviewNotes;

    private String rejectionReason;
}

