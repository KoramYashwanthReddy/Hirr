package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Requisition criteria for required or preferred certifications (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationRequirementInputDto {
    private String name;
    private String issuingOrganization;
    @Builder.Default
    private CertificationRequirementType requirementType = CertificationRequirementType.REQUIRED;
    @Builder.Default
    private Boolean requireVerification = false;
}

