package com.hyrrapp.common.slo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveSloRequest {
    @NotBlank(message = "Approval status is required (APPROVED or REJECTED)")
    private String approvalStatus; // APPROVED, REJECTED

    private String rationale;
}

