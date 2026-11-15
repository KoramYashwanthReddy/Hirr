package com.hyrrapp.common.compliance.dto;

import lombok.Data;

@Data
public class RunAssessmentRequest {
    private String frameworkId; // e.g. SOC2_TYPE_II, ISO_27001_2022, GDPR_DPDP, OWASP_ASVS_4, or ALL
    private String scope;       // e.g. ENTERPRISE_PLATFORM
}

