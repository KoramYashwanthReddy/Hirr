package com.hyrrapp.common.saga.workflow;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

/**
 * Workflow execution context for the Company Onboarding & Verification Saga (Module 17).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CompanyOnboardingContext {

    // Input parameters
    private String legalName;
    private String displayName;
    private String website;
    private String workEmail;
    private String ownerFirstName;
    private String ownerLastName;
    private String phone;
    private String title;
    private String rawPassword;
    private String taxId;
    private String registrationNumber;
    private String industry;
    private String country;
    private String state;
    private String city;
    private String postalCode;
    private String description;
    private String annualHiringVolume;

    // Generated entity references across local transaction boundaries
    private Long companyId;
    private Long ownerUserId;
    private Long membershipId;
    private Long verificationCaseId;
    private String caseNumber;
    private boolean userNewlyCreated;
    private boolean emailDispatched;
}
