package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPrivacyPolicyDto {
    private Long id;
    private String policyCode;
    private String operationType;
    private String dataClassification;
    private Boolean allowExternalProcessing;
    private Boolean redactionRequired;
    private Boolean redactEmails;
    private Boolean redactPhones;
    private Boolean redactIdentifiers;
    private Boolean isActive;
    private LocalDateTime updatedAt;
}

