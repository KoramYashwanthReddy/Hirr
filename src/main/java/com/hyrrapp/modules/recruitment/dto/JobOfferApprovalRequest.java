package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobOfferApprovalRequest {

    @NotNull(message = "Approval status is required")
    private Boolean approved;

    private String approvalNotes;
}

