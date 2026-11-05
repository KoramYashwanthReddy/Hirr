package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Professional certification held by candidate for eligibility verification (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateCertificationInputDto {
    private String name;
    private String issuingOrganization;
    private String credentialId;
    private String credentialUrl;
    private Integer issueYear;
    private Integer issueMonth;
    private Integer expirationYear;
    private Integer expirationMonth;
    private LocalDate expirationDate;
    @Builder.Default
    private Boolean verified = false;
}

