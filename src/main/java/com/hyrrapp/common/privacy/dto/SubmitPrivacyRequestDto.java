package com.hyrrapp.common.privacy.dto;

import lombok.Data;

@Data
public class SubmitPrivacyRequestDto {
    private String requestType; // ACCESS, EXPORT, CORRECTION, DELETION, ANONYMIZATION, RESTRICTION, REQUEST_STATUS
    private String subjectIdentifier;
    private String requesterEmail;
    private String companyScope;
    private String categoryCode;
    private String reason;
}

