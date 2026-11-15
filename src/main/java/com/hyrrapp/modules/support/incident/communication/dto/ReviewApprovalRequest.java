package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewApprovalRequest {

    @NotBlank(message = "Decision is required (APPROVE or REJECT)")
    private String decision;

    private String approvalNotes;

    private String rejectionReason;
}

