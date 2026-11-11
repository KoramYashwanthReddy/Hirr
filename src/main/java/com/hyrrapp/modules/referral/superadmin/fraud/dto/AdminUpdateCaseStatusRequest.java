package com.hyrrapp.modules.referral.superadmin.fraud.dto;

import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUpdateCaseStatusRequest {

    @NotNull(message = "New case status is required")
    private CaseStatus newStatus;

    @NotBlank(message = "Transition reason is required")
    private String reason;
}

