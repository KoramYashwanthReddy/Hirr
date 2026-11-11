package com.hyrrapp.modules.referral.dispute.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenDisputeRequest {

    @NotBlank(message = "Reopen rationale is required")
    private String reopenReason;
}

