package com.hyrrapp.notification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Module 27: Request DTO for Channel Eligibility Evaluation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateEligibilityRequestDto {

    @NotBlank(message = "Feature identifier is required")
    private String featureId;

    @NotBlank(message = "Channel identifier is required")
    private String channel;

    private Long userId;
    private Long companyId;
    private String recipientEmail;
    private String recipientPhone;
    private String webhookUrl;
}

