package com.hyrrapp.common.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerVerificationRequest {
    @NotBlank
    private String contractId;
    private String contractType; // API or EVENT
    private String verificationType; // PROVIDER, CONSUMER, COMPATIBILITY, SECURITY
    private String candidateSchema; // Optional candidate schema for diffing
    private String triggeredBy;
}

