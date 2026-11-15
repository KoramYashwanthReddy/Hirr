package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLegalHoldRequest {
    private String holdName;
    private String targetScopeType; // AUDIT_EVENT, EVIDENCE, TENANT_ALL, USER_ALL, CATEGORY
    private String targetScopeId;
    private Long companyId;
    private String companyScope;
    private String reason;
}

