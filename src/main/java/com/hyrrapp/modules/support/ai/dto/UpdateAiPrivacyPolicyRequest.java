package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAiPrivacyPolicyRequest {
    private Boolean allowExternalProcessing;
    private Boolean redactionRequired;
    private Boolean redactEmails;
    private Boolean redactPhones;
    private Boolean redactIdentifiers;
    private Boolean isActive;
}

