package com.hyrrapp.modules.support.ai.privacy;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivacyEvaluationResult {
    private boolean isAllowed;
    private String policyCode;
    private String denialReason;
    private boolean requiresRedaction;
    private boolean redactEmails;
    private boolean redactPhones;
    private boolean redactIdentifiers;
    private boolean allowExternalProcessing;
}

