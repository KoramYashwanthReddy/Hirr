package com.hyrrapp.common.privacy.dto;

import lombok.Data;

@Data
public class CreateRetentionHoldRequest {
    private String holdName;
    private String holdType; // LEGAL_HOLD, REGULATORY_HOLD, SECURITY_INVESTIGATION, DISPUTE
    private String targetSubjectIdentifier;
    private String companyScope;
    private String reason;
}

