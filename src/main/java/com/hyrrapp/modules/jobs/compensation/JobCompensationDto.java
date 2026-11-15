package com.hyrrapp.modules.jobs.compensation;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Standardized Canonical Compensation Model for HirrApp Trusted Job Search (Module 16).
 * Ensures high financial precision, clear disclosure status, currency representation,
 * and honest presentation of undisclosed or missing compensation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobCompensationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private SalaryDisclosureStatus disclosureStatus;
    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String currency;
    private CompensationPeriod period;
    private String compensationType; // FIXED, VARIABLE, FIXED_AND_VARIABLE, RANGE
    private CompensationNegotiability negotiability;
    private String displayLabel; // e.g. "₹3,500,000 - ₹5,000,000 / year" or "Salary not disclosed"
    private Boolean isMaskedForPublic;
    private String policyVersion;
}

