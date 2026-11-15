package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePrivacyRequest {

    @NotBlank(message = "Subject identifier is required")
    private String subjectIdentifier; // Email or Customer ID

    @NotBlank(message = "Category is required")
    private String category; // ACCESS_EXPORT, RECTIFICATION, ERASURE, RESTRICTION, OBJECTION, AUTOMATED_DECISION_OPT_OUT, THIRD_PARTY_REVOCATION, CONSENT_WITHDRAWAL

    private String companyScope; // Optional, defaults to user's company or GLOBAL

    private String notes;
}

