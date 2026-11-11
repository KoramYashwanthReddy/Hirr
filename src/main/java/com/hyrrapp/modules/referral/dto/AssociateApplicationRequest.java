package com.hyrrapp.modules.referral.dto;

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
public class AssociateApplicationRequest {

    @NotNull(message = "Job application ID is required")
    private Long applicationId;

    @NotNull(message = "Job ID is required")
    private Long jobId;

    @Size(max = 128, message = "Referral token must not exceed 128 characters")
    private String referralToken;
}

