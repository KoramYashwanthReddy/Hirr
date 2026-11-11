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
public class RequestDisputeInformationRequest {

    @NotBlank(message = "Requested information details are required")
    private String informationRequested;

    private String notes;
}

