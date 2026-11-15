package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRetentionPolicyRequest {
    private String policyName;
    private String recordCategory;
    private Integer retentionDurationDays;
    private String legalBasis;
    private String postRetentionAction; // ARCHIVE, ANONYMIZE, DELETE
    private Long companyId;
    private String companyScope;
}

